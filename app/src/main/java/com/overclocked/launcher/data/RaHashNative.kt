package com.overclocked.launcher.data

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log

/**
 * JNI bridge to libra_hash.so (rcheevos rc_hash, shipped prebuilt for
 * all four ABIs). The native side reads the ROM or disc through the
 * file descriptor and opens companion files (.bin next to a .cue,
 * tracks next to a .gdi) through [FileOpener]. When the library fails
 * to load, [isAvailable] is false and [RetroAchievements] hashes in
 * Kotlin instead.
 *
 * The JNI symbol is Java_com_overclocked_launcher_data_RaHashNative_nativeGenerateHash,
 * so this class's package, name and method signature must not change.
 */
object RaHashNative {
    private const val TAG = "RaHashNative"

    /** Called from native code: open a sibling file by path, return a detached fd or -1. */
    fun interface FileOpener {
        fun openFile(path: String): Int
    }

    val isAvailable: Boolean = try {
        System.loadLibrary("ra_hash")
        true
    } catch (e: UnsatisfiedLinkError) {
        Log.w(TAG, "libra_hash.so failed to load, RA hashing falls back to manual: ${e.message}")
        false
    }

    private external fun nativeGenerateHash(fd: Int, consoleId: Int, displayPath: String, opener: FileOpener): String?

    /** rc_hash for [gameUri], or null when the native side can't hash it. */
    fun generateHash(context: Context, gameUri: Uri, consoleId: Int, displayPath: String): String? {
        if (!isAvailable) return null
        val pfd = runCatching { context.contentResolver.openFileDescriptor(gameUri, "r") }.getOrNull() ?: return null
        val fd = pfd.detachFd()
        pfd.close()
        if (fd < 0) return null
        return try {
            nativeGenerateHash(fd, consoleId, displayPath, SiblingOpener(context, gameUri))
        } catch (e: Exception) {
            Log.w(TAG, "native RA hash failed: ${e.message}")
            null
        } finally {
            runCatching { ParcelFileDescriptor.adoptFd(fd).close() }
        }
    }

    private class SiblingOpener(private val context: Context, private val gameUri: Uri) : FileOpener {
        override fun openFile(path: String): Int {
            val name = Uri.decode(path.substringAfterLast('/').substringAfterLast('\\'))
            if (name.isNullOrBlank()) return -1
            return RetroAchievements.openSiblingFd(context, gameUri, name)
        }
    }
}
