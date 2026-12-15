package com.overclocked.launcher.data

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.util.Log
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import java.security.MessageDigest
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
    RadioMix.BED -> track.bed.file.removeSuffix(".ogg") + "-bed.ogg"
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
    private val MANIFEST_CACHE_KEY = stringPreferencesKey("radio_manifest_cache")

    const val DEFAULT_VOLUME = 0.35f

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
    private var wasPlayingBeforeBackground = false
    private var focusRequest: AudioFocusRequest? = null
    private var downloadJob: Job? = null
    private var fadeJob: Job? = null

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

    suspend fun setEnabled(context: Context, on: Boolean) {
        context.downloadsDataStore.edit { it[ENABLED_KEY] = on }
        if (on) enable() else disable()
    }

    suspend fun setMix(context: Context, mix: RadioMix) {
        context.downloadsDataStore.edit { it[MIX_KEY] = mix.name }
        // Swap the playing track to the other mix at the same spot.
        val track = current ?: return
        val ready = _state.value as? State.Ready ?: return
        if (ready.playing) {
            val position = runCatching { player?.currentPosition ?: 0 }.getOrDefault(0)
            playTrack(track, mix, position)
        }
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
            if (enabledFlow(context).first()) enable()
        }
    }

    /** Rift went to background (game launched): fade out, remember to resume. */
    fun onRiftBackgrounded() {
        val ready = _state.value as? State.Ready ?: return
        if (!ready.playing) return
        wasPlayingBeforeBackground = true
        fadeOutAndPause()
    }

    /** Rift is foreground again: resume if the radio was playing when we left. */
    fun onRiftForegrounded() {
        if (!wasPlayingBeforeBackground) return
        wasPlayingBeforeBackground = false
        val ready = _state.value as? State.Ready ?: return
        if (ready.current != null) resume()
    }

    fun openSheet() { _sheetOpen.value = true }
    fun closeSheet() { _sheetOpen.value = false }

    /** The station's tracks in manifest order (empty until the manifest is known). */
    fun manifestTracks(): List<RadioTrack> = manifest?.tracks ?: emptyList()

    // ---- Enable / disable ----

    private fun enable() {
        if (downloadJob?.isActive == true) return
        val ready = _state.value as? State.Ready
        if (ready != null && ready.playing) return
        val tracks = manifest?.tracks
        if (tracks == null || downloadedIds.size < tracks.size) {
            // First enable (or a partial pack): download what's
            // missing; completion starts playback.
            startDownload()
        } else {
            becomeReady(autoplay = true)
        }
    }

    private fun disable() {
        downloadJob?.cancel()
        downloadJob = null
        stopPlayer()
        abandonFocus()
        wasPlayingBeforeBackground = false
        _state.value = State.Off
    }

    private fun becomeReady(autoplay: Boolean) {
        scope.launch {
            rebuildOrder(avoidFirstId = null)
            val first = order.firstOrNull { it.id in downloadedIds } ?: order.firstOrNull()
            _state.value = State.Ready(current = first, playing = false, downloadedIds = downloadedIds)
            if (autoplay && first != null) playTrack(first, currentMix())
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
            }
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
            if (!enabledFlow(context).first()) {
                context.downloadsDataStore.edit { it[ENABLED_KEY] = true }
                rebuildOrder(avoidFirstId = null)
            }
            playTrack(track, currentMix())
        }
    }

    fun pause() {
        fadeJob?.cancel()
        runCatching { player?.pause() }
        updateReady(playing = false)
    }

    fun resume() {
        val track = current ?: run {
            val first = order.firstOrNull { it.id in downloadedIds } ?: return
            scope.launch { playTrack(first, currentMix()) }
            return
        }
        if (player == null) {
            scope.launch { playTrack(track, currentMix()) }
            return
        }
        if (!requestFocus()) return
        runCatching { player?.start() }
        fadeIn()
        updateReady(playing = true)
    }

    private suspend fun currentMix(): RadioMix {
        val context = appContext ?: return RadioMix.BED
        return mixFlow(context).first()
    }

    private suspend fun playTrack(track: RadioTrack, mix: RadioMix, startAtMs: Int = 0) {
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
        if (!requestFocus()) return
        stopPlayer()
        val volume = volumeFlow(context).first()
        val mp = MediaPlayer()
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
                }
            }
            mp.setOnErrorListener { _, _, _ ->
                Log.w(TAG, "Playback error on ${track.id}")
                scope.launch {
                    val nextTrack = RadioQueue.next(order, track.id)
                    if (nextTrack != null && nextTrack.id != track.id) playTrack(nextTrack, currentMix())
                    else updateReady(playing = false)
                }
                true
            }
            mp.prepare()
            if (startAtMs > 0) mp.seekTo(startAtMs)
            mp.start()
        } catch (e: Exception) {
            Log.w(TAG, "Could not play ${track.id}: ${e.message}")
            runCatching { mp.release() }
            return
        }
        player = mp
        current = track
        _state.value = State.Ready(current = track, playing = true, downloadedIds = downloadedIds)
    }

    private fun stopPlayer() {
        fadeJob?.cancel()
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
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
            updateReady(playing = false)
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
                    AudioManager.AUDIOFOCUS_LOSS,
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                        val ready = _state.value as? State.Ready
                        if (ready?.playing == true) {
                            wasPlayingBeforeBackground = change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                            pause()
                        }
                    }
                    AudioManager.AUDIOFOCUS_GAIN -> {
                        if (wasPlayingBeforeBackground) {
                            wasPlayingBeforeBackground = false
                            resume()
                        }
                    }
                }
            }
            .build()
        focusRequest = request
        return audioManager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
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
    }
}
