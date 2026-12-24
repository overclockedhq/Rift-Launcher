package com.overclocked.launcher.data

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.media.ToneGenerator
import android.util.Log

/**
 * Navigation sounds for focus move, select, and launch. Toast sound
 * stays on its own setting and is never played from here.
 *
 * Default pack is Off, which keeps today's silent navigation.
 */
object UiSounds {
    private const val TAG = "UiSounds"
    private var pool: SoundPool? = null
    private var focusId = 0
    private var selectId = 0
    private var launchId = 0
    private var builtIn: BuiltInSoundPack = BuiltInSoundPack.OFF
    private var followTheme = false
    private var lastFocusAt = 0L

    fun reload(context: Context, state: RiftCustomizationState = RiftCustomizationStore.current()) {
        release()
        followTheme = state.soundPackId == RiftCustomizationStore.FOLLOW_THEME_SOUND
        val packId = if (followTheme) {
            BuiltInSoundPack.fromTheme(RiftThemeStore.active.value.slots.sound).id
        } else state.soundPackId
        val built = BuiltInSoundPack.fromId(packId)
        if (built != null) {
            builtIn = built
            return
        }
        builtIn = BuiltInSoundPack.OFF
        val focus = RiftCustomizationStore.soundFile(context, packId, "focus")
        val select = RiftCustomizationStore.soundFile(context, packId, "select")
        val launch = RiftCustomizationStore.soundFile(context, packId, "launch")
        if (focus == null && select == null && launch == null) return
        val created = SoundPool.Builder()
            .setMaxStreams(3)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()
        pool = created
        focusId = focus?.let { created.load(it.absolutePath, 1) } ?: 0
        selectId = select?.let { created.load(it.absolutePath, 1) } ?: 0
        launchId = launch?.let { created.load(it.absolutePath, 1) } ?: 0
    }

    fun playFocus() {
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastFocusAt < 40L) return
        lastFocusAt = now
        play(focusId, BuiltInSoundPack.roleTone(activeBuiltIn(), "focus"))
    }

    fun playSelect() = play(selectId, BuiltInSoundPack.roleTone(activeBuiltIn(), "select"))

    fun playLaunch() = play(launchId, BuiltInSoundPack.roleTone(activeBuiltIn(), "launch"))

    private fun activeBuiltIn(): BuiltInSoundPack {
        if (followTheme) return BuiltInSoundPack.fromTheme(RiftThemeStore.active.value.slots.sound)
        return builtIn
    }

    private fun play(sampleId: Int, tone: Int?) {
        if (sampleId != 0) {
            pool?.play(sampleId, 0.7f, 0.7f, 1, 0, 1f)
            return
        }
        if (tone == null) return
        runCatching {
            val gen = ToneGenerator(AudioManager.STREAM_MUSIC, 55)
            gen.startTone(tone, 70)
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ gen.release() }, 120)
        }.onFailure { Log.w(TAG, "tone failed", it) }
    }

    private fun release() {
        pool?.release()
        pool = null
        focusId = 0
        selectId = 0
        launchId = 0
    }
}

private fun BuiltInSoundPack.Companion.roleTone(pack: BuiltInSoundPack, role: String): Int? {
    if (pack == BuiltInSoundPack.OFF) return null
    val base = when (pack) {
        BuiltInSoundPack.OFF -> return null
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
