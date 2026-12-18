package com.overclocked.launcher.data

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.util.Log
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import com.overclocked.launcher.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Pure decisions for the Blade toast sound — no Android, so the
 * defaults, the volume mapping, and the once-per-toast guard are
 * unit-testable (ToastSoundTest).
 */
object ToastSoundLogic {

    /** Chris's call (Dec 15): the shink is on out of the box. */
    const val DEFAULT_ENABLED = true

    /** Soft by default; the sample itself peaks at -6 dBFS. */
    const val DEFAULT_VOLUME = 0.7f

    /** Playback gain for one toast: silent when off, else the slider. */
    fun effectiveVolume(enabled: Boolean, volume01: Float): Float {
        if (!enabled) return 0f
        val safe = if (volume01.isNaN()) DEFAULT_VOLUME else volume01
        return safe.coerceIn(0f, 1f)
    }

    /**
     * One shink per toast event. The in-app and overlay hosts hand
     * the same event between compositions when Rift backgrounds
     * mid-toast; the id guard keeps that handoff from replaying
     * the sound.
     */
    fun shouldPlay(lastPlayedEventId: Long, eventId: Long): Boolean =
        eventId > 0L && eventId != lastPlayedEventId
}

/**
 * The Blade toast's soft sword "shink" (Chris, Dec 15): one
 * SoundPool sample (res/raw/blade_shink.ogg — Freesound
 * "METLFric_Synthetic Blade Swipe" by harrisonlace, CC0, trimmed
 * and peak-normalized to -6 dBFS) played as the blade shard pops
 * in. Settings live in the Downloads DataStore alongside Radio's:
 * a toggle (default on) and a volume slider (default 70%) under
 * Settings → Overlays & panels → Sounds, with a Preview row.
 *
 * Deliberately simple playback (Chris's call to revisit): no
 * audio-focus request and no ducking — the shink is ~1 s that
 * plays at the user's volume alongside Rift Radio or game audio.
 * Whether a toast should duck the Radio is still Chris's open
 * question.
 *
 * 0.5.8 diagnostics-led fix (Dec 16 silent-shink diagnosis;
 * Chris's Gears test cleared the volume-stream and Radio-duck
 * suspects — silent at max volume with Radio off — so the play
 * path itself is instrumented): the pool now uses USAGE_GAME
 * (STREAM_MUSIC, the stream Radio already proves audible on the
 * Odin), load-complete and every play() return are logged and
 * surfaced in [diagnostics], a failed sample load retries once,
 * and a MediaPlayer fallback covers a pool that still cannot
 * play. Nothing here is "fixed" until Chris hears the Preview
 * and an in-game milestone shink on his Odin.
 */
object ToastSound {

    private val ENABLED_KEY = booleanPreferencesKey("toast_sound_enabled")
    private val VOLUME_KEY = floatPreferencesKey("toast_sound_volume")

    fun enabledFlow(context: Context): Flow<Boolean> =
        context.downloadsDataStore.data.map { it[ENABLED_KEY] ?: ToastSoundLogic.DEFAULT_ENABLED }

    fun volumeFlow(context: Context): Flow<Float> =
        context.downloadsDataStore.data.map {
            ToastSoundLogic.effectiveVolume(true, it[VOLUME_KEY] ?: ToastSoundLogic.DEFAULT_VOLUME)
        }

    suspend fun setEnabled(context: Context, on: Boolean) {
        context.downloadsDataStore.edit { it[ENABLED_KEY] = on }
    }

