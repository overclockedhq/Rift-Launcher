package com.overclocked.launcher.data

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.overclocked.launcher.controlcenter.CcRepository
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * One-file backup of Rift settings, layouts, playlists, milestones,
 * themes, and per-game profiles. Discord and Steam login tokens, API
 * keys, and metadata credentials stay out. Restore asks first.
 */
object RiftBackup {
    private val SECRET_KEYS = setOf(
        "steamgriddb_api_key",
        "steamgriddb_key_valid",
        "metadata_credentials_json",
        "steam_id64",
        "steam_display_name",
    )

    suspend fun export(context: Context, dest: Uri): Boolean {
        val prefs = context.launcherDataStore.data.first()
        val dump = JSONObject()
        prefs.asMap().forEach { (key, value) ->
            if (key.name in SECRET_KEYS) return@forEach
            when (value) {
                is String -> dump.put(key.name, JSONObject().put("t", "s").put("v", value))
                is Boolean -> dump.put(key.name, JSONObject().put("t", "b").put("v", value))
                is Int -> dump.put(key.name, JSONObject().put("t", "i").put("v", value))
                is Long -> dump.put(key.name, JSONObject().put("t", "l").put("v", value))
                is Float -> dump.put(key.name, JSONObject().put("t", "f").put("v", value.toDouble()))
            }
        }
        val themePrefs = context.getSharedPreferences("rift_theme", Context.MODE_PRIVATE)
        val dualPrefs = context.getSharedPreferences("rift_dual_screen", Context.MODE_PRIVATE)
        val overlay = CcRepository(context).exportJson()
        return runCatching {
            context.contentResolver.openOutputStream(dest)?.use { out ->
                ZipOutputStream(out).use { zip ->
                    zip.putNextEntry(ZipEntry("backup.json"))
                    val root = JSONObject()
                        .put("format", "riftbackup")
                        .put("version", 1)
                        .put("datastore", dump)
                        .put("themeActive", themePrefs.getString("active_id", "glass"))
                        .put("themePack", themePrefs.getString("pack_json", "") ?: "")
                        .put("themeRemixes", themePrefs.getString("remixes", "[]"))
                        .put("overlayConfig", overlay)
                        .put("dualEnabled", dualPrefs.getBoolean("enabled", false))
                        .put("dualBottom", dualPrefs.getString("bottom_mode", "CONTROL"))
                        .put("gameOverlayProfiles", GameSessionProfiles.exportJson(context))
                    zip.write(root.toString(2).toByteArray())
                    zip.closeEntry()
                    zip.putNextEntry(ZipEntry("README.txt"))
                    zip.write("Rift backup. Login tokens and API keys are not included. Sign in again after restore.".toByteArray())
                    zip.closeEntry()
                }
            } ?: return false
            true
        }.getOrDefault(false)
    }

    fun peek(context: Context, source: Uri): String? = runCatching {
        val root = readRoot(context, source) ?: return null
        if (root.optString("format") != "riftbackup") return null
        "Backup with ${root.getJSONObject("datastore").length()} settings"
    }.getOrNull()

    suspend fun restore(context: Context, source: Uri): Boolean {
        val root = readRoot(context, source) ?: return false
        if (root.optString("format") != "riftbackup") return false
        val dump = root.getJSONObject("datastore")
        context.launcherDataStore.edit { prefs ->
            val keys = dump.keys()
            while (keys.hasNext()) {
                val name = keys.next()
                if (name in SECRET_KEYS) continue
                val obj = dump.getJSONObject(name)
                when (obj.optString("t")) {
                    "s" -> prefs[stringPreferencesKey(name)] = obj.optString("v")
                    "b" -> prefs[booleanPreferencesKey(name)] = obj.optBoolean("v")
                    "i" -> prefs[intPreferencesKey(name)] = obj.optInt("v")
                    "l" -> prefs[longPreferencesKey(name)] = obj.optLong("v")
                    "f" -> prefs[floatPreferencesKey(name)] = obj.optDouble("v").toFloat()
                }
            }
        }
        context.getSharedPreferences("rift_theme", Context.MODE_PRIVATE).edit()
            .putString("active_id", root.optString("themeActive", "glass"))
            .putString("pack_json", root.optString("themePack"))
            .putString("remixes", root.optString("themeRemixes", "[]"))
            .apply()
        RiftThemeStore.init(context)
        RiftCustomizationStore.init(context)
        val overlay = root.optString("overlayConfig")
        if (overlay.isNotBlank()) CcRepository(context).importJson(overlay)
        DualScreenPrefs.init(context)
        DualScreenPrefs.set(context, root.optBoolean("dualEnabled", false))
        DualBottomMode.entries.firstOrNull { it.name == root.optString("dualBottom") }?.let {
            DualScreenPrefs.setBottomMode(context, it)
        }
        val profiles = root.optString("gameOverlayProfiles")
        if (profiles.isNotBlank()) GameSessionProfiles.importJson(context, profiles)
        return true
    }

    private fun readRoot(context: Context, source: Uri): JSONObject? {
        context.contentResolver.openInputStream(source)?.use { input ->
            ZipInputStream(input).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.name == "backup.json" || entry.name.endsWith("/backup.json")) {
                        return JSONObject(zip.readBytes().toString(Charsets.UTF_8))
                    }
                }
            }
        }
        return null
    }
}
