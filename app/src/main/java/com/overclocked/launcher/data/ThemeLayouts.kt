package com.overclocked.launcher.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

enum class ThemeLayoutMode(val label: String) {
    WIDGET_ONLY("Widget-only"),
    FULL("Full layout"),
}

/**
 * Per-theme layout persistence and the opt-in full layout switch.
 * Widget-only is the default for every theme, including Cyberpunk and Y2K Aero.
 * Each theme (and each layout option) keeps its own saved home arrangement.
 */
object ThemeLayoutStore {
    private const val PREFS = "rift_theme_layouts"
    private const val KEY_MODES = "layout_modes"
    private const val KEY_LAYOUTS = "saved_layouts"
    private const val KEY_ACTIVE = "active_key"

    private val _modes = MutableStateFlow<Map<String, ThemeLayoutMode>>(emptyMap())
    val modes: StateFlow<Map<String, ThemeLayoutMode>> = _modes.asStateFlow()
    @Volatile private var loaded = false
    @Volatile var repository: LauncherRepository? = null

    fun init(context: Context) {
        if (loaded) return
        loaded = true
        val sp = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _modes.value = readModes(sp.getString(KEY_MODES, "{}") ?: "{}")
    }

    fun layoutMode(pack: RiftThemePack): ThemeLayoutMode {
        val base = pack.baseId.ifBlank { pack.id }
        if (base != "cyber" && base != "aero") return ThemeLayoutMode.WIDGET_ONLY
        return _modes.value[base] ?: ThemeLayoutMode.WIDGET_ONLY
    }

    fun usesFullLayout(pack: RiftThemePack = RiftThemeStore.displayed()): Boolean =
        layoutMode(pack) == ThemeLayoutMode.FULL && (pack.baseId == "cyber" || pack.baseId == "aero" || pack.id == "cyber" || pack.id == "aero")

    fun layoutKey(pack: RiftThemePack): String {
        val id = if (pack.builtIn) pack.id else pack.id
        val mode = layoutMode(pack)
        return if (mode == ThemeLayoutMode.FULL) "$id:full" else "$id:widget"
    }

    fun setLayoutMode(context: Context, themeId: String, mode: ThemeLayoutMode) {
        init(context)
        if (themeId != "cyber" && themeId != "aero") return
        val next = _modes.value + (themeId to mode)
        _modes.value = next
        persistModes(context, next)
    }

    suspend fun switchTo(context: Context, pack: RiftThemePack) {
        init(context)
        val repo = repository ?: return
        val sp = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val previousKey = sp.getString(KEY_ACTIVE, "glass:widget") ?: "glass:widget"
        val current = repo.captureHomeLayout()
        writeLayout(context, previousKey, current)
        val nextKey = layoutKey(pack)
        val saved = readLayout(context, nextKey)
        if (saved != null) {
            repo.restoreHomeLayout(saved.first, saved.second, saved.third)
        } else if (layoutMode(pack) == ThemeLayoutMode.WIDGET_ONLY) {
            val glass = readLayout(context, "glass:widget") ?: current
            repo.restoreHomeLayout(glass.first, glass.second, glass.third)
            writeLayout(context, nextKey, glass)
        } else {
            writeLayout(context, nextKey, current)
        }
        sp.edit().putString(KEY_ACTIVE, nextKey).apply()
        RiftThemeStore.apply(context, pack)
    }

    suspend fun persistActive(context: Context) {
        init(context)
        val repo = repository ?: return
        val pack = RiftThemeStore.active.value
        writeLayout(context, layoutKey(pack), repo.captureHomeLayout())
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_ACTIVE, layoutKey(pack)).apply()
    }

    suspend fun applyLayoutMode(context: Context, themeId: String, mode: ThemeLayoutMode) {
        init(context)
        val active = RiftThemeStore.active.value
        persistActive(context)
        setLayoutMode(context, themeId, mode)
        if (active.baseId == themeId || active.id == themeId) {
            switchTo(context, active)
        }
    }

    private fun persistModes(context: Context, modes: Map<String, ThemeLayoutMode>) {
        val o = JSONObject()
        modes.forEach { (k, v) -> o.put(k, v.name) }
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_MODES, o.toString()).apply()
    }

    private fun readModes(raw: String): Map<String, ThemeLayoutMode> = runCatching {
        val o = JSONObject(raw)
        o.keys().asSequence().mapNotNull { key ->
            val mode = runCatching { ThemeLayoutMode.valueOf(o.getString(key)) }.getOrNull() ?: return@mapNotNull null
            key to mode
        }.toMap()
    }.getOrDefault(emptyMap())

    private fun writeLayout(context: Context, key: String, snap: Triple<String, String, String>) {
        val sp = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val all = JSONObject(sp.getString(KEY_LAYOUTS, "{}") ?: "{}")
        all.put(
            key,
            JSONObject()
                .put("widgets", snap.first)
                .put("pages", snap.second)
                .put("mode", snap.third),
        )
        sp.edit().putString(KEY_LAYOUTS, all.toString()).apply()
    }

    private fun readLayout(context: Context, key: String): Triple<String, String, String>? = runCatching {
        val sp = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val all = JSONObject(sp.getString(KEY_LAYOUTS, "{}") ?: "{}")
        if (!all.has(key)) return null
        val o = all.getJSONObject(key)
        Triple(o.optString("widgets", "[]"), o.optString("pages", ""), o.optString("mode", HomeLayoutMode.SCROLL_DOWN.name))
    }.getOrNull()
}

fun RiftThemePack.themeBaseId(): String = if (builtIn) id else baseId.ifBlank { id }
