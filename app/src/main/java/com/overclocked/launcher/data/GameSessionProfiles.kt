package com.overclocked.launcher.data

import android.content.Context
import com.overclocked.launcher.controlcenter.CcRepository
import com.overclocked.launcher.controlcenter.MetricsOverlayService
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Per-game overlay and metrics choices. Drive mode and fan mode stay in
 * the existing [LauncherRepository.gameDriveModes] / gameFanModes path.
 */
@Serializable
data class GameOverlayProfile(
    val overlayOn: Boolean? = null,
    val overlayMetrics: List<String>? = null,
)

object GameSessionProfiles {
    private const val PREFS = "rift_game_overlay_profiles"
    private const val KEY = "profiles_json"
    private const val RESTORE = "restore_json"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun profiles(context: Context): Map<String, GameOverlayProfile> {
        val raw = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, "{}") ?: "{}"
        return runCatching { json.decodeFromString<Map<String, GameOverlayProfile>>(raw) }.getOrDefault(emptyMap())
    }

    fun profile(context: Context, gameId: String): GameOverlayProfile? = profiles(context)[gameId]

    fun set(context: Context, gameId: String, profile: GameOverlayProfile?) {
        val next = profiles(context).toMutableMap()
        if (profile == null || (profile.overlayOn == null && profile.overlayMetrics == null)) next.remove(gameId)
        else next[gameId] = profile
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, json.encodeToString(next)).apply()
    }

    suspend fun applyOnLaunch(context: Context, gameId: String) {
        val profile = profile(context, gameId) ?: return
        val repo = CcRepository(context)
        val current = repo.config.first()
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(RESTORE, json.encodeToString(GameOverlayProfile(current.overlayOn, current.overlayMetrics)))
            .apply()
        repo.update { cfg ->
            cfg.copy(
                overlayOn = profile.overlayOn ?: cfg.overlayOn,
                overlayMetrics = profile.overlayMetrics ?: cfg.overlayMetrics,
            )
        }
        MetricsOverlayService.sync(context, profile.overlayOn ?: current.overlayOn)
    }

    suspend fun restoreOnReturn(context: Context) {
        val sp = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = sp.getString(RESTORE, null) ?: return
        val previous = runCatching { json.decodeFromString<GameOverlayProfile>(raw) }.getOrNull() ?: return
        val repo = CcRepository(context)
        repo.update { cfg ->
            cfg.copy(
                overlayOn = previous.overlayOn ?: cfg.overlayOn,
                overlayMetrics = previous.overlayMetrics ?: cfg.overlayMetrics,
            )
        }
        MetricsOverlayService.sync(context, previous.overlayOn ?: false)
        sp.edit().remove(RESTORE).apply()
    }

    fun exportJson(context: Context): String =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "{}") ?: "{}"

    fun importJson(context: Context, raw: String) {
        runCatching { json.decodeFromString<Map<String, GameOverlayProfile>>(raw) }.getOrNull() ?: return
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, raw).apply()
    }
}
