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
    ): GameEntry? = resolveRanked(playtime, games, apps, appLastUsed, activeSession, activeState).firstOrNull()

    /**
     * The ranked most-recent list behind [resolve]: the tracked
     * session first while it is not proven DEAD (#153), then every
     * other game by recency. Slot 1 is exactly what [resolve]
     * returns — the Jump back in hero's "Also recent" rail reads
     * slots 2..5 of this list, so hero and rail can never disagree
     * about the order. Unresolvable keys (a game that left the
     * library) are skipped, and each game appears once.
     */
    fun resolveRanked(
        playtime: Map<String, PlaytimeEntry>,
        games: List<GameEntry>,
        apps: List<InstalledApp>,
        appLastUsed: Map<String, Long> = emptyMap(),
        activeSession: PlaySession? = null,
        activeState: RunningState = RunningState.UNKNOWN,
    ): List<GameEntry> {
        val byId = games.associateBy { it.id }
        fun entryFor(key: String): GameEntry? = when {
            key.startsWith("game:") -> byId[key.removePrefix("game:")]
            key.startsWith("app:") -> apps.firstOrNull { it.packageName == key.removePrefix("app:") }?.let {
                GameEntry(id = "app:${it.packageName}", title = it.label, system = GameSystem.PC, emulatorOptions = emptyList())
            }
            else -> null
        }
        val ranked = ArrayList<GameEntry>()
        val seen = HashSet<String>()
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
            entryFor(activeSession.targetKey)?.let {
                ranked += it
                seen += it.id
            }
        }
        val times = HashMap<String, Long>()
        playtime.forEach { (k, v) -> if (v.lastPlayedEpochMs > 0) times[k] = v.lastPlayedEpochMs }
        appLastUsed.forEach { (pkg, t) -> val k = "app:$pkg"; if (t > (times[k] ?: 0L)) times[k] = t }
        times.entries.sortedByDescending { it.value }.forEach { (k, _) ->
            entryFor(k)?.let { if (seen.add(it.id)) ranked += it }
        }
        return ranked
    }
}
