package com.overclocked.launcher.data

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log

/**
 * RaHashNative — the official rcheevos hash module, bound via JNI
 * (v0.4.5).
 *
 * Before this change, Rift hashed ROMs by hand in RetroAchievements.kt
 * (B62 cartridge hashers, B65 disc hashers), re-implementing
 * rcheevos' rules from its docs. That drifted in the details —
 * PC Engine headered ROMs hashed raw (rcheevos strips a 512-byte
 * header), SNES stripped on size % 1024 == 512 where rcheevos
 * strips on size % 8192 == 512, NES FDS headers were not stripped,
 * and PS1 .pbp files hashed whole-file where rcheevos has no PBP
 * path at all — so those games computed a hash RetroAchievements
 * has never seen and reported "no set for this ROM".
 *
 * This object replaces the hand-rolled hashing with the real thing:
 * the vendored rcheevos sources (app/src/main/cpp/rcheevos/)
 * behind a thin fd-based wrapper (ra_hash.c). Rift reads ROMs
 * through SAF content:// URIs, which fopen cannot open, so the
 * wrapper is fed an already-open fd for the game file and resolves
 * sibling files (a .bin next to a .cue, track .bins next to a .gdi)
 * through [FileOpener]. The hash produced is exactly what
 * rc_hash_generate produces for the same console id — the same code
 * RetroAchievements' own RAHasher uses.
 *
 * What still goes through the manual path (see RetroAchievements):
 * - .cso / .ciso images — rcheevos cannot open compressed ISOs;
 *   Rift's own CSO decompressor yields exactly the bytes an ISO
 *   would hash, so the manual path is correct there.
 * - Anything when this library fails to load — the manual hashers
 *   remain as a fallback (with their known divergences).
 * - .chd images — neither path can hash them: rcheevos has no CHD
 *   decoder in-tree (that needs libchdr, a separate job). .chd
 *   games report HashFailed ("Couldn't read ROM"), never a wrong
 *   "no set".
 */
object RaHashNative {
    private const val TAG = "RaHashNative"

    /**
     * Opens a sibling file for native hashing. `path` is the display
     * path rcheevos built (directory of the game's display path +
     * referenced file name) — resolve by the file NAME at the end of
     * it, and return an open fd the native side then owns and closes,
     * or -1 when the file cannot be opened.
     */
    fun interface FileOpener {
        fun openFile(path: String): Int
    }

    /** False when libra_hash.so failed to load; callers fall back
     * to the manual hashers in RetroAchievements. */
    val isAvailable: Boolean

    init {
        var ok = false
        try {
            System.loadLibrary("ra_hash")
            ok = true
        } catch (e: UnsatisfiedLinkError) {
            Log.w(TAG, "libra_hash.so failed to load, RA hashing falls back to manual: ${e.message}")
        }
        isAvailable = ok
    }

    private external fun nativeGenerateHash(
        fd: Int,
        consoleId: Int,
        displayPath: String,
        opener: FileOpener,
    ): String?

    /**
     * The RetroAchievements MD5 for the game at [gameUri], hashed
     * by the official rcheevos module for [consoleId]. Null when the
     * library is unavailable or the file cannot be hashed for this
     * console.
     *
     * [displayPath] is the string rcheevos sees: the game's document
     * URI, guaranteed by the caller to end with the game's real
     * extension (rcheevos checks extensions for disc images, and
     * builds sibling paths from this string's directory).
     */
    fun generateHash(
        context: Context,
        gameUri: Uri,
        consoleId: Int,
        displayPath: String,
    ): String? {
        if (!isAvailable) return null
        val pfd = runCatching { context.contentResolver.openFileDescriptor(gameUri, "r") }
            .getOrNull() ?: return null
        // detachFd: the raw fd leaves the ParcelFileDescriptor's
        // ownership — close it ourselves after the native call, so
        // the native side can dup it freely without double-close.
        val fd = pfd.detachFd()
        pfd.close()
        if (fd < 0) return null
        return try {
            nativeGenerateHash(fd, consoleId, displayPath, SiblingOpener(context, gameUri))
        } catch (e: Exception) {
            Log.w(TAG, "native RA hash failed: ${e.message}")
            null
        } finally {
            // adoptFd takes ownership of the raw fd so close() releases it.
            runCatching { ParcelFileDescriptor.adoptFd(fd).close() }
        }
    }

    /** Resolves sibling files by name, next to the game file. */
    private class SiblingOpener(
        private val context: Context,
        private val gameUri: Uri,
    ) : FileOpener {
        override fun openFile(path: String): Int {
            val fileName = path.substringAfterLast('/').substringAfterLast('\\')
                .let { Uri.decode(it) }
                .takeIf { it.isNotBlank() } ?: return -1
            return RetroAchievements.openSiblingFd(context, gameUri, fileName)
        }
    }
}
