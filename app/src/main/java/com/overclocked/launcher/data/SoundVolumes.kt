package com.overclocked.launcher.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Independent volumes for the three bundled Rift sounds. Each slider
 * changes only that sound. Default is full so the authored peaks play
 * as shipped: call about -3 dBFS, menu move about -6 dBFS, focus move
 * about -9 dBFS.
 */
object SoundVolumes {
    const val DEFAULT = 1f

    private val callKey = floatPreferencesKey("sound_volume_discord_call")
    private val menuMoveKey = floatPreferencesKey("sound_volume_menu_move")
    private val focusMoveKey = floatPreferencesKey("sound_volume_focus_move")

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile var call: Float = DEFAULT
        private set
    @Volatile var menuMove: Float = DEFAULT
        private set
    @Volatile var focusMove: Float = DEFAULT
        private set

    @Volatile private var watching = false

    fun clamp(value: Float): Float {
        val safe = if (value.isNaN()) DEFAULT else value
        return safe.coerceIn(0f, 1f)
    }

    fun callFlow(context: Context): Flow<Float> =
        context.launcherDataStore.data.map { clamp(it[callKey] ?: DEFAULT) }

    fun menuMoveFlow(context: Context): Flow<Float> =
        context.launcherDataStore.data.map { clamp(it[menuMoveKey] ?: DEFAULT) }

    fun focusMoveFlow(context: Context): Flow<Float> =
        context.launcherDataStore.data.map { clamp(it[focusMoveKey] ?: DEFAULT) }

    fun startWatching(context: Context) {
        if (watching) return
        watching = true
        val app = context.applicationContext
        scope.launch { callFlow(app).collect { call = it; CallSound.applyVolume() } }
        scope.launch { menuMoveFlow(app).collect { menuMove = it } }
        scope.launch { focusMoveFlow(app).collect { focusMove = it } }
    }

    suspend fun setCall(context: Context, value: Float) {
        val next = clamp(value)
        context.launcherDataStore.edit { it[callKey] = next }
        call = next
        CallSound.applyVolume()
    }

    suspend fun setMenuMove(context: Context, value: Float) {
        val next = clamp(value)
        context.launcherDataStore.edit { it[menuMoveKey] = next }
        menuMove = next
    }

    suspend fun setFocusMove(context: Context, value: Float) {
        val next = clamp(value)
        context.launcherDataStore.edit { it[focusMoveKey] = next }
        focusMove = next
    }
}
