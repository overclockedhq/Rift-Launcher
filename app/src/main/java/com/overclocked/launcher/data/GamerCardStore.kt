package com.overclocked.launcher.data

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Local Gamer Card profile for this handheld.
 *
 * Phase 1 keeps everything on device: gamertag, optional motto, and a
 * copied avatar file under [AVATAR_FILE]. The [schemaVersion] field is
 * the hook for a later Overclocked HQ account sync. This store never
 * talks to the network.
 */
object GamerCardStore {

    const val PREFS_NAME = "gamer_card"
    const val AVATAR_FILE = "gamer_card_avatar.jpg"
    const val SCHEMA_VERSION = 1
    private const val KEY_SCHEMA = "schema_version"
    private const val KEY_DISPLAY_NAME = "display_name"
    private const val KEY_MOTTO = "motto"
    private const val KEY_HAS_AVATAR = "has_avatar"
    private const val KEY_AVATAR_REV = "avatar_rev"
    private const val MAX_NAME = 24
    private const val MAX_MOTTO = 80
    private const val AVATAR_MAX_DIM = 512

    data class Profile(
        val displayName: String = "",
        val motto: String = "",
        val avatarPath: String? = null,
        val avatarRevision: Int = 0,
        val schemaVersion: Int = SCHEMA_VERSION,
    )

    private val _profile = MutableStateFlow(Profile())
    val profile: StateFlow<Profile> = _profile.asStateFlow()

    @Volatile
    private var loaded = false

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun avatarFile(context: Context): File =
        File(context.applicationContext.filesDir, AVATAR_FILE)

    fun init(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            publish(context)
            loaded = true
        }
    }

    private fun publish(context: Context) {
        val prefs = prefs(context)
        val file = avatarFile(context)
        val hasAvatar = prefs.getBoolean(KEY_HAS_AVATAR, false) && file.isFile && file.length() > 0L
        _profile.value = Profile(
            displayName = prefs.getString(KEY_DISPLAY_NAME, "") ?: "",
            motto = prefs.getString(KEY_MOTTO, "") ?: "",
            avatarPath = if (hasAvatar) file.absolutePath else null,
            avatarRevision = prefs.getInt(KEY_AVATAR_REV, 0),
            schemaVersion = prefs.getInt(KEY_SCHEMA, SCHEMA_VERSION),
        )
    }

    fun setDisplayName(context: Context, name: String) {
        init(context)
        val trimmed = name.trim().take(MAX_NAME)
        prefs(context).edit()
            .putInt(KEY_SCHEMA, SCHEMA_VERSION)
            .putString(KEY_DISPLAY_NAME, trimmed)
            .apply()
        publish(context)
        Ochq.onProfileChanged(context)
    }

    fun setMotto(context: Context, motto: String) {
        init(context)
        val trimmed = motto.replace('\n', ' ').trim().take(MAX_MOTTO)
        prefs(context).edit()
            .putInt(KEY_SCHEMA, SCHEMA_VERSION)
            .putString(KEY_MOTTO, trimmed)
            .apply()
        publish(context)
        Ochq.onProfileChanged(context)
    }

    /**
     * Copies [uri] into app-internal storage so the photo survives after
     * the picker grant ends. Returns false when the image cannot be read.
     */
    fun saveAvatar(context: Context, uri: Uri): Boolean {
        init(context)
        val app = context.applicationContext
        val decoded = runCatching {
            app.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input)
            }
        }.getOrNull() ?: return false
        val scaled = scaleDown(decoded, AVATAR_MAX_DIM)
        val dest = avatarFile(app)
        val tmp = File(app.filesDir, "$AVATAR_FILE.tmp")
        val wrote = runCatching {
            tmp.outputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            if (dest.exists()) dest.delete()
            tmp.renameTo(dest)
        }.getOrDefault(false)
        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()
        if (!wrote || !dest.isFile) {
            tmp.delete()
            return false
        }
        val nextRev = prefs(app).getInt(KEY_AVATAR_REV, 0) + 1
        prefs(app).edit()
            .putInt(KEY_SCHEMA, SCHEMA_VERSION)
            .putBoolean(KEY_HAS_AVATAR, true)
            .putInt(KEY_AVATAR_REV, nextRev)
            .apply()
        publish(app)
        Ochq.onAvatarChanged(app)
        return true
    }

    fun clearAvatar(context: Context) {
        init(context)
        val app = context.applicationContext
        avatarFile(app).delete()
        File(app.filesDir, "$AVATAR_FILE.tmp").delete()
        prefs(app).edit()
            .putBoolean(KEY_HAS_AVATAR, false)
            .putInt(KEY_AVATAR_REV, prefs(app).getInt(KEY_AVATAR_REV, 0) + 1)
            .apply()
        publish(app)
        Ochq.onAvatarCleared(app)
    }

    /**
     * Visible gamertag: saved card name, else the launcher profile name,
     * else the linked RetroAchievements username, else Player.
     */
    fun resolvedDisplayName(
        profile: Profile,
        launcherUserName: String,
        raUsername: String?,
        context: Context? = null,
    ): String {
        profile.displayName.trim().takeIf { it.isNotEmpty() }?.let { return it }
        launcherUserName.trim().takeIf { it.isNotEmpty() }?.let { return it }
        raUsername?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        val deviceUser = context?.let { deviceUserName(it) }
        return deviceUser?.takeIf { it.isNotBlank() } ?: "Player"
    }

    fun monogram(name: String): String {
        val letters = name.trim().split(Regex("\\s+"))
            .mapNotNull { part -> part.firstOrNull { it.isLetterOrDigit() } }
        return when {
            letters.size >= 2 -> "${letters[0]}${letters[1]}".uppercase()
            letters.size == 1 -> letters[0].uppercase()
            else -> "P"
        }
    }

    private fun deviceUserName(context: Context): String? = runCatching {
        Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
    }.getOrNull()?.trim()?.takeIf { it.isNotEmpty() }

    private fun scaleDown(src: Bitmap, maxDim: Int): Bitmap {
        val longEdge = maxOf(src.width, src.height)
        if (longEdge <= maxDim) return src
        val scale = maxDim.toFloat() / longEdge.toFloat()
        val w = (src.width * scale).toInt().coerceAtLeast(1)
        val h = (src.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }
}