    suspend fun setVolume(context: Context, volume01: Float) {
        context.downloadsDataStore.edit {
            it[VOLUME_KEY] = ToastSoundLogic.effectiveVolume(true, volume01)
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    @Volatile private var initialized = false
    @Volatile private var cachedEnabled = ToastSoundLogic.DEFAULT_ENABLED
    @Volatile private var cachedVolume = ToastSoundLogic.DEFAULT_VOLUME
    @Volatile private var sampleLoaded = false
    @Volatile private var loadFailed = false
    @Volatile private var loadRetried = false
    @Volatile private var pendingPlayAtMs = 0L

    private var pool: SoundPool? = null
    private var sampleId = 0
    private var lastStreamId = 0
    private var lastPlayedEventId = 0L
    private var fallbackPlayer: MediaPlayer? = null
    private var appContextRef: Context? = null

    private val _diagnostics = MutableStateFlow("toast sound: not initialized yet")
    /**
     * One-line readout for Settings → Sounds (Radio diagnostics
     * precedent): sample load state, last play() result, and the
     * music-stream volume at play time — so a silent shink names
     * its cause on screen instead of being guessed at.
     */
    val diagnostics: StateFlow<String> = _diagnostics.asStateFlow()

    private fun setDiagnostics(line: String) {
        _diagnostics.value = line
        Log.i("RiftToastSound", line)
    }

    private fun musicStreamVolume(): String {
        val am = appContextRef?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return "stream volume unknown"
        return runCatching {
            "music stream ${am.getStreamVolume(AudioManager.STREAM_MUSIC)}/${am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)}"
        }.getOrDefault("stream volume unknown")
    }

    /**
     * Builds the pool and starts mirroring the prefs into the
     * cached fields. Safe to call repeatedly; the first call wins.
     * Until the first DataStore read lands, the defaults apply —
     * which is the shipped behavior anyway (on, 70%).
     */
    @Synchronized
    fun init(context: Context) {
        if (initialized) return
        initialized = true
        val appContext = context.applicationContext
        appContextRef = appContext
        val soundPool = SoundPool.Builder()
            .setMaxStreams(1)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    // USAGE_GAME lands on STREAM_MUSIC — the
                    // stream the volume rocker controls and Radio
                    // already proves audible. The old
                    // USAGE_ASSISTANCE_SONIFICATION mapped to
                    // STREAM_SYSTEM, which the Toast slider
                    // cannot lift (Dec 16 diagnosis).
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()
        soundPool.setOnLoadCompleteListener { poolRef, loadedSampleId, status ->
            sampleLoaded = status == 0
            loadFailed = status != 0
            setDiagnostics(
                "sample load status=$status sampleId=$loadedSampleId loaded=$sampleLoaded · ${musicStreamVolume()}"
            )
            if (loadFailed && !loadRetried) {
                // Guaranteed-load retry: one re-load before the
                // MediaPlayer fallback becomes the play path.
                loadRetried = true
                sampleId = poolRef.load(appContext, R.raw.blade_shink, 1)
                setDiagnostics("sample load failed (status=$status) — retrying load, new sampleId=$sampleId")
            }
            if (sampleLoaded && pendingPlayAtMs > 0L) {
                val fresh = System.currentTimeMillis() - pendingPlayAtMs < PENDING_WINDOW_MS
                pendingPlayAtMs = 0L
                if (fresh) playNow()
            }
        }
        sampleId = soundPool.load(appContext, R.raw.blade_shink, 1)
        pool = soundPool
        setDiagnostics("pool built (USAGE_GAME), sampleId=$sampleId load started · ${musicStreamVolume()}")
        scope.launch { enabledFlow(appContext).collect { cachedEnabled = it } }
        scope.launch { volumeFlow(appContext).collect { cachedVolume = it } }
    }

    /** BladeToast calls this as the shard pops in (seed-in start). */
    fun playForToast(context: Context, eventId: Long) {
        init(context)
        if (!ToastSoundLogic.shouldPlay(lastPlayedEventId, eventId)) return
        lastPlayedEventId = eventId
        playNow()
    }

    /** Settings Preview row: hear the shink at the slider volume. */
    fun preview(context: Context) {
        init(context)
        playNow()
    }

    private fun playNow() {
        val volume = ToastSoundLogic.effectiveVolume(cachedEnabled, cachedVolume)
        if (volume <= 0f) {
            setDiagnostics("play skipped: effective volume 0 (enabled=$cachedEnabled slider=$cachedVolume)")
            return
        }
        val soundPool = pool ?: run {
            setDiagnostics("play skipped: pool not built")
            return
        }
        if (!sampleLoaded) {
            if (loadFailed && loadRetried) {
                // The pool could not load the sample even after
                // the retry: the fallback player is the path.
                playFallback(volume)
                return
            }
            // Cold start raced the sample load: remember one play
            // and fire it the moment the sample lands (if fresh).
            pendingPlayAtMs = System.currentTimeMillis()
            setDiagnostics("play parked: sample not loaded yet (loadFailed=$loadFailed)")
            return
        }
        // Restart semantics: a new toast cuts the old shink off
        // instead of layering two swipes.
        if (lastStreamId != 0) soundPool.stop(lastStreamId)
        lastStreamId = soundPool.play(sampleId, volume, volume, 1, 0, 1f)
        setDiagnostics(
            "shink play() stream=$lastStreamId volume=$volume sampleId=$sampleId · ${musicStreamVolume()}" +
                if (lastStreamId == 0) " · play() returned 0 — trying fallback" else ""
        )
        if (lastStreamId == 0) playFallback(volume)
    }

    /**
     * MediaPlayer fallback (0.5.8): same raw sample, same
     * USAGE_GAME routing, used only when the SoundPool path
     * reports failure (load failed after retry, or play()
     * returned 0). Restart semantics match the pool's.
     */
    private fun playFallback(volume: Float) {
        val ctx = appContextRef ?: return
        runCatching {
            fallbackPlayer?.let { runCatching { it.stop() }; it.release() }
            // Built by hand (not MediaPlayer.create) so the
            // USAGE_GAME attributes land before prepare().
            val player = MediaPlayer()
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            ctx.resources.openRawResourceFd(R.raw.blade_shink)?.use { afd ->
                player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            } ?: run {
                player.release()
                setDiagnostics("fallback: raw resource fd unavailable")
                return
            }
            player.setVolume(volume, volume)
            player.setOnCompletionListener { it.release(); if (fallbackPlayer === it) fallbackPlayer = null }
            player.prepare()
            fallbackPlayer = player
            player.start()
            setDiagnostics("fallback shink playing via MediaPlayer volume=$volume · ${musicStreamVolume()}")
        }.onFailure { setDiagnostics("fallback failed: ${it.message}") }
    }

    private const val PENDING_WINDOW_MS = 2_000L
}
