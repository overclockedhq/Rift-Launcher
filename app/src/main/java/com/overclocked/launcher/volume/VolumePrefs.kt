package com.overclocked.launcher.volume

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Local switches for the volume overlay. Kept in SharedPreferences so the
 * accessibility service and MainActivity can read them without DataStore.
 */
internal object VolumePrefs {
    private const val PREFS = "rift_volume_overlay"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_PROMPT_SEEN = "prompt_seen"
    private const val KEY_PROMPT_REQUEST = "prompt_request"

    private val enabledFlow = MutableStateFlow(false)
    private val promptRequestFlow = MutableStateFlow(0)
    @Volatile private var loaded = false

    fun enabled(context: Context): Boolean {
        ensure(context)
        return enabledFlow.value
    }

    fun enabledFlow(context: Context): StateFlow<Boolean> {
        ensure(context)
        return enabledFlow.asStateFlow()
    }

    fun promptRequestFlow(context: Context): StateFlow<Int> {
        ensure(context)
        return promptRequestFlow.asStateFlow()
    }

    fun promptSeen(context: Context): Boolean {
        ensure(context)
        return prefs(context).getBoolean(KEY_PROMPT_SEEN, false)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        ensure(context)
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
        enabledFlow.value = enabled
        if (!enabled) VolumeSession.hideNow()
    }

    fun markPromptSeen(context: Context) {
        prefs(context).edit().putBoolean(KEY_PROMPT_SEEN, true).apply()
    }

    fun requestPrompt(context: Context) {
        ensure(context)
        val next = promptRequestFlow.value + 1
        prefs(context).edit().putInt(KEY_PROMPT_REQUEST, next).apply()
        promptRequestFlow.value = next
    }

    fun shouldShowFirstRunPrompt(context: Context): Boolean {
        ensure(context)
        return !promptSeen(context)
    }

    private fun ensure(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val p = prefs(context)
            enabledFlow.value = p.getBoolean(KEY_ENABLED, false)
            promptRequestFlow.value = p.getInt(KEY_PROMPT_REQUEST, 0)
            loaded = true
        }
    }

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
