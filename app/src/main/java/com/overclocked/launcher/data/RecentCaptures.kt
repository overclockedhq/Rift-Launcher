package com.overclocked.launcher.data

import android.app.WallpaperManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 0.5.6: the Recent captures home widget's data — the user's own
 * screenshots and screen recordings from MediaStore.
 *
 * Where captures land: system screenshots (the control center's
 * Screenshot tile uses the accessibility GLOBAL_ACTION_TAKE_SCREENSHOT,
 * which the system saves to Pictures/Screenshots), Rift's screen
 * recordings (Movies/Rift, see ScreenRecord), and anything saved
 * under Pictures/Rift. Only those folders are queried — the widget
 * is for game captures, not the whole photo library.
 *
 * Reading needs READ_MEDIA_IMAGES / READ_MEDIA_VIDEO (requested
 * from the widget itself, never silently). Every query checks the
 * matching grant first and returns empty without it; nothing here
 * throws on a missing permission.
 */
object RecentCaptures {

    /** One screenshot or clip. [dateAddedSec] is MediaStore's DATE_ADDED (epoch seconds). */
    data class Capture(
        val uri: Uri,
        val isVideo: Boolean,
        val dateAddedSec: Long,
        val durationMs: Long,
        val mimeType: String
    ) {
        val dateAddedMs: Long get() = dateAddedSec * 1000L
    }

    private val capturePaths = listOf(
        "Pictures/Screenshots",
        "Pictures/Rift",
        "Movies/Rift"
    )

    private fun pathSelection(): Pair<String, Array<String>> {
        val clause = capturePaths.joinToString(" OR ") {
            "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
        }
        return "($clause)" to capturePaths.map { "$it%" }.toTypedArray()
    }

    /**
     * The [limit] newest captures across images and videos, newest
     * first. Blocking — call off the main thread. Collections the
     * user has not granted are skipped, so an images-only grant
     * still shows screenshots.
     */
    fun latest(context: Context, limit: Int = 4): List<Capture> {
        val found = mutableListOf<Capture>()
        if (Permissions.hasMediaImagesAccess(context)) {
            found += queryCollection(
                context, MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                isVideo = false, limit = limit
            )
        }
        if (Permissions.hasMediaVideoAccess(context)) {
            found += queryCollection(
                context, MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                isVideo = true, limit = limit
            )
        }
        return found.sortedByDescending { it.dateAddedSec }.take(limit)
    }

    /**
     * 0.6.0 (Shutterbug milestone): total captures across the
     * capture folders, or null when neither media permission is
     * granted — unknown is not zero. Blocking — call off the
     * main thread.
     */
    fun countAll(context: Context): Int? {
        val images = Permissions.hasMediaImagesAccess(context)
        val videos = Permissions.hasMediaVideoAccess(context)
        if (!images && !videos) return null
        var count = 0
        if (images) {
            count += countCollection(context, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, 0L)
        }
        if (videos) {
            count += countCollection(context, MediaStore.Video.Media.EXTERNAL_CONTENT_URI, 0L)
        }
        return count
    }

    /** How many captures landed in the last 7 days. Blocking — call off the main thread. */
    fun countThisWeek(context: Context, nowMs: Long = System.currentTimeMillis()): Int {
        val sinceSec = (nowMs - 7 * 86_400_000L) / 1000L
        var count = 0
        if (Permissions.hasMediaImagesAccess(context)) {
            count += countCollection(
                context, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, sinceSec
            )
        }
        if (Permissions.hasMediaVideoAccess(context)) {
            count += countCollection(
                context, MediaStore.Video.Media.EXTERNAL_CONTENT_URI, sinceSec
            )
        }
        return count
    }

    private fun queryCollection(
        context: Context,
        collection: Uri,
        isVideo: Boolean,
        limit: Int
    ): List<Capture> {
        val (selection, args) = pathSelection()
        val projection = if (isVideo) {
            arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DATE_ADDED,
                MediaStore.MediaColumns.MIME_TYPE,
                MediaStore.Video.Media.DURATION
            )
        } else {
            arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DATE_ADDED,
                MediaStore.MediaColumns.MIME_TYPE
            )
        }
        val queryArgs = Bundle().apply {
            putStringArray(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, args)
            putString(
                android.content.ContentResolver.QUERY_ARG_SQL_SELECTION, selection
            )
            putString(
                android.content.ContentResolver.QUERY_ARG_SQL_SORT_ORDER,
                "${MediaStore.MediaColumns.DATE_ADDED} DESC"
            )
            putInt(android.content.ContentResolver.QUERY_ARG_LIMIT, limit)
        }
        val out = mutableListOf<Capture>()
        runCatching {
            context.contentResolver.query(collection, projection, queryArgs, null)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                val durCol = if (isVideo) {
                    cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                } else -1
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    out += Capture(
                        uri = ContentUris.withAppendedId(collection, id),
                        isVideo = isVideo,
                        dateAddedSec = cursor.getLong(dateCol),
                        durationMs = if (durCol >= 0) cursor.getLong(durCol) else 0L,
                        mimeType = cursor.getString(mimeCol)
                            ?: if (isVideo) "video/mp4" else "image/png"
                    )
                }
            }
        }
        return out
    }

    private fun countCollection(context: Context, collection: Uri, sinceSec: Long): Int {
        val (selection, args) = pathSelection()
        var count = 0
        runCatching {
            context.contentResolver.query(
                collection,
                arrayOf(MediaStore.MediaColumns._ID),
                "$selection AND ${MediaStore.MediaColumns.DATE_ADDED} >= ?",
                args + sinceSec.toString(),
                null
            )?.use { cursor -> count = cursor.count }
        }
        return count
    }

    /** Open one capture in the user's viewer/player app. */
    fun openCapture(context: Context, capture: Capture) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(capture.uri, capture.mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            Toast.makeText(
                context, "No app found to open this capture", Toast.LENGTH_SHORT
            ).show()
        }
    }

    /** Share one capture through the system chooser. */
    fun shareCapture(context: Context, capture: Capture) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = capture.mimeType
            putExtra(Intent.EXTRA_STREAM, capture.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Share capture").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }.onFailure {
            Toast.makeText(
                context, "No app found to share this capture", Toast.LENGTH_SHORT
            ).show()
        }
    }

    /**
     * Set an image capture as the system wallpaper. False when the
     * stream cannot be read or WallpaperManager refuses it.
     */
    suspend fun setWallpaper(context: Context, capture: Capture): Boolean {
        if (capture.isVideo) return false
        return withContext(Dispatchers.IO) {
            runCatching {
                val stream = context.contentResolver.openInputStream(capture.uri)
                    ?: return@runCatching false
                stream.use {
                    WallpaperManager.getInstance(context).setStream(it)
                }
                true
            }.getOrDefault(false)
        }
    }

    /** "just now" / "14 min ago" / "2 h ago" / "3 d ago" for a capture time. */
    fun captureAgoLabel(epochMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (epochMs <= 0L) return "a while ago"
        val mins = (nowMs - epochMs) / 60_000L
        return when {
            mins < 1 -> "just now"
            mins < 60 -> "$mins min ago"
            mins < 60 * 24 -> "${mins / 60} h ago"
            else -> "${mins / (60 * 24)} d ago"
        }
    }

    /** Video duration badge text ("0:12", "1:05", "12:30"). */
    fun durationLabel(durationMs: Long): String {
        if (durationMs <= 0L) return ""
        val totalSec = durationMs / 1000L
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return "%d:%02d".format(mins, secs)
    }
}
