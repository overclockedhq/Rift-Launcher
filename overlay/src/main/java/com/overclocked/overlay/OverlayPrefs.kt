package com.overclocked.overlay

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.overlayAppStore by preferencesDataStore(name = "rift_overlay_app")

class OverlayPrefs(private val context: Context) {
    private val setupDoneKey = booleanPreferencesKey("setup_done")
    private val accentKey = intPreferencesKey("accent_color_argb")
    private val dualKey = booleanPreferencesKey("dual_screen")
    private val bottomKey = booleanPreferencesKey("bottom_overlay")

    val setupDone: Flow<Boolean> = context.overlayAppStore.data.map { it[setupDoneKey] ?: false }
    val accentArgb: Flow<Int> = context.overlayAppStore.data.map { it[accentKey] ?: DEFAULT_ACCENT }
    val dualScreen: Flow<Boolean> = context.overlayAppStore.data.map { it[dualKey] ?: false }
    val bottomOverlay: Flow<Boolean> = context.overlayAppStore.data.map { it[bottomKey] ?: true }

    suspend fun setSetupDone(done: Boolean) {
        context.overlayAppStore.edit { it[setupDoneKey] = done }
    }

    suspend fun setAccent(argb: Int) {
        context.overlayAppStore.edit { it[accentKey] = argb }
    }

    suspend fun setDualScreen(on: Boolean) {
        context.overlayAppStore.edit { it[dualKey] = on }
    }

    suspend fun setBottomOverlay(on: Boolean) {
        context.overlayAppStore.edit { it[bottomKey] = on }
    }

    companion object {
        const val DEFAULT_ACCENT: Int = 0xFFE05A4E.toInt()
        const val LAUNCHER_PACKAGE = "com.overclocked.launcher"
    }
}
