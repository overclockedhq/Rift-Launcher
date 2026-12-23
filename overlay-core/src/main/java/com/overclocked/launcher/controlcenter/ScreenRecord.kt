package com.overclocked.launcher.controlcenter

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.Log
import android.view.WindowManager
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * v0.4.0 (31): the Screen record quick tile.
 *
 * AYN's Odin 3 uses Android's stock SystemUI screen recorder, which only
 * starts from its own quick settings tile (its dialog is not exported to
 * other apps), so Rift records itself through MediaProjection. Android still
 * shows its one-time consent popup on every start; recording begins as soon
 * as it is accepted. Video only (no audio), saved to Movies/Rift.
 */
class ScreenRecordActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val mpm = getSystemService(MediaProjectionManager::class.java)
        runCatching { startActivityForResult(mpm.createScreenCaptureIntent(), REQ) }
            .onFailure { finish() }
    }

    @Deprecated("Activity result for the MediaProjection consent")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ && resultCode == RESULT_OK && data != null) {
            val i = Intent(this, ScreenRecordService::class.java)
                .putExtra(ScreenRecordService.EXTRA_CODE, resultCode)
                .putExtra(ScreenRecordService.EXTRA_DATA, data)
            runCatching { startForegroundService(i) }
                .onFailure { Toast.makeText(this, "Couldn't start screen recording.", Toast.LENGTH_SHORT).show() }
        }
        finish()
    }

    companion object { private const val REQ = 4207 }
}

class ScreenRecordService : Service() {
    private var projection: MediaProjection? = null
    private var recorder: MediaRecorder? = null
    private var display: VirtualDisplay? = null
    private var pfd: ParcelFileDescriptor? = null
    private var item: Uri? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { stopRecording(); return START_NOT_STICKY }
        val code = intent?.getIntExtra(EXTRA_CODE, 0) ?: 0
        @Suppress("DEPRECATION")
        val data: Intent? = intent?.getParcelableExtra(EXTRA_DATA)
        if (data == null || running) { if (!running) stopSelf(); return START_NOT_STICKY }
        // The foreground service has to be up before the projection is taken (Android 14+).
        if (Build.VERSION.SDK_INT >= 29) startForeground(NOTIFICATION_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        else startForeground(NOTIFICATION_ID, notification())
        runCatching { start(code, data) }.onFailure {
            Log.w(TAG, "screen record failed: ${it.javaClass.simpleName}")
            Toast.makeText(this, "Couldn't start screen recording.", Toast.LENGTH_SHORT).show()
            stopRecording()
        }
        return START_NOT_STICKY
    }

    private fun start(code: Int, data: Intent) {
        val mpm = getSystemService(MediaProjectionManager::class.java)
        val p = mpm.getMediaProjection(code, data) ?: error("no projection")
        projection = p
        p.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { Handler(Looper.getMainLooper()).post { stopRecording() } }
        }, Handler(Looper.getMainLooper()))

        val wm = getSystemService(WindowManager::class.java)
        val b = wm.maximumWindowMetrics.bounds
        var w = b.width(); var h = b.height()
        // Keep encoders happy: at most 1920 on the long side, even sizes.
        val scale = minOf(1f, 1920f / maxOf(w, h))
        w = ((w * scale).toInt() / 2) * 2; h = ((h * scale).toInt() / 2) * 2
        val dpi = resources.displayMetrics.densityDpi

        val name = "Rift_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".mp4"
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Rift")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: error("no media item")
        item = uri
        val fd = contentResolver.openFileDescriptor(uri, "w") ?: error("no fd")
        pfd = fd

        val hasMic = checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else @Suppress("DEPRECATION") MediaRecorder()
        if (hasMic) r.setAudioSource(MediaRecorder.AudioSource.MIC)
        r.setVideoSource(MediaRecorder.VideoSource.SURFACE)
        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        if (hasMic) {
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(128_000)
            r.setAudioSamplingRate(44_100)
        }
        r.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
        r.setVideoSize(w, h)
        r.setVideoFrameRate(60)
        r.setVideoEncodingBitRate(16_000_000)
        r.setOutputFile(fd.fileDescriptor)
        r.prepare()
        recorder = r
        display = p.createVirtualDisplay("RiftRecord", w, h, dpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, null)
        r.start()
        running = true
        Toast.makeText(this, "Recording. Tap Screen record again to stop.", Toast.LENGTH_SHORT).show()
    }

    private fun stopRecording() {
        val wasRunning = running
        running = false
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        runCatching { display?.release() }
        display = null
        runCatching { projection?.stop() }
        projection = null
        runCatching { pfd?.close() }
        pfd = null
        item?.let { uri ->
            runCatching {
                contentResolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
            }
            if (wasRunning) Toast.makeText(this, "Saved to Movies/Rift.", Toast.LENGTH_SHORT).show()
        }
        item = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (running) stopRecording()
        super.onDestroy()
    }

    private fun notification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Screen recording", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(
            this, 1, Intent(this, ScreenRecordService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.presence_video_online)
            .setContentTitle("Rift is recording the screen")
            .setContentText("Tap Stop, or the Screen record tile, to finish.")
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Stop", stop).build())
            .build()
    }

    companion object {
        private const val TAG = "RiftRecord"
        private const val CHANNEL = "rift_screen_record"
        private const val NOTIFICATION_ID = 4208
        const val EXTRA_CODE = "code"
        const val EXTRA_DATA = "data"
        const val ACTION_STOP = "com.overclocked.launcher.action.STOP_RECORDING"
        @Volatile var running: Boolean = false
            private set

        fun toggle(context: Context) {
            if (running) {
                context.startService(Intent(context, ScreenRecordService::class.java).setAction(ACTION_STOP))
            } else {
                context.startActivity(Intent(context, ScreenRecordActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }
}
