package com.overclocked.launcher.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Status bar chrome prefs that every status surface can read without
 * threading another SettingsScreen parameter. Battery level colors stay
 * off by default so the B1 cluster is monochrome unless the user turns
 * the previous green / yellow / red fills back on.
 */
object StatusBarChrome {
    private const val PREFS = "rift_status_bar"
    private const val KEY_LEVEL_COLORS = "battery_level_colors"

    private val _levelColors = MutableStateFlow(false)
    val levelColors: StateFlow<Boolean> = _levelColors.asStateFlow()

    fun init(context: Context) {
        _levelColors.value = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_LEVEL_COLORS, false)
    }

    fun setLevelColors(context: Context, on: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LEVEL_COLORS, on)
            .apply()
        _levelColors.value = on
    }
}
