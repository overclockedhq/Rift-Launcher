package com.overclocked.launcher.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Local prefs for compatibility reports. */
object CompatReportStore {
    private const val PREFS = "compat_reports"
    private const val KEY_PROMPTS = "prompts_enabled"
    private const val KEY_NEVER = "never_ask"
    private const val KEY_REPORTED = "reported"
    private const val KEY_QUEUE = "queue"
    private const val KEY_LAST_DRIVER = "last_driver"
    private const val KEY_CUSTOM_DRIVERS = "custom_driver_tree"
    private const val KEY_PPSSPP = "ppsspp_tree"
    private const val KEY_AZAHAR = "azahar_tree"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun promptsEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_PROMPTS, true)

    fun setPromptsEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_PROMPTS, enabled).apply()
    }

    fun neverAsk(context: Context): Boolean = prefs(context).getBoolean(KEY_NEVER, false)

    fun setNeverAsk(context: Context, never: Boolean) {
        prefs(context).edit().putBoolean(KEY_NEVER, never).apply()
    }

    fun reportKey(gameId: String, emulator: String) = "$gameId|$emulator"

    fun alreadyReported(context: Context, gameId: String, emulator: String): Boolean =
        reported(context).contains(reportKey(gameId, emulator))

    fun markReported(context: Context, gameId: String, emulator: String) {
        val next = reported(context) + reportKey(gameId, emulator)
        prefs(context).edit().putStringSet(KEY_REPORTED, next).apply()
    }

    fun lastDriver(context: Context, emulator: String): String? =
        prefs(context).getString("$KEY_LAST_DRIVER:$emulator", null)?.takeIf { it.isNotBlank() }

    fun setLastDriver(context: Context, emulator: String, driver: String) {
        prefs(context).edit().putString("$KEY_LAST_DRIVER:$emulator", driver.take(200)).apply()
    }

    fun customDriverTree(context: Context): String? =
        prefs(context).getString(KEY_CUSTOM_DRIVERS, null)

    fun setCustomDriverTree(context: Context, uri: String?) {
        prefs(context).edit().putString(KEY_CUSTOM_DRIVERS, uri).apply()
    }

    fun ppssppTree(context: Context): String? = prefs(context).getString(KEY_PPSSPP, null)
    fun setPpssppTree(context: Context, uri: String?) {
        prefs(context).edit().putString(KEY_PPSSPP, uri).apply()
    }

    fun azaharTree(context: Context): String? = prefs(context).getString(KEY_AZAHAR, null)
    fun setAzaharTree(context: Context, uri: String?) {
        prefs(context).edit().putString(KEY_AZAHAR, uri).apply()
    }

    fun enqueue(context: Context, body: JSONObject) {
        val arr = queue(context)
        arr.put(body)
        prefs(context).edit().putString(KEY_QUEUE, arr.toString()).apply()
    }

    fun queue(context: Context): JSONArray =
        runCatching { JSONArray(prefs(context).getString(KEY_QUEUE, "[]")) }.getOrDefault(JSONArray())

    fun replaceQueue(context: Context, arr: JSONArray) {
        prefs(context).edit().putString(KEY_QUEUE, arr.toString()).apply()
    }

    private fun reported(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_REPORTED, emptySet()) ?: emptySet()
}
