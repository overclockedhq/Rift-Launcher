package com.overclocked.launcher.data

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.media.ToneGenerator
import android.util.Log
import com.overclocked.launcher.R

/**
 * Navigation sounds for focus move, menu move, select, and launch.
 * Toast sound stays on its own setting and is never played from here.
 *
 * Default pack is Rift: analog stick and D-pad play the bundled move
 * sound, RB and LB play the bundled menu move sound. Off keeps silent
 * navigation. Imported packs still override the built-in files.
 */
object UiSounds {
    private const val TAG = "UiSounds"
    private var pool: SoundPool? = null
    private var focusId = 0
    private var menuId = 0
    private var selectId = 0
    private var launchId = 0
    private var builtIn: BuiltInSoundPack = BuiltInSoundPack.RIFT
    private var followTheme = false
    private var lastFocusAt = 0L
    private var lastMenuAt = 0L
    private var appContext: Context? = null
    private var focusPlayer: MediaPlayer? = null
    private var menuPlayer: MediaPlayer? = null
    private var usingBundled = false

    fun reload(context: Context, state: RiftCustomizationState = RiftCustomizationStore.current()) {
        val app = context.applicationContext
        appContext = app
        SoundVolumes.startWatching(app)
        release()
        followTheme = state.soundPackId == RiftCustomizationStore.FOLLOW_THEME_SOUND
        val packId = if (followTheme) {
            BuiltInSoundPack.fromTheme(RiftThemeStore.active.value.slots.sound).id
        } else state.soundPackId
        val built = BuiltInSoundPack.fromId(packId)
        if (built != null) {
            builtIn = built
            if (built == BuiltInSoundPack.RIFT) loadBundled(app)
            return
        }
        builtIn = BuiltInSoundPack.OFF
        val focus = RiftCustomizationStore.soundFile(context, packId, "focus")
        val menu = RiftCustomizationStore.soundFile(context, packId, "menu") ?: focus
        val select = RiftCustomizationStore.soundFile(context, packId, "select")
        val launch = RiftCustomizationStore.soundFile(context, packId, "launch")
        if (focus == null && menu == null && select == null && launch == null) return
        val created = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()
        pool = created
        focusId = focus?.let { created.load(it.absolutePath, 1) } ?: 0
        menuId = menu?.let { created.load(it.absolutePath, 1) } ?: 0
        selectId = select?.let { created.load(it.absolutePath, 1) } ?: 0
        launchId = launch?.let { created.load(it.absolutePath, 1) } ?: 0
    }

    fun playFocus() {
        ensureBundled()
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastFocusAt < 40L) return
        lastFocusAt = now
        play(
            sampleId = focusId,
            bundled = focusPlayer,
            volume = SoundVolumes.focusMove,
            tone = BuiltInSoundPack.roleTone(activeBuiltIn(), "focus"),
        )
    }

    fun playMenuMove() {
        ensureBundled()
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastMenuAt < 40L) return
        lastMenuAt = now
        play(
            sampleId = menuId,
            bundled = menuPlayer,
            volume = SoundVolumes.menuMove,
            tone = BuiltInSoundPack.roleTone(activeBuiltIn(), "menu"),
        )
    }

    fun playSelect() = play(
        sampleId = selectId,
        bundled = null,
        volume = 0.7f,
        tone = BuiltInSoundPack.roleTone(activeBuiltIn(), "select"),
    )

    fun playLaunch() = play(
        sampleId = launchId,
        bundled = null,
        volume = 0.7f,
        tone = BuiltInSoundPack.roleTone(activeBuiltIn(), "launch"),
    )

    private fun activeBuiltIn(): BuiltInSoundPack {
        if (followTheme) return BuiltInSoundPack.fromTheme(RiftThemeStore.active.value.slots.sound)
        return builtIn
    }

    private fun play(sampleId: Int, bundled: MediaPlayer?, volume: Float, tone: Int?) {
        if (volume <= 0f) return
        if (usingBundled && bundled != null) {
            playBundled(bundled, volume)
            return
        }
        if (sampleId != 0) {
            pool?.play(sampleId, volume, volume, 1, 0, 1f)
            return
        }
        if (tone == null) return
        runCatching {
            val gen = ToneGenerator(AudioManager.STREAM_MUSIC, (volume * 100f).toInt().coerceIn(1, 100))
            gen.startTone(tone, 70)
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ gen.release() }, 120)
        }.onFailure { Log.w(TAG, "tone failed", it) }
    }

    private fun playBundled(player: MediaPlayer, volume: Float) {
        runCatching {
            player.setVolume(volume, volume)
            if (player.isPlaying) {
                player.pause()
            }
            player.seekTo(0)
            player.start()
        }.onFailure { Log.w(TAG, "bundled ui sound failed", it) }
    }

    private fun ensureBundled() {
        if (builtIn != BuiltInSoundPack.RIFT || followTheme) return
        if (usingBundled && focusPlayer != null && menuPlayer != null) return
        val ctx = appContext ?: return
        loadBundled(ctx)
    }

    private fun loadBundled(context: Context) {
        usingBundled = true
        focusPlayer = openRaw(context, R.raw.rift_move_sound)
        menuPlayer = openRaw(context, R.raw.rift_menu_move)
    }

    private fun openRaw(context: Context, resId: Int): MediaPlayer? = runCatching {
        val media = MediaPlayer()
        media.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        val opened = context.resources.openRawResourceFd(resId)?.use { afd ->
            media.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            true
        } ?: false
        if (!opened) {
            media.release()
            return@runCatching MediaPlayer.create(context, resId)
        }
        media.prepare()
        media
    }.onFailure { Log.w(TAG, "raw ui sound load failed", it) }.getOrNull()

    private fun release() {
        pool?.release()
        pool = null
        focusId = 0
        menuId = 0
        selectId = 0
        launchId = 0
        usingBundled = false
        focusPlayer?.let { runCatching { it.release() } }
        menuPlayer?.let { runCatching { it.release() } }
        focusPlayer = null
        menuPlayer = null
    }
}

private fun BuiltInSoundPack.Companion.roleTone(pack: BuiltInSoundPack, role: String): Int? {
    if (pack == BuiltInSoundPack.OFF || pack == BuiltInSoundPack.RIFT) return null
    val base = when (pack) {
        BuiltInSoundPack.OFF, BuiltInSoundPack.RIFT -> return null
        BuiltInSoundPack.GLASS_TAP -> ToneGenerator.TONE_PROP_BEEP
        BuiltInSoundPack.CYBER_TICK -> ToneGenerator.TONE_CDMA_PIP
        BuiltInSoundPack.CHIPTUNE -> ToneGenerator.TONE_DTMF_1
        BuiltInSoundPack.GLOSS_CHIME -> ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD
        BuiltInSoundPack.DETENT -> ToneGenerator.TONE_PROP_ACK
        BuiltInSoundPack.PAPER_SNAP -> ToneGenerator.TONE_PROP_NACK
    }
    return when (role) {
        "launch" -> base
        "select" -> base
        else -> base
    }
}
