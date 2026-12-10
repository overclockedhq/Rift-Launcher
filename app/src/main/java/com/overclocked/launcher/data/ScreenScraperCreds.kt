package com.overclocked.launcher.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.overclocked.launcher.BuildConfig

/**
 * ScreenScraper developer credentials — ES-DE style (Dec 10, 2026).
 *
 * Users do NOT need their own ScreenScraper account: requests go
 * through Rift's shared developer credentials by default, and a user
 * may add their own dev ID + password in Settings if they want to
 * (their own credentials win when both fields are filled).
 *
 * Precedence (highest first):
 * 1. The user's own dev id + password, entered in Settings → Artwork
 *    → Metadata sources → ScreenScraper. Stored encrypted on-device
 *    (EncryptedSharedPreferences, AES256-GCM, Keystore-backed — the
 *    same store as the Steam tokens), never in the DataStore JSON
 *    blob, never in source, never logged.
 * 2. Rift's shared dev credentials, baked in at build time from
 *    local.properties (screenscraper.devId / screenscraper.devPassword)
 *    via BuildConfig. Chris adds these on his build machine; the file
 *    is local-only, gitignored, never committed, and no literal
 *    credential value ever appears in the repo.
 * 3. Not configured — ScreenScraper shows as needing setup.
 *
 * The password is never printed anywhere: no log line, UI label or
 * error message ever carries a credential value (see also the
 * query-stripped logging in [MetadataAggregator]).
 */
object ScreenScraperCreds {
    private const val TAG = "ScreenScraperCreds"
    private const val PREFS_NAME = "screenscraper_user_creds"
    private const val KEY_DEV_ID = "dev_id"
    private const val KEY_DEV_PASSWORD = "dev_password"

    private fun encryptedPrefs(context: Context): SharedPreferences? = runCatching {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context, PREFS_NAME, masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }.onFailure {
        Log.w(TAG, "encrypted credential store unavailable: ${it.message}")
    }.getOrNull()

    /**
     * The user's own dev credentials from the encrypted store, or null
     * when nothing was ever saved. A saved pair may be partially blank
     * (the user typed only one field) — [resolve] still needs both.
     */
    fun userCreds(context: Context): Pair<String, String>? {
        val prefs = encryptedPrefs(context) ?: return null
        if (!prefs.contains(KEY_DEV_ID) && !prefs.contains(KEY_DEV_PASSWORD)) return null
        return (prefs.getString(KEY_DEV_ID, "") ?: "") to
            (prefs.getString(KEY_DEV_PASSWORD, "") ?: "")
    }

    /** Save the user's own dev credentials (even partially blank — see [userCreds]). */
    fun saveUserCreds(context: Context, devId: String, devPassword: String) {
        encryptedPrefs(context)?.edit()
            ?.putString(KEY_DEV_ID, devId)
            ?.putString(KEY_DEV_PASSWORD, devPassword)
            ?.apply()
    }

    /** Rift's shared dev credentials from the build (local.properties → BuildConfig), or null when absent. */
    fun sharedCreds(): Pair<String, String>? {
        val id = BuildConfig.SCREENSCRAPER_DEV_ID
        val pw = BuildConfig.SCREENSCRAPER_DEV_PASSWORD
        return if (id.isNotBlank() && pw.isNotBlank()) id to pw else null
    }

    /** Resolve the credentials to use: the user's own pair wins when both fields are filled, else the shared pair. */
    fun resolve(user: Pair<String, String>?): Pair<String, String>? {
        if (user != null && user.first.isNotBlank() && user.second.isNotBlank()) return user
        return sharedCreds()
    }
}
