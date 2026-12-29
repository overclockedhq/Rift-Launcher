package com.overclocked.launcher.data

import android.content.Context
import kotlinx.coroutines.flow.first

/**
 * Live Gamer Card numbers, read only from stores Rift already keeps.
 * Missing links stay "Not linked". Counts that have never been earned
 * stay 0. Nothing here is estimated or filled in.
 */
object GamerCardStats {

    data class RecentGame(
        val id: String,
        val title: String,
        val coverPath: String?,
        val lastPlayedEpochMs: Long,
        val totalMinutes: Int,
        val platform: String = "",
    )

    data class Snapshot(
        val riftScore: Int = 0,
        val milestonesUnlocked: Int = 0,
        val gamesPlayed: Int = 0,
        val raLinked: Boolean = false,
        val raUsername: String? = null,
        val raPoints: Int? = null,
        val raHardcorePoints: Int = 0,
        val raUnlockedCount: Int = 0,
        val retroshelfLinked: Boolean = false,
        val totalPlayMinutes: Int = 0,
        val sessionCount: Int = 0,
        val recent: List<RecentGame> = emptyList(),
        val deviceLabel: String = "",
        val launcherUserName: String = "",
    )

    suspend fun load(context: Context): Snapshot = runCatching {
        loadOrThrow(context)
    }.getOrDefault(Snapshot())

    private suspend fun loadOrThrow(context: Context): Snapshot {
        val app = context.applicationContext
        GamerCardStore.init(app)
        RiftPoints.init(app)
        RetroAchievements.init(app)
        Retroshelf.init(app)

        val repo = LauncherRepository(app)
        val playtime = repo.playtime.first()
        val games = repo.scannedGames.first()
        val hidden = repo.hiddenGameIds.first()
        val artwork = repo.gameArtwork.first()
        val launcherUserName = repo.userName.first()
        val raUser = RetroAchievements.username.value
        val raLinked = !raUser.isNullOrBlank()
        val retroshelf = Retroshelf.state.value

        val visibleGames = games.filter { it.id !in hidden }
        val states = Milestones.evaluate(
            Milestones.MilestoneInputs(
                playtime = playtime,
                games = visibleGames,
                beatenIds = repo.beatenGameIds.first(),
                favoriteIds = repo.favoriteGameIds.first(),
                playlistCount = repo.playlists.first().size,
                metadata = repo.gameMetadata.first(),
                raAwardedCount = RiftPoints.awardedCount.value,
                raLinked = raLinked,
                capturesCount = null,
                customArtGameIds = repo.customArtGameIds.first(),
                dayLedger = repo.dayLedger.first(),
                eventFlags = repo.milestoneEventFlags.first(),
                comebackGameIds = repo.comebackGameIds.first(),
                seasonsPlayed = repo.milestoneSeasons.first(),
                windowMinutes = repo.milestoneWindowMinutes.first(),
                gameFirstSeenMs = repo.gameFirstSeen.first(),
                trackingStartMs = repo.milestoneTrackingStartMs.first(),
                earnedIds = MilestoneTracker.earnedIds(app),
            )
        )
        val riftScore = Milestones.riftPointsTotal(states, RiftPoints.raPoints.value)
        val played = playtime.entries.filter { (key, entry) ->
            key.startsWith("game:") && (entry.sessions > 0 || entry.lastPlayedEpochMs > 0L)
        }
        val gamesById = visibleGames.associateBy { it.id }
        val recent = played
            .mapNotNull { (key, entry) ->
                val id = key.removePrefix("game:")
                val game = gamesById[id] ?: return@mapNotNull null
                RecentGame(
                    id = id,
                    title = game.title,
                    coverPath = artwork[id],
                    lastPlayedEpochMs = entry.lastPlayedEpochMs,
                    totalMinutes = entry.totalMinutes,
                    platform = game.system.label,
                )
            }
            .sortedByDescending { it.lastPlayedEpochMs }
            .take(6)

        val raSummary = if (raLinked) {
            runCatching { RetroAchievements.userSummary(app) }.getOrNull()
        } else {
            null
        }

        return Snapshot(
            riftScore = riftScore,
            milestonesUnlocked = states.count { it.unlocked },
            gamesPlayed = played.size,
            raLinked = raLinked,
            raUsername = raUser,
            raPoints = raSummary?.totalPoints,
            raHardcorePoints = 0,
            raUnlockedCount = RiftPoints.awardedCount.value,
            retroshelfLinked = retroshelf.linked,
            totalPlayMinutes = playtime.values.sumOf { it.totalMinutes },
            sessionCount = playtime.values.sumOf { it.sessions },
            recent = recent,
            deviceLabel = DeviceInfo.snapshot(app).deviceName,
            launcherUserName = launcherUserName,
        )
    }

    fun formatPlaytime(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        val hours = safe / 60
        val mins = safe % 60
        return if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
    }
}
