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
        activeSession: PlaySession? = null,
        activeState: RunningState = RunningState.UNKNOWN,
    ): GameEntry? {
        val byId = games.associateBy { it.id }
        fun entryFor(key: String): GameEntry? = when {
            key.startsWith("game:") -> byId[key.removePrefix("game:")]
            key.startsWith("app:") -> apps.firstOrNull { it.packageName == key.removePrefix("app:") }?.let {
                GameEntry(id = "app:${it.packageName}", title = it.label, system = GameSystem.PC, emulatorOptions = emptyList())
            }
            else -> null
        }
        // Rift Resume: a tracked session that is not proven DEAD is
        // the game Jump back in must offer. Its playtime stamp is
        // only written when the session folds, so ranking by
        // stamps alone ranked a still-running game behind the
        // previous (already folded) one — the widget showed the
        // wrong game while the grid's cracks were right. UNKNOWN
        // still wins: death unproven keeps the last known live
        // game, matching how the cracks paint. A session whose
        // game left the library falls through to the ranking.
        if (activeSession != null && activeState != RunningState.DEAD) {
            entryFor(activeSession.targetKey)?.let { return it }
        }
        val times = HashMap<String, Long>()
        playtime.forEach { (k, v) -> if (v.lastPlayedEpochMs > 0) times[k] = v.lastPlayedEpochMs }
        appLastUsed.forEach { (pkg, t) -> val k = "app:$pkg"; if (t > (times[k] ?: 0L)) times[k] = t }
        return times.entries.sortedByDescending { it.value }.firstNotNullOfOrNull { (k, _) -> entryFor(k) }
    }
}
