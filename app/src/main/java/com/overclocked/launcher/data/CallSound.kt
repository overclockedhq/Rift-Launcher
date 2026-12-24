package com.overclocked.launcher.data

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.util.Log
import com.overclocked.launcher.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.Locale

/**
 * Incoming Discord call sound. A user-imported file loops while a
 * call is ringing in. With no imported file, the bundled Rift Discord
 * call sound plays. The pulse lasts about 3.3 seconds, then the file
 * pauses, then looping restarts it like an old ringtone.
 */
object CallSound {
    private const val TAG = "CallSound"
    private const val DIR = "call-sounds"
    private const val PREVIEW_MS = 6_000L

    private val main = Handler(Looper.getMainLooper())
    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()

    @Volatile private var appContext: Context? = null
    private var player: MediaPlayer? = null
    private var previewStop: Runnable? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        SoundVolumes.startWatching(context)
    }

    fun importedFile(context: Context): File? {
        val dir = File(context.filesDir, DIR)
        if (!dir.isDirectory) return null
        return dir.listFiles()
            ?.firstOrNull { it.isFile && it.extension.lowercase(Locale.US) in RiftCustomizationStore.soundExtensions }
    }

    fun startIncoming(context: Context? = appContext) {
        val ctx = context?.applicationContext ?: appContext ?: return
        appContext = ctx
        SoundVolumes.startWatching(ctx)
        main.post { startLocked(ctx) }
    }

    fun preview(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        SoundVolumes.startWatching(ctx)
        main.post {
            startLocked(ctx)
            previewStop?.let { main.removeCallbacks(it) }
            val stop = Runnable { stopLocked() }
            previewStop = stop
            main.postDelayed(stop, PREVIEW_MS)
        }
    }

    fun stop() {
        main.post { stopLocked() }
    }

    fun applyVolume() {
        main.post {
            val volume = SoundVolumes.call
            player?.let { media ->
                runCatching { media.setVolume(volume, volume) }
            }
        }
    }

    suspend fun importIncoming(context: Context, uri: Uri): Boolean {
        val rawName = displayName(context, uri) ?: "call.ogg"
        val ext = rawName.substringAfterLast('.', "ogg").lowercase(Locale.US)
        if (ext !in RiftCustomizationStore.soundExtensions) return false
        val dir = File(context.filesDir, DIR).apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val dest = File(dir, "incoming.$ext")
        val copied = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { input.copyTo(it) }
            } != null && dest.isFile && dest.length() > 0L
        }.getOrDefault(false)
        if (!copied) {
            dest.delete()
            return false
        }
        _revision.value = _revision.value + 1
        return true
    }

    fun clearImported(context: Context) {
        File(context.filesDir, DIR).listFiles()?.forEach { it.delete() }
        _revision.value = _revision.value + 1
    }

    private fun startLocked(context: Context) {
        stopLocked()
        val file = importedFile(context)
        if (file != null && startFile(file.absolutePath)) return
        startBundled(context)
    }

    private fun startFile(path: String): Boolean = runCatching {
        val media = newPlayer()
        media.setDataSource(path)
        media.isLooping = true
        media.setOnErrorListener { _, _, _ ->
            stopLocked()
            appContext?.let { startBundled(it) }
            true
        }
        media.prepare()
        val volume = SoundVolumes.call
        media.setVolume(volume, volume)
        media.start()
        player = media
        true
    }.onFailure { Log.w(TAG, "custom call sound failed", it) }.getOrDefault(false)

    private fun startBundled(context: Context) {
        runCatching {
            val media = newPlayer()
            val opened = context.resources.openRawResourceFd(R.raw.rift_discord_call)?.use { afd ->
                media.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                true
            } ?: false
            if (!opened) {
                media.release()
                Log.w(TAG, "bundled call sound fd unavailable")
                return
            }
            media.isLooping = true
            media.setOnErrorListener { _, _, _ ->
                stopLocked()
                true
            }
            media.prepare()
            val volume = SoundVolumes.call
            media.setVolume(volume, volume)
            media.start()
            player = media
        }.onFailure { Log.w(TAG, "bundled call sound failed", it) }
    }

    private fun newPlayer(): MediaPlayer {
        val media = MediaPlayer()
        media.setAudioAttributes(
            AudioAttributes.Builder()
                // USAGE_MEDIA lands on STREAM_MUSIC, the stream the
                // volume rocker controls and Radio already proves
                // audible on the Odin.
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
        )
        return media
    }

    private fun stopLocked() {
        previewStop?.let { main.removeCallbacks(it) }
        previewStop = null
        player?.let { media ->
            runCatching { if (media.isPlaying) media.stop() }
            runCatching { media.release() }
        }
        player = null
    }

    private fun displayName(context: Context, uri: Uri): String? {
        val cursor = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        cursor?.use {
            if (it.moveToFirst()) return it.getString(0)
        }
        return uri.lastPathSegment
    }
}
