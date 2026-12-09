package com.overclocked.launcher.data

/**
 * v0.4.0: the one "most recent game" rule, shared by the home Jump back in
 * widget and the lock screen: launcher sessions for ROM and Steam / PC games
 * ("game:<id>"), plus Android game apps ("app:<pkg>") from playtime or Usage
 * access. Pure, unit tested.
 */
object JumpBackIn {
    fun resolve(
        playtime: Map<String, PlaytimeEntry>,
        games: List<GameEntry>,
        apps: List<InstalledApp>,
        appLastUsed: Map<String, Long> = emptyMap(),
    ): GameEntry? {
        val times = HashMap<String, Long>()
        playtime.forEach { (k, v) -> if (v.lastPlayedEpochMs > 0) times[k] = v.lastPlayedEpochMs }
        appLastUsed.forEach { (pkg, t) -> val k = "app:$pkg"; if (t > (times[k] ?: 0L)) times[k] = t }
        val byId = games.associateBy { it.id }
        return times.entries.sortedByDescending { it.value }.firstNotNullOfOrNull { (k, _) ->
            when {
                k.startsWith("game:") -> byId[k.removePrefix("game:")]
                k.startsWith("app:") -> apps.firstOrNull { it.packageName == k.removePrefix("app:") }?.let {
                    GameEntry(id = "app:${it.packageName}", title = it.label, system = GameSystem.PC, emulatorOptions = emptyList())
                }
                else -> null
            }
        }
    }
}
