package com.overclocked.launcher.data

import android.app.KeyguardManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.audiofx.Equalizer
import android.os.PowerManager
import android.os.SystemClock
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
    /** Display name from the manifest ("Pack 2"); blank on the v1 manifest. */
    val name: String = "",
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
    /**
     * True when the audio carries a baked-in producer tag
     * (Chris, Dec 19: tags stay as-is — "some may have it, some
     * may not"). Manifest-level flag only: flipping a track to a
     * clean take is an asset + manifest swap, never a code change.
     * Display text never shows tag wording either way (see
     * [RadioDisplay]).
     */
    val tagged: Boolean = true,
    val full: RadioFile,
    val bed: RadioFile,
    /** Which pack this track belongs to; set when manifests load, never serialized. */
    @kotlinx.serialization.Transient
    val packId: String = "",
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
    fun order(tracks: List<RadioTrack>, shuffle: Boolean, random: Random, avoidFirstId: String? = null): List<RadioTrack> =
        order(tracks, shuffle, random, avoidFirstId) { it.tier }

    /**
     * [order] with a caller-supplied effective tier per track —
     * the user-stars path passes [RadioStarsLogic.effectiveTier]
     * so a rated track rides the user's stars instead of Rios's
     * tier while "Use my stars" is on.
     */
    fun order(
        tracks: List<RadioTrack>,
        shuffle: Boolean,
        random: Random,
        avoidFirstId: String? = null,
        tierOf: (RadioTrack) -> Int,
    ): List<RadioTrack> {
        if (tracks.isEmpty()) return emptyList()
        val ordered = if (!shuffle) tracks
        else tracks.groupBy { tierOf(it) }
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


// ---- Packs, sources, user stars, My Pack (pure; unit-tested) ----

/**
 * One downloadable radio pack. Packs ship as GitHub release
 * assets under [releaseTag] (per-track OGGs + manifest.json),
 * exactly like Pack 1's `rift-radio-pack-v1`. A [comingSoon]
 * pack has no release yet and renders as an announced card.
 */
data class RadioPackDef(
    val id: String,
    val name: String,
    val tagline: String,
    val coverLabel: String,
    val releaseTag: String,
    val comingSoon: Boolean = false,
)

/** Every pack Rift knows about, in browser order. */
val RADIO_PACKS: List<RadioPackDef> = listOf(
    RadioPackDef(
        id = "pack1",
        name = "Pack 1",
        tagline = "13 tracks · Tricks, Late, Intermission…",
        coverLabel = "P1",
        releaseTag = "rift-radio-pack-v1",
    ),
    RadioPackDef(
        id = "pack2",
        name = "Pack 2",
        tagline = "9 tracks · 2nd Chance, Everyday, One of a Kind…",
        coverLabel = "P2",
        releaseTag = "rift-radio-pack-v2",
    ),
    RadioPackDef(
        id = "pack3",
        name = "Pack 3",
        tagline = "Slow textures for late-night home screens · in production",
        coverLabel = "P3",
        releaseTag = "",
        comingSoon = true,
    ),
)

fun radioPackById(packId: String): RadioPackDef? = RADIO_PACKS.firstOrNull { it.id == packId }

/** What the station plays from (mockup Screen 1 source chips). */
enum class RadioSource(val label: String, val packId: String?) {
    ALL("All packs", null),
    PACK1("Pack 1", "pack1"),
    PACK2("Pack 2", "pack2"),
    MY_PACK("My Pack", null),
}

object RadioSourceLogic {
    /** Tracks in [source]'s pool (manifest order; download state is the caller's filter). */
    fun pool(source: RadioSource, tracks: List<RadioTrack>, myPackIds: List<String>): List<RadioTrack> =
        when (source) {
            RadioSource.ALL -> tracks
            RadioSource.PACK1, RadioSource.PACK2 -> tracks.filter { it.packId == source.packId }
            RadioSource.MY_PACK -> {
                val byId = tracks.associateBy { it.id }
                myPackIds.mapNotNull { byId[it] }
            }
        }

    /** The source a pack's "Play pack" selects. */
    fun forPack(packId: String): RadioSource =
        RadioSource.entries.firstOrNull { it.packId == packId } ?: RadioSource.ALL
}

/**
 * User star ratings (mockup Screens 2–4): optional 1–5 stars
 * per track, stored on this device only. While "Use my stars"
 * is on, a rated track's effective tier is the user's rating;
 * unrated tracks keep Rios's tier. Turning the switch off hands
 * rotation back to Rios's tiers without deleting ratings.
 */
object RadioStarsLogic {
    /** Effective shuffle tier: the user's stars when enabled and rated, else Rios's tier. */
    fun effectiveTier(track: RadioTrack, ratings: Map<String, Int>, useMyStars: Boolean): Int {
        if (!useMyStars) return track.tier
        val rating = ratings[track.id] ?: 0
        return if (rating in 1..5) rating else track.tier
    }

    /** Tap semantics: tapping star [tapped] sets it; tapping the same star again clears to 0. */
    fun ratingAfterTap(current: Int, tapped: Int): Int =
        if (tapped !in 1..5) current else if (current == tapped) 0 else tapped

    /** Y-button semantics: each press steps 0→1→…→5→0. */
    fun ratingAfterStep(current: Int): Int = if (current in 0..4) current + 1 else 0

    fun serialize(ratings: Map<String, Int>): String =
        ratings.entries.filter { it.value in 1..5 }.joinToString(",") { "${it.key}:${it.value}" }

    fun parse(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split(',').mapNotNull { part ->
            val pieces = part.split(':')
            if (pieces.size != 2) return@mapNotNull null
            val stars = pieces[1].toIntOrNull() ?: return@mapNotNull null
            if (stars !in 1..5 || pieces[0].isBlank()) null else pieces[0] to stars
        }.toMap()
    }
}

/**
 * My Pack (mockup Screen 3): the user's own picks across
 * packs. Radio plays only these tracks while My Pack is the
 * source. Removing a track never deletes its file.
 */
object RadioMyPackLogic {
    const val MIN_TRACKS = 5
    const val MAX_TRACKS = 15

    enum class ToggleResult { ADDED, REMOVED, FULL }

    /** Add [trackId] (order preserved) or remove it; a full pack refuses the add. */
    fun toggle(ids: List<String>, trackId: String): Pair<List<String>, ToggleResult> =
        when {
            trackId in ids -> (ids - trackId) to ToggleResult.REMOVED
            ids.size >= MAX_TRACKS -> ids to ToggleResult.FULL
            else -> (ids + trackId) to ToggleResult.ADDED
        }

    /** My Pack can play once it holds at least [MIN_TRACKS] picks. */
    fun canPlay(ids: List<String>): Boolean = ids.size >= MIN_TRACKS

    fun serialize(ids: List<String>): String = ids.joinToString(",")

    fun parse(raw: String?): List<String> =
        raw?.split(',')?.map { it.trim() }?.filter { it.isNotBlank() }?.distinct() ?: emptyList()
}

/**
 * Display names (Chris, Dec 19): Pack 2 shows exactly like
 * Pack 1 — the artist is just "Rios" and no "Prod." or tag
 * wording ever reaches the screen, whatever the source file
 * was called. The audio (tags included) is untouched.
 */
object RadioDisplay {
    private val TAG_SUFFIXES = listOf(
        "(tagged)", "[tagged]", "(tag)", "prod.rios", "prod. rios", "prod rios",
        "(prod. rios)", "(prod.rios)", "- prod. rios", "· prod. rios",
    )

    fun title(track: RadioTrack): String {
        var cleaned = track.title.trim()
        var changed = true
        while (changed) {
            changed = false
            for (suffix in TAG_SUFFIXES) {
                if (cleaned.lowercase().endsWith(suffix)) {
                    cleaned = cleaned.dropLast(suffix.length).trim().trimEnd('-', '·', '(', '[').trim()
                    changed = true
                }
            }
        }
        return cleaned.ifBlank { track.title.trim() }
    }

    fun artist(track: RadioTrack): String {
        var cleaned = track.artist.trim()
        for (prefix in listOf("prod.", "prod ", "producer ")) {
            if (cleaned.lowercase().startsWith(prefix)) {
                cleaned = cleaned.drop(prefix.length).trim()
            }
        }
        return cleaned.ifBlank { "Rios" }
    }

    /** "<Title> — <Artist>", the one line every surface shows. */
    fun line(track: RadioTrack): String = "${title(track)} — ${artist(track)}"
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
        screenInteractive: Boolean = true,
    ): AutoResumeDecision = when {
        !shouldAutoResume(reason) -> AutoResumeDecision.SKIP
        keyguardLocked || !screenInteractive -> AutoResumeDecision.DEFER_KEYGUARD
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

    // ---- Unlock force-start (round 3; pure, unit-tested) ----
    //
    // The reason-based resume above survived two Odin fix
    // attempts (0.5.8, then #123) without ever restarting
    // playback after unlock, so round 3 keys the unlock resume
    // off an explicit persisted fact instead of the pause-reason
    // state machine: wasPlayingBeforeLock is written at lock
    // time, and the unlock triggers force-start playback while
    // it is set. The flag is cleared only by a confirmed start
    // (player actually playing) or an explicit user pause/stop,
    // so no intermediate failure can spend it.

    /** How long after a confirmed unlock start stale auto-pauses are ignored. */
    const val UNLOCK_GUARD_MS: Long = 1_500L

    /**
     * wasPlayingBeforeLock after Rift backgrounds: set when
     * playback was running (or a mid-track player says a focus
     * loss beat ON_STOP to the pause), never for a user pause.
     * A backgrounding that finds nothing playing leaves an
     * already-set flag alone — only a confirmed start or a
     * user pause/stop clears it.
     */
    fun flagAfterBackground(
        currentFlag: Boolean,
        reason: RadioPauseReason,
        wasPlaying: Boolean,
        hasMidTrackPlayer: Boolean,
    ): Boolean = when {
        reason == RadioPauseReason.USER -> false
        wasPlaying || hasMidTrackPlayer -> true
        else -> currentFlag
    }

    /** How long to wait before re-sampling keyguard/interactive after a resume. */
    const val UNLOCK_SETTLE_MS: Long = 400L

    /** What an unlock trigger (USER_PRESENT / settled foreground) should do. */
    enum class UnlockDecision { FORCE_START, SKIP_USER_PAUSE, SKIP_NO_FLAG, DEFER_KEYGUARD }

    enum class ForceStartGate {
        START,
        SKIP_LOCKED_OR_SCREEN_OFF,
        SKIP_ALREADY_STARTED,
        SKIP_USER_PAUSE,
        SKIP_NO_FLAG,
    }

    /**
     * Force-start is allowed only after a settle re-check:
     * keyguard down, screen interactive, user still wants
     * playback, lock flag set, and this unlock has not already
     * consumed its one force-start.
     */
    fun forceStartAfterSettle(
        wasPlayingBeforeLock: Boolean,
        reason: RadioPauseReason,
        keyguardLocked: Boolean,
        screenInteractive: Boolean,
        alreadyForceStartedThisUnlock: Boolean,
    ): ForceStartGate = when {
        reason == RadioPauseReason.USER -> ForceStartGate.SKIP_USER_PAUSE
        alreadyForceStartedThisUnlock -> ForceStartGate.SKIP_ALREADY_STARTED
        !wasPlayingBeforeLock -> ForceStartGate.SKIP_NO_FLAG
        keyguardLocked || !screenInteractive -> ForceStartGate.SKIP_LOCKED_OR_SCREEN_OFF
        else -> ForceStartGate.START
    }

    fun unlockDecision(
        wasPlayingBeforeLock: Boolean,
        reason: RadioPauseReason,
        keyguardLocked: Boolean,
        screenInteractive: Boolean = true,
    ): UnlockDecision = when {
        reason == RadioPauseReason.USER -> UnlockDecision.SKIP_USER_PAUSE
        !wasPlayingBeforeLock -> UnlockDecision.SKIP_NO_FLAG
        keyguardLocked || !screenInteractive -> UnlockDecision.DEFER_KEYGUARD
        else -> UnlockDecision.FORCE_START
    }

    /**
     * The flag after a force-start attempt: cleared only when
     * playback is confirmed running. A start() that returned
     * without throwing is not confirmation — the caller checks
     * the player is actually playing.
     */
    fun flagAfterStartAttempt(flag: Boolean, confirmedPlaying: Boolean): Boolean =
        if (confirmedPlaying) false else flag

    /** Where an automatic pause came from, for the unlock guard. */
    enum class AutoPauseSource { FOCUS_LOSS, BACKGROUNDED }

    /**
     * True when an automatic pause arriving at [nowUptimeMs]
     * must be ignored as a stale lock-ordering event: focus
     * losses inside the guard window after a confirmed unlock
     * start are the previous lock's callbacks landing late
     * (the round-3 root-cause candidate), never a new user
     * intent. A backgrounding inside the window is deferred,
     * not ignored — the caller re-checks at guard expiry and
     * applies it if Rift is genuinely backgrounded then (a
     * real re-lock or game launch inside 1.5 s).
     */
    fun ignoreAutoPauseInGuard(
        source: AutoPauseSource,
        nowUptimeMs: Long,
        guardUntilUptimeMs: Long,
    ): Boolean = source == AutoPauseSource.FOCUS_LOSS && nowUptimeMs < guardUntilUptimeMs

    /** True when a backgrounding inside the guard window should be re-checked at expiry. */
    fun deferBackgroundInGuard(nowUptimeMs: Long, guardUntilUptimeMs: Long): Boolean =
        nowUptimeMs < guardUntilUptimeMs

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
 * User playback intent and the lock/screen gates that decide
 * whether Rift Radio may start or resume. Pure: the unit tests
 * drive events without Android.
 *
 * [userWantsPlayback] is true only after an explicit user play
 * (or a restore that was not a user pause). A user pause clears
 * it. Automatic triggers — transient focus regain, lifecycle
 * resume, power disconnect, charging/notification blade — may
 * resume only when that intent is set, playback was active when
 * a transient loss happened (for focus regain), and the device
 * is unlocked with the screen on. The one exception: playback
 * that was already running when the device locked may continue.
 */
object RadioPlaybackIntent {

    data class Snapshot(
        val userWantsPlayback: Boolean = false,
        val playing: Boolean = false,
        val playingWhenFocusLost: Boolean = false,
        val playingWhenLocked: Boolean = false,
        val keyguardLocked: Boolean = false,
        val screenInteractive: Boolean = true,
    )

    enum class Event {
        USER_PLAY,
        USER_PAUSE,
        FOCUS_LOSS_TRANSIENT,
        FOCUS_GAIN,
        POWER_DISCONNECTED,
        LIFECYCLE_RESUME,
        STARTUP_AUTOPLAY,
    }

    enum class Command { NONE, START, PAUSE }

    data class Decision(
        val command: Command,
        val snapshot: Snapshot,
        val why: String,
    )

    fun deviceBlocksAutoplay(keyguardLocked: Boolean, screenInteractive: Boolean): Boolean =
        keyguardLocked || !screenInteractive

    /**
     * Automatic start/resume is allowed when the user wants
     * playback and the device is unlocked with the screen on.
     * While locked or screen-off, only already-running playback
     * that was active at lock may continue.
     */
    fun mayAutoStart(snapshot: Snapshot): Boolean {
        if (!snapshot.userWantsPlayback) return false
        if (!deviceBlocksAutoplay(snapshot.keyguardLocked, snapshot.screenInteractive)) return true
        return snapshot.playing && snapshot.playingWhenLocked
    }

    fun reduce(snapshot: Snapshot, event: Event): Decision = when (event) {
        Event.USER_PLAY -> Decision(
            Command.START,
            snapshot.copy(userWantsPlayback = true, playing = true, playingWhenFocusLost = false),
            "user-play",
        )
        Event.USER_PAUSE -> Decision(
            Command.PAUSE,
            snapshot.copy(
                userWantsPlayback = false,
                playing = false,
                playingWhenFocusLost = false,
                playingWhenLocked = false,
            ),
            "user-pause",
        )
        Event.FOCUS_LOSS_TRANSIENT -> onFocusLossTransient(snapshot)
        Event.FOCUS_GAIN -> onFocusGain(snapshot)
        Event.POWER_DISCONNECTED -> Decision(
            Command.NONE,
            snapshot,
            if (deviceBlocksAutoplay(snapshot.keyguardLocked, snapshot.screenInteractive)) {
                "power-disconnect-blocked-locked-or-screen-off"
            } else {
                "power-disconnect-ignored"
            },
        )
        Event.LIFECYCLE_RESUME -> onLifecycleResume(snapshot)
        Event.STARTUP_AUTOPLAY -> onStartupAutoplay(snapshot)
    }

    fun onFocusLossTransient(snapshot: Snapshot): Decision {
        val active = snapshot.playing && snapshot.userWantsPlayback
        return Decision(
            if (active) Command.PAUSE else Command.NONE,
            snapshot.copy(
                playing = if (active) false else snapshot.playing,
                playingWhenFocusLost = active,
            ),
            if (active) "focus-loss-transient-pause" else "focus-loss-transient-ignored-not-playing",
        )
    }

    fun onFocusGain(snapshot: Snapshot): Decision {
        if (!snapshot.playingWhenFocusLost) {
            return Decision(Command.NONE, snapshot, "focus-gain-skip-not-playing-at-loss")
        }
        if (!snapshot.userWantsPlayback) {
            return Decision(
                Command.NONE,
                snapshot.copy(playingWhenFocusLost = false),
                "focus-gain-skip-user-pause",
            )
        }
        if (!mayAutoStart(snapshot.copy(playing = false))) {
            return Decision(Command.NONE, snapshot, "focus-gain-skip-locked-or-screen-off")
        }
        return Decision(
            Command.START,
            snapshot.copy(playing = true, playingWhenFocusLost = false),
            "focus-gain-resume",
        )
    }

    fun onLifecycleResume(snapshot: Snapshot): Decision {
        if (deviceBlocksAutoplay(snapshot.keyguardLocked, snapshot.screenInteractive)) {
            return Decision(Command.NONE, snapshot, "lifecycle-resume-skip-locked-or-screen-off")
        }
        if (!snapshot.userWantsPlayback) {
            return Decision(Command.NONE, snapshot, "lifecycle-resume-skip-user-pause")
        }
        if (snapshot.playing) {
            return Decision(Command.NONE, snapshot, "lifecycle-resume-already-playing")
        }
        if (!snapshot.playingWhenLocked && !snapshot.playingWhenFocusLost) {
            return Decision(Command.NONE, snapshot, "lifecycle-resume-skip-no-pending-resume")
        }
        return Decision(
            Command.START,
            snapshot.copy(playing = true, playingWhenLocked = false, playingWhenFocusLost = false),
            "lifecycle-resume",
        )
    }

    fun onStartupAutoplay(snapshot: Snapshot): Decision {
        if (!snapshot.userWantsPlayback) {
            return Decision(Command.NONE, snapshot, "startup-skip-user-pause")
        }
        if (deviceBlocksAutoplay(snapshot.keyguardLocked, snapshot.screenInteractive)) {
            return Decision(
                Command.NONE,
                snapshot.copy(playingWhenLocked = true),
                "startup-skip-locked-or-screen-off",
            )
        }
        return Decision(
            Command.START,
            snapshot.copy(playing = true),
            "startup-autoplay",
        )
    }

    fun withDevice(
        snapshot: Snapshot,
        keyguardLocked: Boolean,
        screenInteractive: Boolean,
    ): Snapshot {
        val nowBlocked = deviceBlocksAutoplay(keyguardLocked, screenInteractive)
        val wasBlocked = deviceBlocksAutoplay(snapshot.keyguardLocked, snapshot.screenInteractive)
        val playingWhenLocked = when {
            nowBlocked && !wasBlocked -> snapshot.playing && snapshot.userWantsPlayback
            else -> snapshot.playingWhenLocked
        }
        return snapshot.copy(
            keyguardLocked = keyguardLocked,
            screenInteractive = screenInteractive,
            playingWhenLocked = playingWhenLocked,
        )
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
            state.playing && state.current != null -> "Rift Radio · ${RadioDisplay.line(state.current)}"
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
    /** Release-asset base for [pack] — Pack 1's proven pattern, one release per pack. */
    private fun releaseBase(pack: RadioPackDef): String =
        "https://github.com/overclockedhq/Rift-Launcher/releases/download/${pack.releaseTag}"

    /** Local manifest copy next to the tracks (Pack 1 keeps its original name). */
    private fun manifestLocalName(pack: RadioPackDef): String =
        if (pack.id == "pack1") "manifest.json" else "manifest-${pack.id}.json"

    private val ENABLED_KEY = booleanPreferencesKey("radio_enabled")
    private val MIX_KEY = stringPreferencesKey("radio_mix")
    private val VOLUME_KEY = floatPreferencesKey("radio_volume")
    private val SHUFFLE_KEY = booleanPreferencesKey("radio_shuffle")
    private val LOFI_KEY = floatPreferencesKey("radio_lofi")
    private val MANIFEST_CACHE_KEY = stringPreferencesKey("radio_manifest_cache")
    private fun manifestCacheKey(packId: String) =
        if (packId == "pack1") MANIFEST_CACHE_KEY else stringPreferencesKey("radio_manifest_cache_$packId")
    private val SOURCE_KEY = stringPreferencesKey("radio_source")
    private val STARS_KEY = stringPreferencesKey("radio_user_stars")
    private val USE_STARS_KEY = booleanPreferencesKey("radio_use_my_stars")
    private val MY_PACK_KEY = stringPreferencesKey("radio_my_pack")
    private val PACK_ANNOUNCED_KEY = stringPreferencesKey("radio_pack_announced")
    private val REPEAT_KEY = stringPreferencesKey("radio_repeat")
    private val DETECTED_BPM_KEY = stringPreferencesKey("radio_detected_bpm")

    // Playback memory (0.5.8): where the radio left off, so a
    // restart resumes there instead of at the first track. The
    // order is the ordered track-id list (comma-joined; ids are
    // slugs) so a shuffled queue survives a restart intact.
    private val LAST_TRACK_KEY = stringPreferencesKey("radio_last_track_id")
    private val LAST_POSITION_KEY = intPreferencesKey("radio_last_position_ms")
    private val USER_PAUSED_KEY = booleanPreferencesKey("radio_user_paused")
    private val ORDER_KEY = stringPreferencesKey("radio_order_ids")

    // Unlock force-start (round 3): "playback was running when
    // the screen locked / Rift backgrounded", persisted at lock
    // time and cleared only by a confirmed start or an explicit
    // user pause/stop. See RadioMemoryLogic.unlockDecision.
    private val WAS_PLAYING_BEFORE_LOCK_KEY = booleanPreferencesKey("radio_was_playing_before_lock")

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

    /** Per-pack download lifecycle for the pack browser. */
    enum class PackStatus { NOT_DOWNLOADED, DOWNLOADING, INSTALLED, FAILED }

    data class PackState(val status: PackStatus, val percent: Int = 0)

    private val _packStates = MutableStateFlow<Map<String, PackState>>(emptyMap())
    val packStates: StateFlow<Map<String, PackState>> = _packStates

    fun packState(packId: String): PackState =
        _packStates.value[packId] ?: PackState(PackStatus.NOT_DOWNLOADED)

    private fun setPackState(packId: String, state: PackState) {
        _packStates.value = _packStates.value + (packId to state)
    }

    private val _sheetOpen = MutableStateFlow(false)
    val sheetOpen: StateFlow<Boolean> = _sheetOpen

    /** Panel repeat mode (Off/All/One), persisted; loaded in init. */
    private val _repeat = MutableStateFlow(RadioRepeat.OFF)
    val repeat: StateFlow<RadioRepeat> = _repeat

    /** BPM values detected from downloaded files, by track id (spec fix 3). */
    private val _detectedBpm = MutableStateFlow<Map<String, Int>>(emptyMap())
    val detectedBpm: StateFlow<Map<String, Int>> = _detectedBpm

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile private var appContext: Context? = null
    /** Loaded manifests by pack id (Pack 1 under "pack1"). */
    private var manifests: Map<String, RadioManifest> = emptyMap()
    private var downloadedIds: Set<String> = emptySet()

    // In-memory mirrors of the persisted packs state, loaded in
    // init and kept current by the setters, so order building
    // never waits on a DataStore read.
    private var sourceCache: RadioSource = RadioSource.ALL
    private var ratingsCache: Map<String, Int> = emptyMap()
    private var useMyStarsCache: Boolean = true
    private var myPackCache: List<String> = emptyList()

    /** Track to start once its pack finishes downloading. */
    private var pendingPlayTrackId: String? = null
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

    /**
     * Playback was running when Rift last backgrounded (screen
     * lock, game launch). Persisted at lock time; while set,
     * unlock triggers force-start playback. Cleared only by a
     * confirmed start or an explicit user pause/stop — never
     * by a failed attempt (see [RadioMemoryLogic]).
     */
    private var wasPlayingBeforeLock: Boolean = false

    /**
     * True when playback was active at the last transient
     * focus loss. AUDIOFOCUS_GAIN may resume only while this
     * is set — a notification sound after a user pause must
     * not restart the radio.
     */
    private var playingWhenFocusLost: Boolean = false

    /**
     * Uptime deadline of the post-unlock guard window: focus
     * losses arriving before it are stale lock-ordering
     * callbacks and are ignored (see
     * [RadioMemoryLogic.ignoreAutoPauseInGuard]).
     */
    private var unlockGuardUntilUptimeMs: Long = 0L

    /** Deferred backgrounding re-check armed inside the guard window. */
    private var guardRecheckJob: Job? = null

    /** Settle re-check before an unlock force-start. */
    private var unlockSettleJob: Job? = null

    /**
     * This unlock already consumed its one force-start.
     * Cleared when Rift backgrounds again.
     */
    private var forceStartedThisUnlock: Boolean = false

    /** A force-start is in flight; a second trigger must not start again. */
    private var forceStartInFlight: Boolean = false

    // ---- Prefs ----

    fun enabledFlow(context: Context): Flow<Boolean> =
        context.downloadsDataStore.data.map { it[ENABLED_KEY] ?: true }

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

    // ---- Packs state flows ----

    fun sourceFlow(context: Context): Flow<RadioSource> =
        context.downloadsDataStore.data.map { prefs ->
            runCatching { RadioSource.valueOf(prefs[SOURCE_KEY] ?: "") }.getOrDefault(RadioSource.ALL)
        }

    fun ratingsFlow(context: Context): Flow<Map<String, Int>> =
        context.downloadsDataStore.data.map { RadioStarsLogic.parse(it[STARS_KEY]) }

    fun useMyStarsFlow(context: Context): Flow<Boolean> =
        context.downloadsDataStore.data.map { it[USE_STARS_KEY] ?: true }

    fun myPackFlow(context: Context): Flow<List<String>> =
        context.downloadsDataStore.data.map { RadioMyPackLogic.parse(it[MY_PACK_KEY]) }

    /** Switch the now-playing source; the queue rebuilds from the new pool. */
    suspend fun setSource(context: Context, source: RadioSource) {
        context.downloadsDataStore.edit { it[SOURCE_KEY] = source.name }
        sourceCache = source
        rebuildOrder(avoidFirstId = current?.id)
    }

    /**
     * Rate [trackId] 1–5 stars (0 clears). A fresh rating pops
     * the Blade confirmation from the mockup ("Style rated —
     * your rotation updated"); clearing stays silent.
     */
    suspend fun setRating(context: Context, trackId: String, stars: Int) {
        val clamped = stars.coerceIn(0, 5)
        val updated = if (clamped == 0) ratingsCache - trackId else ratingsCache + (trackId to clamped)
        ratingsCache = updated
        context.downloadsDataStore.edit { it[STARS_KEY] = RadioStarsLogic.serialize(updated) }
        rebuildOrder(avoidFirstId = current?.id)
        if (clamped > 0) {
            val track = trackById(trackId)
            if (track != null) {
                RiftToastBus.enqueue(
                    kind = RiftToastKind.RADIO,
                    kicker = "RIFT RADIO",
                    title = "${RadioDisplay.title(track)} rated",
                    body = "${"★".repeat(clamped)}${"☆".repeat(5 - clamped)} · Your rotation updated — plays more often",
                    dedupeKey = "radio-rated-$trackId",
                )
            }
        }
    }

    /** "Use my stars" switch: off returns rotation to Rios's tiers; ratings are kept. */
    suspend fun setUseMyStars(context: Context, on: Boolean) {
        context.downloadsDataStore.edit { it[USE_STARS_KEY] = on }
        useMyStarsCache = on
        rebuildOrder(avoidFirstId = current?.id)
    }

    /** Clear every user rating (My Pack membership and files are untouched). */
    suspend fun resetRatings(context: Context) {
        ratingsCache = emptyMap()
        context.downloadsDataStore.edit { it[STARS_KEY] = "" }
        rebuildOrder(avoidFirstId = current?.id)
    }

    /**
     * Add/remove [trackId] in My Pack. A full pack (15) refuses
     * the add with a Blade heads-up. Removing never deletes the
     * track's file.
     */
    suspend fun toggleMyPack(context: Context, trackId: String): RadioMyPackLogic.ToggleResult {
        val (updated, result) = RadioMyPackLogic.toggle(myPackCache, trackId)
        if (result == RadioMyPackLogic.ToggleResult.FULL) {
            RiftToastBus.enqueue(
                kind = RiftToastKind.RADIO,
                kicker = "MY PACK",
                title = "My Pack is full",
                body = "${RadioMyPackLogic.MAX_TRACKS} tracks max — remove one to add another.",
                dedupeKey = "radio-mypack-full",
            )
            return result
        }
        myPackCache = updated
        context.downloadsDataStore.edit { it[MY_PACK_KEY] = RadioMyPackLogic.serialize(updated) }
        if (sourceCache == RadioSource.MY_PACK) rebuildOrder(avoidFirstId = current?.id)
        return result
    }

    /** Play [packId] as the source (mockup "▶ Play pack"); downloads first when needed. */
    fun playPack(packId: String) {
        val context = appContext ?: return
        scope.launch {
            setSource(context, RadioSourceLogic.forPack(packId))
            if (!enabledFlow(context).first()) {
                setEnabled(context, true)
                return@launch
            }
            val pool = downloadedPool()
            if (pool.isEmpty()) {
                downloadPack(packId)
            } else if ((_state.value as? State.Ready)?.playing != true) {
                val first = RadioQueue.order(pool, shuffleFlow(context).first(), Random.Default, tierOf = ::effectiveTier).first()
                pauseReason = RadioPauseReason.NONE
                persistUserPaused(false)
                playTrack(first, currentMix(), userInitiated = true)
            }
        }
    }

    /** Play My Pack (mockup "▶ Play My Pack"); below the minimum it explains itself instead. */
    fun playMyPack() {
        val context = appContext ?: return
        scope.launch {
            if (!RadioMyPackLogic.canPlay(myPackCache)) {
                RiftToastBus.enqueue(
                    kind = RiftToastKind.RADIO,
                    kicker = "MY PACK",
                    title = "My Pack needs ${RadioMyPackLogic.MIN_TRACKS} tracks",
                    body = "Tap + on tracks in any pack to build yours.",
                    dedupeKey = "radio-mypack-min",
                )
                return@launch
            }
            setSource(context, RadioSource.MY_PACK)
            if (!enabledFlow(context).first()) {
                setEnabled(context, true)
                return@launch
            }
            val pool = downloadedPool()
            if (pool.isEmpty()) {
                // Nothing downloaded yet: fetch the packs My Pack draws from.
                myPackCache.mapNotNull { trackById(it)?.packId }.distinct().forEach { downloadPack(it) }
            } else if ((_state.value as? State.Ready)?.playing != true) {
                val first = RadioQueue.order(pool, shuffleFlow(context).first(), Random.Default, tierOf = ::effectiveTier).first()
                pauseReason = RadioPauseReason.NONE
                persistUserPaused(false)
                playTrack(first, currentMix(), userInitiated = true)
            }
        }
    }

    private fun effectiveTier(track: RadioTrack): Int =
        RadioStarsLogic.effectiveTier(track, ratingsCache, useMyStarsCache)

    /** Downloaded tracks in the current source pool — what playback can actually start. */
    private fun downloadedPool(): List<RadioTrack> =
        RadioSourceLogic.pool(sourceCache, allTracks(), myPackCache).filter { it.id in downloadedIds }

    /** Every known track across packs, pack order then manifest order. */
    fun allTracks(): List<RadioTrack> =
        RADIO_PACKS.flatMap { pack -> manifests[pack.id]?.tracks ?: emptyList() }

    fun packTracks(packId: String): List<RadioTrack> = manifests[packId]?.tracks ?: emptyList()

    fun trackById(trackId: String): RadioTrack? = allTracks().firstOrNull { it.id == trackId }

    /** Tracks in the current source pool (downloaded or not) — the sheet's station list. */
    fun sourceTracks(): List<RadioTrack> = RadioSourceLogic.pool(sourceCache, allTracks(), myPackCache)

    fun currentSource(): RadioSource = sourceCache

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
            ready.playing -> playTrack(track, mix, position, userInitiated = true)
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
            val prefs = context.downloadsDataStore.data.first()
            val loaded = mutableMapOf<String, RadioManifest>()
            for (pack in RADIO_PACKS) {
                if (pack.comingSoon) continue
                val cached = prefs[manifestCacheKey(pack.id)] ?: continue
                val parsed = runCatching {
                    json.decodeFromString(RadioManifest.serializer(), cached)
                }.getOrNull() ?: continue
                loaded[pack.id] = parsed.withPackId(pack.id)
            }
            manifests = loaded
            sourceCache = runCatching { RadioSource.valueOf(prefs[SOURCE_KEY] ?: "") }
                .getOrDefault(RadioSource.ALL)
            ratingsCache = RadioStarsLogic.parse(prefs[STARS_KEY])
            useMyStarsCache = prefs[USE_STARS_KEY] ?: true
            myPackCache = RadioMyPackLogic.parse(prefs[MY_PACK_KEY])
            _repeat.value = runCatching { RadioRepeat.valueOf(prefs[REPEAT_KEY] ?: "") }
                .getOrDefault(RadioRepeat.OFF)
            _detectedBpm.value = (prefs[DETECTED_BPM_KEY] ?: "").split(',')
                .mapNotNull { part ->
                    val pieces = part.split(':')
                    val bpm = pieces.getOrNull(1)?.toIntOrNull()
                    if (pieces.size == 2 && bpm != null && bpm > 0) pieces[0] to bpm else null
                }.toMap()
            refreshDownloaded()
            // A relaunch is not a user play intent: a persisted
            // user pause restores paused (see becomeReady).
            if (enabledFlow(context).first()) enable(userInitiated = false)
            // Learn about packs whose manifest we have never seen
            // (Pack 2's first drop) so the browser can list their
            // tracks and the Blade can announce them. Best-effort:
            // an unpublished release just stays unknown until the
            // user taps Download.
            for (pack in RADIO_PACKS) {
                if (pack.comingSoon || manifests.containsKey(pack.id)) continue
                withContext(Dispatchers.IO) { fetchManifest(context, pack) }?.let { fetched ->
                    manifests = manifests + (pack.id to fetched)
                    refreshDownloaded()
                    announcePackIfNew(context, pack, fetched)
                }
            }
        }
    }

    /** Stamp every track with its pack id (manifests don't carry it). */
    private fun RadioManifest.withPackId(packId: String): RadioManifest =
        copy(tracks = tracks.map { it.copy(packId = packId) })

    /**
     * Blade announcement for a pack whose manifest just became
     * known (mockup Screen 1: "a Blade toast announces them").
     * Fires once per pack, and only while it still needs a
     * download — an installed pack needs no announcement.
     */
    private suspend fun announcePackIfNew(context: Context, pack: RadioPackDef, fetched: RadioManifest) {
        val announced = context.downloadsDataStore.data.first()[PACK_ANNOUNCED_KEY]
            ?.split(',')?.toSet() ?: emptySet()
        if (pack.id in announced) return
        val allDownloaded = fetched.tracks.all { it.id in downloadedIds }
        if (!allDownloaded) {
            RiftToastBus.enqueue(
                kind = RiftToastKind.RADIO,
                kicker = "NEW PACK",
                title = "${pack.name} is here",
                body = "${fetched.tracks.size} tracks by Rios — open Settings → Radio to download.",
                dedupeKey = "radio-pack-new-${pack.id}",
            )
        }
        context.downloadsDataStore.edit {
            it[PACK_ANNOUNCED_KEY] = (announced + pack.id).joinToString(",")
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
        val now = SystemClock.uptimeMillis()
        if (RadioMemoryLogic.deferBackgroundInGuard(now, unlockGuardUntilUptimeMs)) {
            // Inside the post-unlock guard window this may be
            // the lock's own ON_STOP landing late, after the
            // unlock already restarted playback. Defer: at
            // guard expiry, apply the backgrounding only if
            // Rift is genuinely backgrounded then (keyguard up
            // again, or a game in front).
            RadioDiagnostics.record(
                "background-deferred",
                "guardRemainingMs=${unlockGuardUntilUptimeMs - now} playing=${ready.playing}",
            )
            guardRecheckJob?.cancel()
            guardRecheckJob = scope.launch {
                delay(unlockGuardUntilUptimeMs - SystemClock.uptimeMillis())
                val stillBackgrounded = deviceBlocksAutoplay() || !windowFocused
                RadioDiagnostics.record(
                    "background-recheck",
                    "stillBackgrounded=$stillBackgrounded keyguard=${isKeyguardLocked()} " +
                        "interactive=${isScreenInteractive()} windowFocused=$windowFocused",
                )
                if (stillBackgrounded) onRiftBackgrounded()
            }
            return
        }
        // No resume attempts while backgrounded/locked: the
        // unlock triggers (focus regain, USER_PRESENT) start
        // a fresh attempt then.
        autoResumeRetryJob?.cancel()
        autoResumeRetryJob = null
        unlockSettleJob?.cancel()
        unlockSettleJob = null
        forceStartedThisUnlock = false
        forceStartInFlight = false
        val before = pauseReason
        val midTrack = hasMidTrackPlayer()
        pauseReason = RadioMemoryLogic.backgroundReason(
            current = pauseReason,
            wasPlaying = ready.playing,
            hasMidTrackPlayer = midTrack,
        )
        // Round 3: record the unlock fact at lock time. While
        // this flag is set, the unlock triggers force-start
        // playback; only a confirmed start (or a user
        // pause/stop) clears it.
        wasPlayingBeforeLock = RadioMemoryLogic.flagAfterBackground(
            currentFlag = wasPlayingBeforeLock,
            reason = pauseReason,
            wasPlaying = ready.playing,
            hasMidTrackPlayer = midTrack,
        )
        persistWasPlayingBeforeLock()
        Log.d(
            TAG,
            "backgrounded playing=${ready.playing} reason $before->$pauseReason track=${current?.id}",
        )
        RadioDiagnostics.record(
            "lock",
            "playing=${ready.playing} reason=$before->$pauseReason " +
                "wasPlayingBeforeLock=$wasPlayingBeforeLock " +
                "keyguard=${isKeyguardLocked()} interactive=${isScreenInteractive()} " +
                "track=${current?.id} ${playerStateSummary()}",
        )
        refreshDiagSnapshot()
        if (!ready.playing) {
            saveMemory()
            return
        }
        fadeOutAndPause()
    }

    /**
     * Rift's window focus, fed by MainActivity's
     * onWindowFocusChanged. The guard re-check's foreground
     * signal: keyguard down + window focused == genuinely
     * back in Rift; anything else at guard expiry means the
     * deferred backgrounding was real.
     */
    @Volatile private var windowFocused: Boolean = false

    fun onWindowFocusChanged(hasFocus: Boolean) {
        windowFocused = hasFocus
        if (hasFocus) onWindowFocusRegained()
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
        val decision = RadioPlaybackIntent.reduce(
            playbackSnapshot(),
            RadioPlaybackIntent.Event.LIFECYCLE_RESUME,
        )
        logIntent(decision, "foreground")
        RadioDiagnostics.record(
            "lifecycle",
            "foreground sampled keyguard=${isKeyguardLocked()} interactive=${isScreenInteractive()} " +
                "— settle ${RadioMemoryLogic.UNLOCK_SETTLE_MS}ms before any force-start",
        )
        // Never force-start on the first foreground sample: a
        // charging blade / lock-screen wake can resume the
        // activity while the keyguard is still up, and the
        // first keyguard read can land before the state settles.
        scheduleUnlockSettle("foreground")
    }

    /**
     * The launcher window regained focus. Fingerprint unlock
     * can regain focus without an ON_RESUME (the activity was
     * already resumed behind the keyguard — the same ordering
     * the 0.5.8 immersive re-apply covers), so focus regain
     * is its own resume trigger, not just a bar re-hide.
     */
    fun onWindowFocusRegained() {
        RadioDiagnostics.record(
            "lifecycle",
            "focus sampled keyguard=${isKeyguardLocked()} interactive=${isScreenInteractive()} " +
                "— coalesced into unlock settle, no independent force-start",
        )
        scheduleUnlockSettle("focus")
    }

    /** The keyguard was dismissed (ACTION_USER_PRESENT): the definitive unlock signal. */
    fun onUserPresent() {
        RadioDiagnostics.record(
            "lifecycle",
            "user-present sampled keyguard=${isKeyguardLocked()} interactive=${isScreenInteractive()}",
        )
        scheduleUnlockSettle("user-present")
    }

    /**
     * Wait [RadioMemoryLogic.UNLOCK_SETTLE_MS], then re-read
     * keyguard and interactive. Force-start only if both say
     * the user is actually in an unlocked, interactive session.
     */
    private fun scheduleUnlockSettle(trigger: String) {
        unlockSettleJob?.cancel()
        unlockSettleJob = scope.launch {
            delay(RadioMemoryLogic.UNLOCK_SETTLE_MS)
            val locked = isKeyguardLocked()
            val interactive = isScreenInteractive()
            val gate = RadioMemoryLogic.forceStartAfterSettle(
                wasPlayingBeforeLock = wasPlayingBeforeLock,
                reason = pauseReason,
                keyguardLocked = locked,
                screenInteractive = interactive,
                alreadyForceStartedThisUnlock = forceStartedThisUnlock || forceStartInFlight,
            )
            RadioDiagnostics.record(
                "settle",
                "trigger=$trigger gate=$gate keyguard=$locked interactive=$interactive " +
                    "wasPlayingBeforeLock=$wasPlayingBeforeLock reason=$pauseReason " +
                    "alreadyStarted=$forceStartedThisUnlock inFlight=$forceStartInFlight " +
                    playerStateSummary(),
            )
            refreshDiagSnapshot()
            if (gate != RadioMemoryLogic.ForceStartGate.START) return@launch
            autoResume(trigger)
        }
    }

    private fun isKeyguardLocked(): Boolean {
        val context = appContext ?: return true
        val keyguard = context.getSystemService(KeyguardManager::class.java) ?: return true
        return runCatching { keyguard.isKeyguardLocked }.getOrDefault(true)
    }

    private fun isScreenInteractive(): Boolean {
        val context = appContext ?: return false
        val power = context.getSystemService(PowerManager::class.java) ?: return false
        return runCatching { power.isInteractive }.getOrDefault(false)
    }

    /** Keyguard up or screen off: automatic start/resume is blocked. */
    private fun deviceBlocksAutoplay(): Boolean =
        RadioPlaybackIntent.deviceBlocksAutoplay(isKeyguardLocked(), isScreenInteractive())

    private fun playbackSnapshot(): RadioPlaybackIntent.Snapshot {
        val playing = (_state.value as? State.Ready)?.playing == true
        return RadioPlaybackIntent.Snapshot(
            userWantsPlayback = pauseReason != RadioPauseReason.USER,
            playing = playing,
            playingWhenFocusLost = playingWhenFocusLost,
            playingWhenLocked = wasPlayingBeforeLock,
            keyguardLocked = isKeyguardLocked(),
            screenInteractive = isScreenInteractive(),
        )
    }

    private fun logIntent(decision: RadioPlaybackIntent.Decision, trigger: String) {
        RadioDiagnostics.record(
            "intent",
            "trigger=$trigger command=${decision.command} why=${decision.why} " +
                "userWants=${decision.snapshot.userWantsPlayback} playing=${decision.snapshot.playing} " +
                "focusLostPlaying=${decision.snapshot.playingWhenFocusLost} " +
                "playingWhenLocked=${decision.snapshot.playingWhenLocked} " +
                "keyguard=${decision.snapshot.keyguardLocked} " +
                "interactive=${decision.snapshot.screenInteractive} " +
                "reason=$pauseReason ${playerStateSummary()}",
        )
    }

    /**
     * Automatic start/resume gate. User Play is not routed
     * through here. Logs every decision under RiftRadioDiag.
     */
    private fun allowAutomaticStart(trigger: String): Boolean {
        val snapshot = playbackSnapshot()
        val allowed = RadioPlaybackIntent.mayAutoStart(snapshot)
        RadioDiagnostics.record(
            "auto-start-gate",
            "trigger=$trigger allowed=$allowed userWants=${snapshot.userWantsPlayback} " +
                "playing=${snapshot.playing} playingWhenLocked=${snapshot.playingWhenLocked} " +
                "keyguard=${snapshot.keyguardLocked} interactive=${snapshot.screenInteractive} " +
                "reason=$pauseReason",
        )
        return allowed
    }

    // ---- Unlock force-start + diagnostics (round 3) ----

    /**
     * One-line player state for diagnostics. MediaPlayer has
     * no public state getter, so this derives it from the
     * observable signals (isPlaying / position / duration);
     * a throwing read is itself the signal (error state).
     */
    private fun playerStateSummary(): String {
        val mp = player ?: return "player=null"
        return runCatching {
            "playing=${mp.isPlaying} posMs=${mp.currentPosition} durMs=${mp.duration}"
        }.getOrElse { "player=error(${it.javaClass.simpleName})" }
    }

    /** Refresh the diagnostics snapshot line (Settings → Radio readout header). */
    private fun refreshDiagSnapshot() {
        val ready = _state.value as? State.Ready
        RadioDiagnostics.updateSnapshot(
            "state=${_state.value::class.simpleName} playing=${ready?.playing} " +
                "reason=$pauseReason wasPlayingBeforeLock=$wasPlayingBeforeLock " +
                "focusLostPlaying=$playingWhenFocusLost " +
                "keyguard=${isKeyguardLocked()} interactive=${isScreenInteractive()} " +
                "forceStartedThisUnlock=$forceStartedThisUnlock " +
                "track=${current?.id} ${playerStateSummary()}",
        )
    }

    /** Persist [wasPlayingBeforeLock] (captured now, like [persistMemory]). */
    private fun persistWasPlayingBeforeLock() {
        val flag = wasPlayingBeforeLock
        val context = appContext ?: return
        scope.launch { context.downloadsDataStore.edit { it[WAS_PLAYING_BEFORE_LOCK_KEY] = flag } }
    }

    /**
     * Clear the unlock flag because playback is confirmed
     * running (or the user explicitly stopped it). The only
     * two ways the flag ever clears.
     */
    private fun clearWasPlayingBeforeLock(why: String) {
        if (!wasPlayingBeforeLock) return
        wasPlayingBeforeLock = false
        persistWasPlayingBeforeLock()
        RadioDiagnostics.record("flag-cleared", "why=$why")
        refreshDiagSnapshot()
    }

    fun openSheet() { _sheetOpen.value = true }
    fun closeSheet() { _sheetOpen.value = false }
    fun toggleSheet() { _sheetOpen.value = !_sheetOpen.value }

    /** Cycle the panel repeat toggle Off -> All -> One and persist it. */
    fun cycleRepeat() {
        val next = RadioPanelLogic.repeatAfter(_repeat.value)
        _repeat.value = next
        val context = appContext ?: return
        scope.launch { context.downloadsDataStore.edit { it[REPEAT_KEY] = next.name } }
    }

    /**
     * Detect BPM from a downloaded track file's metadata (Vorbis
     * comment in the header) and cache it, for tracks whose
     * manifest BPM is null (spec fix 3, e.g. Clouds). No-op when
     * the manifest already has a BPM or a value is cached.
     */
    fun detectBpm(track: RadioTrack) {
        if (RadioPanelLogic.bpmFor(track, _detectedBpm.value) != null) return
        val context = appContext ?: return
        scope.launch {
            val bpm = withContext(Dispatchers.IO) {
                val location = RiftStorage.find(context, RiftStorage.Folder.RADIO, radioLocalName(track, RadioMix.BED))
                    ?: RiftStorage.find(context, RiftStorage.Folder.RADIO, radioLocalName(track, RadioMix.FULL))
                    ?: return@withContext null
                runCatching {
                    context.contentResolver.openInputStream(RiftStorage.uriOf(location))?.use { input ->
                        val header = ByteArray(65_536)
                        val read = input.read(header)
                        if (read <= 0) null
                        else RadioPanelLogic.parseBpmMetadata(String(header, 0, read, Charsets.ISO_8859_1))
                    }
                }.getOrNull()
            } ?: return@launch
            _detectedBpm.value = _detectedBpm.value + (track.id to bpm)
            context.downloadsDataStore.edit { prefs ->
                prefs[DETECTED_BPM_KEY] = _detectedBpm.value.entries
                    .joinToString(",") { "${it.key}:${it.value}" }
            }
        }
    }

    /** The station's tracks across packs (empty until a manifest is known). */
    fun manifestTracks(): List<RadioTrack> = allTracks()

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
            if (downloadedPool().isEmpty()) {
                // First enable (or an empty source pool): download
                // what's missing; completion starts playback.
                startDownload()
            } else {
                becomeReady(autoplay = true)
            }
        }
    }

    private fun disable() {
        downloadJob?.cancel()
        downloadJob = null
        packDownloads.values.forEach { it.cancel() }
        packDownloads.clear()
        autoResumeRetryJob?.cancel()
        autoResumeRetryJob = null
        guardRecheckJob?.cancel()
        guardRecheckJob = null
        unlockSettleJob?.cancel()
        unlockSettleJob = null
        forceStartedThisUnlock = false
        forceStartInFlight = false
        // Turning the radio off is an explicit user stop: the
        // lock flag clears with it.
        clearWasPlayingBeforeLock("radio-off")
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
            // Round 3: a persisted lock flag survives process
            // death while locked — the unlock triggers (or
            // this startup autoplay) still owe the resume.
            wasPlayingBeforeLock = memory.wasPlayingBeforeLock && !memory.userPaused
            RadioDiagnostics.record(
                "startup",
                "userPaused=${memory.userPaused} wasPlayingBeforeLock=$wasPlayingBeforeLock " +
                    "track=${memory.trackId} posMs=${memory.positionMs}",
            )
            // Restore the saved track + position; a missing saved
            // track (or first-ever start) falls back to a shuffle
            // pick — never the deterministic first track.
            val choice = RadioMemoryLogic.chooseStartTrack(
                RadioSourceLogic.pool(sourceCache, allTracks(), myPackCache), downloadedIds,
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
                delay(RadioMemoryLogic.UNLOCK_SETTLE_MS)
                val startup = RadioPlaybackIntent.reduce(
                    playbackSnapshot().copy(userWantsPlayback = true),
                    RadioPlaybackIntent.Event.STARTUP_AUTOPLAY,
                )
                logIntent(startup, "startup")
                RadioDiagnostics.record(
                    "startup",
                    "settle recheck keyguard=${isKeyguardLocked()} interactive=${isScreenInteractive()}",
                )
                if (startup.command != RadioPlaybackIntent.Command.START || deviceBlocksAutoplay()) {
                    // Locked or screen off: prepare paused and
                    // owe the resume to the unlock triggers.
                    prepareAndMaybePlay(choice.track, currentMix(), choice.startAtMs, autoplay = false)
                    pauseReason = RadioPauseReason.BACKGROUND
                    wasPlayingBeforeLock = true
                    persistWasPlayingBeforeLock()
                    Log.d(TAG, "startup autoplay deferred reason=BACKGROUND track=${choice.track.id}")
                    RadioDiagnostics.record(
                        "startup",
                        "autoplay deferred track=${choice.track.id} " +
                            "keyguard=${isKeyguardLocked()} interactive=${isScreenInteractive()} " +
                            playerStateSummary(),
                    )
                    return@launch
                }
                playTrack(choice.track, currentMix(), choice.startAtMs)
                // A start that could not play yet (audio focus
                // denied behind the keyguard on a relaunch) is
                // a background pause, not a dead end: the
                // unlock triggers retry it. Round 3: the lock
                // flag carries the same debt explicitly.
                if ((_state.value as? State.Ready)?.playing != true) {
                    pauseReason = RadioPauseReason.BACKGROUND
                    wasPlayingBeforeLock = true
                    persistWasPlayingBeforeLock()
                    Log.d(TAG, "startup autoplay deferred reason=BACKGROUND track=${choice.track.id}")
                    RadioDiagnostics.record(
                        "startup",
                        "autoplay deferred track=${choice.track.id} ${playerStateSummary()}",
                    )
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
        val wasPlayingBeforeLock: Boolean,
    )

    private suspend fun readMemory(context: Context): MemorySnapshot {
        val prefs = context.downloadsDataStore.data.first()
        return MemorySnapshot(
            trackId = prefs[LAST_TRACK_KEY],
            positionMs = prefs[LAST_POSITION_KEY] ?: 0,
            userPaused = prefs[USER_PAUSED_KEY] ?: false,
            orderIds = prefs[ORDER_KEY]?.split(',')?.filter { it.isNotBlank() } ?: emptyList(),
            wasPlayingBeforeLock = prefs[WAS_PLAYING_BEFORE_LOCK_KEY] ?: false,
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
        val tracks = downloadedPool()
        if (tracks.isEmpty()) return
        val context = appContext ?: return
        val shuffle = shuffleFlow(context).first()
        order = if (shuffle && memory.orderIds.isNotEmpty()) {
            val byId = tracks.associateBy { it.id }
            val savedIds = memory.orderIds.toSet()
            val restored = memory.orderIds.mapNotNull { byId[it] }
            val missing = tracks.filter { it.id !in savedIds }
            restored + RadioQueue.order(missing, shuffle = true, Random.Default, tierOf = ::effectiveTier)
        } else {
            RadioQueue.order(tracks, shuffle, Random.Default, avoidFirstId = null, tierOf = ::effectiveTier)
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

    /**
     * Download (or finish downloading) what the current source
     * needs: Pack 1 always (the station's base pack), plus any
     * pack the source draws from. Safe to call when Ready.
     */
    fun startDownload() {
        val needed = mutableListOf("pack1")
        sourceCache.packId?.let { if (it !in needed) needed += it }
        if (sourceCache == RadioSource.MY_PACK) {
            myPackCache.mapNotNull { trackById(it)?.packId }.distinct()
                .forEach { if (it !in needed) needed += it }
        }
        needed.forEach { downloadPack(it) }
    }

    fun retryDownload() = startDownload()

    /** Download [packId]'s missing files (SHA-256 verified, Pack 1's pattern). */
    fun downloadPack(packId: String) {
        val pack = radioPackById(packId) ?: return
        if (pack.comingSoon) return
        if (packDownloads[packId]?.isActive == true) return
        packDownloads[packId] = scope.launch { runPackDownload(pack) }
        downloadJob = packDownloads[packId]
    }

    private val packDownloads = mutableMapOf<String, Job>()

    private suspend fun runPackDownload(pack: RadioPackDef) {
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
            setPackState(pack.id, PackState(PackStatus.DOWNLOADING, 0))
            _state.value = State.Downloading(percent = 0, phase = phase)
            val fetched = withContext(Dispatchers.IO) { fetchManifest(context, pack) }
                ?: run {
                    moveTo(RadioDownloadPhase.FAILED)
                    setPackState(pack.id, PackState(PackStatus.FAILED))
                    // The global Failed state is the station-level
                    // signal (pill + sheet retry); a side pack
                    // failing while music plays must not kill it,
                    // and a download started while the radio is
                    // off fails on its card, not the pill.
                    if ((_state.value as? State.Ready)?.playing != true && enabledFlow(context).first()) {
                        _state.value = State.Failed("Couldn't reach ${pack.name}. Check the connection and retry.")
                    } else if (!enabledFlow(context).first()) {
                        _state.value = (_state.value as? State.Ready) ?: State.Off
                    }
                    return
                }
            manifests = manifests + (pack.id to fetched)
            context.downloadsDataStore.edit {
                it[manifestCacheKey(pack.id)] = json.encodeToString(RadioManifest.serializer(), fetched)
            }
            announcePackIfNew(context, pack, fetched)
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
                    val pct = percentOf(doneBytes, totalBytes)
                    setPackState(pack.id, PackState(PackStatus.DOWNLOADING, pct))
                    _state.value = State.Downloading(pct, phase)
                    continue
                }
                val ok = withContext(Dispatchers.IO) {
                    val staged = RiftStorage.stagingFile(context, localName)
                    val downloaded = RiftDownload.toFile("${releaseBase(pack)}/${radioAssetName(track, mix)}", staged) { done, _ ->
                        val overall = doneBytes + done
                        scope.launch {
                            val pct = percentOf(overall, totalBytes)
                            setPackState(pack.id, PackState(PackStatus.DOWNLOADING, pct))
                            _state.value = State.Downloading(pct, phase)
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
                    setPackState(pack.id, PackState(PackStatus.FAILED))
                    if ((_state.value as? State.Ready)?.playing != true && enabledFlow(context).first()) {
                        _state.value = State.Failed("Download failed on ${RadioDisplay.title(track)}. Tap to retry.")
                    } else if (!enabledFlow(context).first()) {
                        _state.value = (_state.value as? State.Ready) ?: State.Off
                    }
                    return
                }
                doneBytes += entry.bytes
                val pct = percentOf(doneBytes, totalBytes)
                setPackState(pack.id, PackState(PackStatus.DOWNLOADING, pct))
                _state.value = State.Downloading(pct, phase)
            }

            if (!moveTo(RadioDownloadPhase.VERIFYING)) return
            setPackState(pack.id, PackState(PackStatus.DOWNLOADING, 100))
            _state.value = State.Downloading(percent = 100, phase = phase)
            refreshDownloaded()
            if (!moveTo(RadioDownloadPhase.READY)) return
            setPackState(pack.id, PackState(PackStatus.INSTALLED, 100))
            val pending = pendingPlayTrackId
            val readyNow = _state.value as? State.Ready
            when {
                pending != null && pending in downloadedIds -> {
                    pendingPlayTrackId = null
                    playTrackById(pending)
                }
                // Already playing: the new pack just joins the
                // pool — never restart the current track for it.
                readyNow?.playing == true -> rebuildOrder(avoidFirstId = current?.id)
                enabledFlow(context).first() -> becomeReady(autoplay = true)
                // Downloaded while the radio is off: files land,
                // the pill goes back to sleep.
                else -> _state.value = readyNow ?: State.Off
            }
        } catch (e: Exception) {
            Log.w(TAG, "Radio pack download failed: ${e.message}")
            setPackState(pack.id, PackState(PackStatus.FAILED))
            if ((_state.value as? State.Ready)?.playing != true && enabledFlow(context).first()) {
                _state.value = State.Failed("Download failed. Tap to retry.")
            } else if (!enabledFlow(context).first()) {
                _state.value = (_state.value as? State.Ready) ?: State.Off
            }
        }
    }

    private fun percentOf(done: Long, total: Long): Int =
        if (total <= 0L) 0 else ((done * 100L) / total).toInt().coerceIn(0, 100)

    private fun fetchManifest(context: Context, pack: RadioPackDef): RadioManifest? {
        val staged = RiftStorage.stagingFile(context, manifestLocalName(pack))
        if (!RiftDownload.toFile("${releaseBase(pack)}/manifest.json", staged)) {
            staged.delete()
            return null
        }
        val parsed = runCatching {
            json.decodeFromString(RadioManifest.serializer(), staged.readText()).withPackId(pack.id)
        }.getOrNull()
        if (parsed != null) {
            // Keep a copy next to the tracks so the folder explains itself.
            RiftStorage.commit(context, RiftStorage.Folder.RADIO, manifestLocalName(pack), staged)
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
        val tracks = allTracks()
        if (tracks.isEmpty()) return
        downloadedIds = withContext(Dispatchers.IO) {
            tracks.filter { track ->
                listOf(RadioMix.BED, RadioMix.FULL).all { mix ->
                    RiftStorage.exists(context, RiftStorage.Folder.RADIO, radioLocalName(track, mix))
                }
            }.map { it.id }.toSet()
        }
        // Pack browser states: a pack reads INSTALLED only when
        // every track's files are on device; an in-flight
        // download keeps its live percent.
        for (pack in RADIO_PACKS) {
            if (pack.comingSoon) continue
            val packTracks = packTracks(pack.id)
            val current = packState(pack.id)
            if (current.status == PackStatus.DOWNLOADING) continue
            val installed = packTracks.isNotEmpty() && packTracks.all { it.id in downloadedIds }
            setPackState(
                pack.id,
                if (installed) PackState(PackStatus.INSTALLED, 100)
                else if (current.status == PackStatus.FAILED) current
                else PackState(PackStatus.NOT_DOWNLOADED),
            )
        }
        val ready = _state.value as? State.Ready
        if (ready != null) _state.value = ready.copy(downloadedIds = downloadedIds)
    }

    // ---- Delete ----

    /** Remove one track's files (both mixes). It can be re-downloaded from Settings. */
    fun deleteTrack(trackId: String) {
        val context = appContext ?: return
        val track = trackById(trackId) ?: return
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
            _packStates.value = RADIO_PACKS.associate { it.id to PackState(PackStatus.NOT_DOWNLOADED) }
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
            // Repair: Pack 1 plus every pack with files already
            // on device (a partial pack finishes; untouched packs
            // stay untouched).
            val started = RADIO_PACKS.filter { pack ->
                !pack.comingSoon && (pack.id == "pack1" ||
                    packTracks(pack.id).any { it.id in downloadedIds })
            }
            started.forEach { downloadPack(it.id) }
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
        scope.launch { playTrack(nextTrack, currentMix(), userInitiated = true) }
    }

    /**
     * Previous track in the current order (wraps). Panel rule:
     * more than 3 seconds in, Prev restarts the current track.
     */
    fun previous() {
        val position = progress()?.first ?: 0
        val currentTrack = current
        if (currentTrack != null &&
            RadioPanelLogic.prevAction(position) == RadioPanelLogic.PrevAction.RESTART
        ) {
            pauseReason = RadioPauseReason.NONE
            persistUserPaused(false)
            scope.launch { playTrack(currentTrack, currentMix(), userInitiated = true) }
            return
        }
        if (order.isEmpty()) return
        val index = order.indexOfFirst { it.id == current?.id }
        val prev = order[if (index <= 0) order.lastIndex else index - 1]
        pauseReason = RadioPauseReason.NONE
        persistUserPaused(false)
        scope.launch { playTrack(prev, currentMix(), userInitiated = true) }
    }

    /** Control center Radio tile: (position ms, duration ms) of the current track, or null. */
    fun progress(): Pair<Int, Int>? = runCatching {
        val mp = player ?: return null
        val d = mp.duration
        if (d <= 0) null else mp.currentPosition to d
    }.getOrNull()

    /** Seek by [deltaMs] inside the current track (panel progress Left/Right, +/-5s). */
    fun seekBy(deltaMs: Int) {
        val (position, duration) = progress() ?: return
        val target = RadioPanelLogic.seekTarget(position, deltaMs, duration)
        runCatching { player?.seekTo(target) }
        pendingStartMs = target
        saveMemory()
    }

    /** Seek to a fraction of the current track (panel progress tap). */
    fun seekToFraction(fraction: Float) {
        val (_, duration) = progress() ?: return
        val target = RadioPanelLogic.seekTarget(0, (duration * fraction.coerceIn(0f, 1f)).toInt(), duration)
        runCatching { player?.seekTo(target) }
        pendingStartMs = target
        saveMemory()
    }

    fun playTrackById(trackId: String) {
        val context = appContext ?: return
        val track = trackById(trackId) ?: return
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
            playTrack(track, currentMix(), userInitiated = true)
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
        if (reason != RadioPauseReason.USER &&
            RadioMemoryLogic.ignoreAutoPauseInGuard(
                RadioMemoryLogic.AutoPauseSource.FOCUS_LOSS,
                SystemClock.uptimeMillis(),
                unlockGuardUntilUptimeMs,
            )
        ) {
            // Stale lock-ordering callback landing inside the
            // post-unlock guard window (round-3 root-cause
            // candidate: the previous focus request's LOSS
            // arriving just after the unlock start). Ignoring
            // it is what keeps the just-restarted playback
            // alive; a genuine new focus loss after the
            // window still pauses normally.
            RadioDiagnostics.record(
                "pause-ignored-guard",
                "requested=$reason guardRemainingMs=${unlockGuardUntilUptimeMs - SystemClock.uptimeMillis()} " +
                    playerStateSummary(),
            )
            return
        }
        fadeJob?.cancel()
        val wasPlaying = (_state.value as? State.Ready)?.playing == true
        if (reason == RadioPauseReason.DUCK) {
            playingWhenFocusLost = wasPlaying && pauseReason != RadioPauseReason.USER
        } else if (reason == RadioPauseReason.NONE) {
            playingWhenFocusLost = false
        }
        val before = pauseReason
        pauseReason = if (reason == RadioPauseReason.USER) {
            // A user pause ends any pending unlock retry and
            // clears the lock flag: it must never be undone
            // automatically.
            autoResumeRetryJob?.cancel()
            autoResumeRetryJob = null
            unlockSettleJob?.cancel()
            unlockSettleJob = null
            clearWasPlayingBeforeLock("user-pause")
            playingWhenFocusLost = false
            RadioPauseReason.USER
        } else {
            RadioMemoryLogic.reasonAfterAutoPause(pauseReason, wasPlaying, reason)
        }
        Log.d(TAG, "pauseWith requested=$reason wasPlaying=$wasPlaying reason $before->$pauseReason")
        RadioDiagnostics.record(
            "pause",
            "requested=$reason wasPlaying=$wasPlaying reason=$before->$pauseReason ${playerStateSummary()}",
        )
        runCatching { player?.pause() }
        memorySaverJob?.cancel()
        updateReady(playing = false)
        saveMemory()
        refreshDiagSnapshot()
    }

    /** User pressed play: clears any user pause and resumes at the saved spot. */
    fun resume() {
        autoResumeRetryJob?.cancel()
        autoResumeRetryJob = null
        pauseReason = RadioPauseReason.NONE
        playingWhenFocusLost = false
        persistUserPaused(false)
        val decision = RadioPlaybackIntent.reduce(
            playbackSnapshot().copy(userWantsPlayback = true),
            RadioPlaybackIntent.Event.USER_PLAY,
        )
        logIntent(decision, "user-play")
        resumePlayback()
    }

    /**
     * Automatic resume (foreground return, window-focus
     * regain, keyguard dismissal, audio-focus gain). Round 3:
     * the unlock resume is keyed off the persisted
     * [wasPlayingBeforeLock] fact, not the pause-reason state
     * machine — two reason-based attempts (0.5.8, #123) left
     * playback silent after unlock with no on-device evidence
     * of where the resume died. While the flag is set, this
     * force-starts playback (re-preparing the player if its
     * state requires it) and clears the flag only once the
     * player is confirmed playing. A user pause is never
     * touched. When the flag is not set, the legacy
     * duck/background reason path still applies (e.g. a
     * transient focus duck while Rift stayed foreground).
     * Every step lands in [RadioDiagnostics].
     */
    private fun autoResume(trigger: String) {
        val locked = isKeyguardLocked()
        val interactive = isScreenInteractive()
        if (trigger == "focus-gain" && !playingWhenFocusLost && !wasPlayingBeforeLock) {
            RadioDiagnostics.record(
                "trigger",
                "trigger=$trigger decision=SKIP_FOCUS_GAIN_NOT_PLAYING_AT_LOSS " +
                    "reason=$pauseReason playingWhenFocusLost=$playingWhenFocusLost " +
                    "keyguard=$locked interactive=$interactive ${playerStateSummary()}",
            )
            refreshDiagSnapshot()
            return
        }
        if (pauseReason == RadioPauseReason.USER) {
            RadioDiagnostics.record(
                "trigger",
                "trigger=$trigger decision=SKIP_USER_PAUSE reason=$pauseReason " +
                    "keyguard=$locked interactive=$interactive ${playerStateSummary()}",
            )
            refreshDiagSnapshot()
            return
        }
        val settleGate = RadioMemoryLogic.forceStartAfterSettle(
            wasPlayingBeforeLock = wasPlayingBeforeLock,
            reason = pauseReason,
            keyguardLocked = locked,
            screenInteractive = interactive,
            alreadyForceStartedThisUnlock = forceStartedThisUnlock || forceStartInFlight,
        )
        val decision = RadioMemoryLogic.unlockDecision(
            wasPlayingBeforeLock, pauseReason, locked, interactive,
        )
        RadioDiagnostics.record(
            "trigger",
            "trigger=$trigger decision=$decision gate=$settleGate reason=$pauseReason " +
                "wasPlayingBeforeLock=$wasPlayingBeforeLock keyguard=$locked " +
                "interactive=$interactive playingWhenFocusLost=$playingWhenFocusLost " +
                "alreadyStarted=$forceStartedThisUnlock inFlight=$forceStartInFlight " +
                "state=${_state.value::class.simpleName} track=${current?.id} ${playerStateSummary()}",
        )
        refreshDiagSnapshot()
        when (decision) {
            RadioMemoryLogic.UnlockDecision.SKIP_USER_PAUSE -> Unit
            RadioMemoryLogic.UnlockDecision.DEFER_KEYGUARD -> {
                RadioDiagnostics.record(
                    "trigger",
                    "trigger=$trigger deferred keyguard=$locked interactive=$interactive " +
                        "— waiting for USER_PRESENT or a settled unlocked resume",
                )
            }
            RadioMemoryLogic.UnlockDecision.FORCE_START -> {
                if (settleGate != RadioMemoryLogic.ForceStartGate.START) {
                    RadioDiagnostics.record(
                        "force-start",
                        "trigger=$trigger skipped gate=$settleGate keyguard=$locked interactive=$interactive",
                    )
                    return
                }
                if (!allowAutomaticStart(trigger)) return
                if (!forceStartPlayback(trigger)) scheduleAutoResumeRetry(trigger)
            }
            RadioMemoryLogic.UnlockDecision.SKIP_NO_FLAG -> {
                // Legacy path: a duck/background pause with no
                // lock flag (transient focus loss while Rift
                // stayed foreground) still auto-resumes.
                val legacy = RadioMemoryLogic.autoResumeDecision(pauseReason, locked, interactive)
                when (legacy) {
                    RadioMemoryLogic.AutoResumeDecision.SKIP -> Unit
                    RadioMemoryLogic.AutoResumeDecision.DEFER_KEYGUARD -> {
                        RadioDiagnostics.record(
                            "legacy-resume",
                            "trigger=$trigger deferred keyguard=$locked interactive=$interactive",
                        )
                    }
                    RadioMemoryLogic.AutoResumeDecision.RESUME -> {
                        if (!allowAutomaticStart(trigger)) return
                        val started = resumePlayback(automatic = true)
                        pauseReason = RadioMemoryLogic.reasonAfterResumeAttempt(pauseReason, started)
                        if (started) playingWhenFocusLost = false
                        RadioDiagnostics.record(
                            "legacy-resume",
                            "trigger=$trigger started=$started reason=$pauseReason ${playerStateSummary()}",
                        )
                        if (started) {
                            autoResumeRetryJob?.cancel()
                            autoResumeRetryJob = null
                        } else {
                            scheduleAutoResumeRetry(trigger)
                        }
                    }
                }
            }
        }
    }

    /**
     * Force-start playback for an unlock trigger. Returns
     * true only when the player is confirmed playing
     * afterwards; every other outcome (focus denied, player
     * missing/errored, async re-prepare in flight) returns
     * false and leaves [wasPlayingBeforeLock] set for the
     * retry. A player whose start() throws or does not
     * actually play is re-prepared from the saved spot —
     * "start() didn't throw" is not treated as playing.
     */
    private fun forceStartPlayback(trigger: String): Boolean {
        val locked = isKeyguardLocked()
        val interactive = isScreenInteractive()
        val gate = RadioMemoryLogic.forceStartAfterSettle(
            wasPlayingBeforeLock = wasPlayingBeforeLock,
            reason = pauseReason,
            keyguardLocked = locked,
            screenInteractive = interactive,
            alreadyForceStartedThisUnlock = forceStartedThisUnlock || forceStartInFlight,
        )
        RadioDiagnostics.record(
            "force-start",
            "trigger=$trigger gate=$gate keyguard=$locked interactive=$interactive " +
                "reason=$pauseReason wasPlayingBeforeLock=$wasPlayingBeforeLock",
        )
        if (gate != RadioMemoryLogic.ForceStartGate.START) return false
        if (!allowAutomaticStart(trigger)) return false
        if (_state.value is State.Off) {
            RadioDiagnostics.record("force-start", "trigger=$trigger outcome=off")
            return false
        }
        forceStartInFlight = true
        try {
            val track = current ?: run {
                RadioDiagnostics.record("force-start", "trigger=$trigger outcome=no-track-cued")
                scope.launch {
                    val context = appContext ?: return@launch
                    val memory = readMemory(context)
                    val choice = RadioMemoryLogic.chooseStartTrack(
                        RadioSourceLogic.pool(sourceCache, allTracks(), myPackCache), downloadedIds,
                        memory.trackId, memory.positionMs, Random.Default,
                    ) ?: return@launch
                    playTrack(choice.track, currentMix(), choice.startAtMs)
                }
                return false
            }
            val before = playerStateSummary()
            val focusGranted = requestFocus()
            RadioDiagnostics.record(
                "force-start",
                "trigger=$trigger focusGranted=$focusGranted keyguard=${isKeyguardLocked()} " +
                    "interactive=${isScreenInteractive()} before=[$before] track=${track.id}",
            )
            if (!focusGranted) return false
            val mp = player
            if (mp == null) {
                RadioDiagnostics.record("force-start", "trigger=$trigger outcome=reprepare-no-player")
                scope.launch { playTrack(track, currentMix(), pendingStartMs) }
                return false
            }
            fadeJob?.cancel()
            val startThrew = runCatching { mp.start() }.isFailure
            val confirmed = !startThrew && runCatching { mp.isPlaying }.getOrDefault(false)
            if (!confirmed) {
                val position = runCatching { mp.currentPosition }.getOrDefault(pendingStartMs)
                RadioDiagnostics.record(
                    "force-start",
                    "trigger=$trigger outcome=reprepare startThrew=$startThrew " +
                        "after=[${playerStateSummary()}] seekMs=$position",
                )
                scope.launch { playTrack(track, currentMix(), position) }
                return false
            }
            startMemorySaver()
            fadeIn()
            updateReady(playing = true)
            pauseReason = RadioPauseReason.NONE
            onPlaybackConfirmed("unlock-$trigger")
            RadioDiagnostics.record(
                "force-start",
                "trigger=$trigger outcome=playing keyguard=${isKeyguardLocked()} " +
                    "interactive=${isScreenInteractive()} after=[${playerStateSummary()}]",
            )
            refreshDiagSnapshot()
            return true
        } finally {
            forceStartInFlight = false
        }
    }

    /**
     * Playback is confirmed running after an unlock
     * force-start (or an async re-prepare that landed):
     * clear the lock flag and arm the stale-event guard
     * window.
     */
    private fun onPlaybackConfirmed(why: String) {
        if (wasPlayingBeforeLock) {
            unlockGuardUntilUptimeMs = SystemClock.uptimeMillis() + RadioMemoryLogic.UNLOCK_GUARD_MS
            RadioDiagnostics.record("guard-armed", "why=$why guardMs=${RadioMemoryLogic.UNLOCK_GUARD_MS}")
            forceStartedThisUnlock = true
        }
        clearWasPlayingBeforeLock(why)
    }

    /**
     * Bounded retry for a deferred/failed unlock resume:
     * re-checks every 350 ms for ~5 s. Stops when playback
     * is confirmed, the flag clears, or the reason stops
     * being auto-resumable. Exhaustion keeps the flag and
     * reason, so the next natural trigger can still resume.
     */
    private fun scheduleAutoResumeRetry(trigger: String) {
        if (autoResumeRetryJob?.isActive == true) return
        if (forceStartedThisUnlock) return
        if (deviceBlocksAutoplay()) {
            RadioDiagnostics.record(
                "retry",
                "trigger=$trigger skipped keyguard=${isKeyguardLocked()} interactive=${isScreenInteractive()}",
            )
            return
        }
        if (!wasPlayingBeforeLock && !RadioMemoryLogic.shouldAutoResume(pauseReason)) return
        autoResumeRetryJob = scope.launch {
            repeat(14) { attempt ->
                delay(350)
                if ((_state.value as? State.Ready)?.playing == true &&
                    runCatching { player?.isPlaying == true }.getOrDefault(false)
                ) {
                    pauseReason = RadioPauseReason.NONE
                    onPlaybackConfirmed("retry-$trigger")
                    RadioDiagnostics.record("retry", "trigger=$trigger attempt=$attempt outcome=already-playing")
                    return@launch
                }
                if (pauseReason == RadioPauseReason.USER) {
                    RadioDiagnostics.record("retry", "trigger=$trigger attempt=$attempt outcome=user-pause-stop")
                    return@launch
                }
                val locked = isKeyguardLocked()
                val interactive = isScreenInteractive()
                val decision = RadioMemoryLogic.unlockDecision(
                    wasPlayingBeforeLock, pauseReason, locked, interactive,
                )
                RadioDiagnostics.record(
                    "retry",
                    "trigger=$trigger attempt=$attempt decision=$decision keyguard=$locked " +
                        "interactive=$interactive ${playerStateSummary()}",
                )
                when (decision) {
                    RadioMemoryLogic.UnlockDecision.FORCE_START ->
                        if (forceStartPlayback("retry-$trigger")) return@launch
                    RadioMemoryLogic.UnlockDecision.SKIP_NO_FLAG -> {
                        if (!RadioMemoryLogic.shouldAutoResume(pauseReason)) return@launch
                        if (!allowAutomaticStart("retry-$trigger")) return@launch
                        val started = resumePlayback(automatic = true)
                        pauseReason = RadioMemoryLogic.reasonAfterResumeAttempt(pauseReason, started)
                        if (started) return@launch
                    }
                    RadioMemoryLogic.UnlockDecision.SKIP_USER_PAUSE -> return@launch
                    RadioMemoryLogic.UnlockDecision.DEFER_KEYGUARD -> Unit
                }
            }
            RadioDiagnostics.record(
                "retry",
                "trigger=$trigger outcome=exhausted wasPlayingBeforeLock=$wasPlayingBeforeLock " +
                    "reason=$pauseReason (kept for next trigger)",
            )
            refreshDiagSnapshot()
        }
    }

    /**
     * Start playback at the saved spot (user Play + legacy
     * duck resume). Returns true only when the player is
     * confirmed playing afterwards; a start() that throws or
     * leaves the player silent re-prepares from the saved
     * spot and returns false so the retry can confirm.
     */
    private fun resumePlayback(automatic: Boolean = false): Boolean {
        if (automatic && !allowAutomaticStart("resume-playback")) return false
        if (_state.value is State.Off) return false
        val track = current ?: run {
            // Nothing cued (e.g. the current track was deleted):
            // start from memory / shuffle pick, never index 0.
            scope.launch {
                val context = appContext ?: return@launch
                val memory = readMemory(context)
                val choice = RadioMemoryLogic.chooseStartTrack(
                    RadioSourceLogic.pool(sourceCache, allTracks(), myPackCache), downloadedIds,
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
            RadioDiagnostics.record("resume", "outcome=focus-denied track=${track.id}")
            return false
        }
        fadeJob?.cancel()
        val mp = player ?: return false
        val startThrew = runCatching { mp.start() }.isFailure
        val confirmed = !startThrew && runCatching { mp.isPlaying }.getOrDefault(false)
        if (!confirmed) {
            Log.w(TAG, "resumePlayback player.start did not play track=${track.id}")
            RadioDiagnostics.record(
                "resume",
                "outcome=reprepare startThrew=$startThrew after=[${playerStateSummary()}] track=${track.id}",
            )
            val position = runCatching { mp.currentPosition }.getOrDefault(pendingStartMs)
            scope.launch { playTrack(track, currentMix(), position) }
            return false
        }
        startMemorySaver()
        fadeIn()
        updateReady(playing = true)
        onPlaybackConfirmed("resume")
        RadioDiagnostics.record("resume", "outcome=playing after=[${playerStateSummary()}]")
        refreshDiagSnapshot()
        return true
    }

    private suspend fun currentMix(): RadioMix {
        val context = appContext ?: return RadioMix.BED
        return mixFlow(context).first()
    }

    private suspend fun playTrack(
        track: RadioTrack,
        mix: RadioMix,
        startAtMs: Int = 0,
        userInitiated: Boolean = false,
    ) {
        prepareAndMaybePlay(track, mix, startAtMs, autoplay = true, userInitiated = userInitiated)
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
    private suspend fun prepareAndMaybePlay(
        track: RadioTrack,
        mix: RadioMix,
        startAtMs: Int,
        autoplay: Boolean,
        userInitiated: Boolean = false,
    ) {
        val context = appContext ?: return
        var startPlayback = autoplay
        if (startPlayback && !userInitiated && deviceBlocksAutoplay()) {
            val playingNow = (_state.value as? State.Ready)?.playing == true
            if (!(playingNow && wasPlayingBeforeLock)) {
                RadioDiagnostics.record(
                    "prepare",
                    "autoplay blocked track=${track.id} keyguard=${isKeyguardLocked()} " +
                        "interactive=${isScreenInteractive()} playingNow=$playingNow " +
                        "wasPlayingBeforeLock=$wasPlayingBeforeLock",
                )
                startPlayback = false
            }
        }
        val location = withContext(Dispatchers.IO) {
            RiftStorage.find(context, RiftStorage.Folder.RADIO, radioLocalName(track, mix))
                ?: RiftStorage.find(context, RiftStorage.Folder.RADIO, radioLocalName(track, RadioMix.BED))
                ?: RiftStorage.find(context, RiftStorage.Folder.RADIO, radioLocalName(track, RadioMix.FULL))
        }
        if (location == null) {
            Log.w(TAG, "Track ${track.id} is not downloaded")
            return
        }
        if (startPlayback && !requestFocus()) return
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
                    val isLast = order.lastOrNull()?.id == track.id
                    when (RadioPanelLogic.completionAction(_repeat.value, isLast)) {
                        RadioPanelLogic.CompletionAction.RESTART_SAME ->
                            playTrack(track, currentMix())
                        RadioPanelLogic.CompletionAction.NEXT -> {
                            val nextTrack = RadioQueue.next(order, track.id)
                            if (nextTrack != null) playTrack(nextTrack, currentMix())
                            else {
                                memorySaverJob?.cancel()
                                updateReady(playing = false)
                                persistMemory(track.id, 0)
                            }
                        }
                        RadioPanelLogic.CompletionAction.STOP -> {
                            memorySaverJob?.cancel()
                            updateReady(playing = false)
                            persistMemory(track.id, 0)
                        }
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
                    prepareAndMaybePlay(nextTrack, mix, startAtMs = 0, autoplay = startPlayback, userInitiated = userInitiated)
                } else {
                    prepareAndMaybePlay(track, mix, startAtMs = 0, autoplay = startPlayback, userInitiated = userInitiated)
                }
                return
            }
            if (seekMs > 0) mp.seekTo(seekMs)
            attachLoFi(mp, loFiFlow(context).first())
            if (startPlayback) mp.start()
        } catch (e: Exception) {
            Log.w(TAG, "Could not play ${track.id}: ${e.message}")
            releaseLoFi()
            runCatching { mp.release() }
            return
        }
        player = mp
        current = track
        pendingStartMs = seekMs
        if (startPlayback) {
            pauseReason = RadioPauseReason.NONE
            _state.value = State.Ready(current = track, playing = true, downloadedIds = downloadedIds)
            startMemorySaver()
            // Round 3: an async (re-)prepare that actually
            // started playback is a confirmed start — clear
            // the lock flag and arm the guard, same as the
            // synchronous force-start path.
            if (runCatching { mp.isPlaying }.getOrDefault(false)) {
                onPlaybackConfirmed("prepare-${track.id}")
            }
            RadioDiagnostics.record(
                "prepare",
                "track=${track.id} seekMs=$seekMs ${playerStateSummary()}",
            )
            refreshDiagSnapshot()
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

    /**
     * The one audio-focus request, built once and reused.
     * Round-3 root-cause candidate: requestFocus() used to
     * build a brand-new [AudioFocusRequest] on every call and
     * overwrite [focusRequest] without abandoning the old
     * one. Android delivers AUDIOFOCUS_LOSS to the previous
     * request's listener when a new request takes focus, so
     * an unlock resume could start the player and then be
     * paused milliseconds later by its own predecessor's
     * LOSS — with reason NONE, so nothing ever resumed it
     * again, and no GAIN followed (focus was held via the
     * new request). Reusing one request makes re-requests
     * idempotent: already holding focus returns GRANTED
     * with no LOSS to anyone.
     */
    private fun focusRequestOnce(): AudioFocusRequest {
        focusRequest?.let { return it }
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setOnAudioFocusChangeListener { change ->
                RadioDiagnostics.record("focus-change", "change=$change ${playerStateSummary()}")
                when (change) {
                    // Transient loss ducks (auto-resumes on regain
                    // only if playback was active at the loss);
                    // CAN_DUCK keeps playing and still records
                    // that fact for the matching GAIN. Permanent
                    // loss pauses with no auto-resume. pauseWith
                    // never overwrites a user pause.
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                        val loss = RadioPlaybackIntent.reduce(
                            playbackSnapshot(),
                            RadioPlaybackIntent.Event.FOCUS_LOSS_TRANSIENT,
                        )
                        logIntent(loss, "focus-loss-transient")
                        playingWhenFocusLost = loss.snapshot.playingWhenFocusLost
                        if (loss.command == RadioPlaybackIntent.Command.PAUSE) {
                            pauseWith(RadioPauseReason.DUCK)
                        }
                    }
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                        val playing = (_state.value as? State.Ready)?.playing == true
                        playingWhenFocusLost = playing && pauseReason != RadioPauseReason.USER
                        RadioDiagnostics.record(
                            "focus-change",
                            "can-duck playing=$playing playingWhenFocusLost=$playingWhenFocusLost " +
                                "reason=$pauseReason",
                        )
                    }
                    AudioManager.AUDIOFOCUS_LOSS -> pauseWith(RadioPauseReason.NONE)
                    AudioManager.AUDIOFOCUS_GAIN -> {
                        val gain = RadioPlaybackIntent.reduce(
                            playbackSnapshot(),
                            RadioPlaybackIntent.Event.FOCUS_GAIN,
                        )
                        logIntent(gain, "focus-gain")
                        if (gain.command == RadioPlaybackIntent.Command.START) {
                            autoResume("focus-gain")
                        } else if (!wasPlayingBeforeLock) {
                            playingWhenFocusLost = false
                        }
                    }
                }
            }
            .build()
        focusRequest = request
        return request
    }

    private fun requestFocus(): Boolean {
        val context = appContext ?: return false
        val audioManager = context.getSystemService(AudioManager::class.java) ?: return false
        val result = audioManager.requestAudioFocus(focusRequestOnce())
        // DELAYED is not a grant: the caller treats it as a
        // failed attempt and the retry loop re-asks; a later
        // GAIN callback also re-enters autoResume.
        Log.d(TAG, "requestFocus result=$result")
        RadioDiagnostics.record("focus-request", "result=$result")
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
        val tracks = downloadedPool()
        if (tracks.isEmpty()) return
        val context = appContext ?: return
        val shuffle = shuffleFlow(context).first()
        order = RadioQueue.order(tracks, shuffle, Random.Default, avoidFirstId, tierOf = ::effectiveTier)
        // Persist the new order (with the current track/position)
        // so a restart restores this queue, not a reshuffle.
        val position = runCatching { player?.currentPosition ?: pendingStartMs }.getOrDefault(pendingStartMs)
        persistMemoryNow(current?.id, position)
    }
}
