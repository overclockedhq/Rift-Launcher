package com.overclocked.launcher.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 0.6.0 dual screen (AYN Thor and other two-display handhelds).
 * The Settings > System > Displays toggle, persisted locally.
 * Off by default, so single-screen devices behave exactly as before.
 */
object DualScreenPrefs {
    private const val PREFS = "rift_dual_screen"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_SWAPPED = "swapped"
    private const val KEY_PREVIEW = "single_preview"
    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()
    private val _swapped = MutableStateFlow(false)
    /** Swap screens: map / hero art on the bottom display, lists on top. Off by default. */
    val swapped: StateFlow<Boolean> = _swapped.asStateFlow()
    private val _preview = MutableStateFlow(false)
    /** Testing aid: simulate the dual-screen split on a single-screen device. Off by default. */
    val preview: StateFlow<Boolean> = _preview.asStateFlow()
    private val _previewBottom = MutableStateFlow(false)
    /** Preview: false shows the simulated top view, true the simulated bottom view. */
    val previewBottom: StateFlow<Boolean> = _previewBottom.asStateFlow()
    @Volatile private var loaded = false

    fun init(context: Context) {
        if (loaded) return
        loaded = true
        _enabled.value = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, false)
        _swapped.value = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_SWAPPED, false)
        _preview.value = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_PREVIEW, false)
    }

    fun setSwapped(context: Context, on: Boolean) {
        init(context)
        _swapped.value = on
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SWAPPED, on).apply()
    }

    fun setPreview(context: Context, on: Boolean) {
        init(context)
        _preview.value = on
        _previewBottom.value = false
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_PREVIEW, on).apply()
    }

    /** Preview: flip between the simulated top and bottom views. */
    fun flipPreview() { _previewBottom.value = !_previewBottom.value }

    fun set(context: Context, on: Boolean) {
        loaded = true
        _enabled.value = on
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, on).apply()
    }
}

/** What the bottom screen is showing. */
sealed interface DualScene {
    data object Idle : DualScene
    /** One game's RetroAchievements set: hero on top, list on the bottom. */
    data class Achievements(
        val gameTitle: String,
        val progress: RetroAchievements.RaGameProgress,
        val heroArtPath: String?,
        val boxArtPath: String?,
    ) : DualScene
    /** The Milestone Map on top, reward / chase / tier list on the bottom. */
    data class MilestonesScene(val states: List<Milestones.State>) : DualScene
}

/** Shared state between the top (main) display and the bottom Presentation. */
object DualScreenBus {
    private val _active = MutableStateFlow(false)
    /** True only while the bottom-screen Presentation is showing. */
    val active: StateFlow<Boolean> = _active.asStateFlow()
    private val _scene = MutableStateFlow<DualScene>(DualScene.Idle)
    val scene: StateFlow<DualScene> = _scene.asStateFlow()

    fun setActive(on: Boolean) { _active.value = on }
    private val _simulating = MutableStateFlow(false)
    /** True while the single-screen preview stands in for a real second display. */
    val simulating: StateFlow<Boolean> = _simulating.asStateFlow()
    fun setSimulating(on: Boolean) { _simulating.value = on }
    fun show(scene: DualScene) { _scene.value = scene }
    /** Clears [scene] only if it is still the one on screen. */
    fun clear(scene: DualScene) { if (_scene.value == scene) _scene.value = DualScene.Idle }
    fun clearIf(predicate: (DualScene) -> Boolean) { if (predicate(_scene.value)) _scene.value = DualScene.Idle }
}
