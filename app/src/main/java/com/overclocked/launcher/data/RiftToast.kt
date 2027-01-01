package com.overclocked.launcher.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Rift's signature toast (0.5.6, Chris): ONE top-right toast —
 * the Edge Light design (Jan 1) — serving every event source Rift raises
 * in-app. This file is the queue and the event model; the Blade
 * First rendering lives in ui/components/RiftToast.kt.
 *
 * Seven sources, each with its own icon + accent in the blade's
 * diamond: Discord messages, RetroAchievements unlocks (fired by
 * the exit-refresh, badge art + Rift points), Milestones earned,
 * download complete, driver update available, emulator update
 * available, and app update available (a smaller heads-up; the
 * full-screen update prompt stays as-is). A opens the event's
 * target, B dismisses, and rapid-fire events queue without ever
 * overlapping.
 */
enum class RiftToastKind {
    DISCORD,
    RA_UNLOCK,
    MILESTONE,
    DOWNLOAD,
    DRIVER_UPDATE,
    EMULATOR_UPDATE,
    APP_UPDATE,
    /** Thor tester report copied (0.5.8): A opens Discord to paste it. */
    TESTER_REPORT,
    /** Rift Radio (0.5.9): track rated, new pack dropped, My Pack notices. */
    RADIO,
}

/** Where A (or a tap) takes the user for a toast. */
sealed interface RiftToastTarget {
    data class Discord(val friendId: String) : RiftToastTarget
    data class RaGame(val gameId: String) : RiftToastTarget
    data object Milestones : RiftToastTarget
    data object Downloads : RiftToastTarget
    /**
     * Blade-first download completion (Chris, Dec 16): A opens
     * the system installer for the finished emulator APK. The
     * Blade is the only prompt — completion never auto-opens the
     * installer, and ignoring the Blade leaves the install one
     * tap away in Downloads.
     */
    data class InstallApk(val taskId: String, val location: String) : RiftToastTarget
    /** Opens the Discord app (tester-report paste); no-op when absent. */
    data object DiscordApp : RiftToastTarget
    data object AppUpdate : RiftToastTarget
    data object None : RiftToastTarget
}

data class RiftToastEvent(
    val id: Long,
    val kind: RiftToastKind,
    /** Mono kicker line, e.g. "ACHIEVEMENT UNLOCKED". */
    val kicker: String,
    val title: String,
    val body: String,
    /** Rift points this event earned (RA unlocks, milestones). */
    val points: Int? = null,
    /** RA badge art URL for unlocks; the toast swaps in the achievement's own badge. */
    val badgeUrl: String? = null,
    val target: RiftToastTarget = RiftToastTarget.None,
    /** The app-update heads-up renders smaller than the rest. */
    val small: Boolean = false,
    /** Same-key events never queue twice (e.g. one driver tag). */
    val dedupeKey: String? = null,
)

/**
 * Whether Rift's own window is in the foreground (0.5.7). Set by
 * MainActivity on resume/pause; read by both toast renderers so
 * exactly one draws the queue head: the in-app host while Rift is
 * foreground, the system overlay (ToastOverlayService) everywhere
 * else — over games, browsers, video apps, anything. Defaults to
 * true so a cold start renders in-app until the first pause.
 */
object RiftForeground {
    private val _isForeground = MutableStateFlow(true)
    val isForeground: StateFlow<Boolean> = _isForeground.asStateFlow()

    fun set(foreground: Boolean) {
        _isForeground.value = foreground
    }
}

object RiftToastBus {

    private val _queue = MutableStateFlow<List<RiftToastEvent>>(emptyList())
    val queue: StateFlow<List<RiftToastEvent>> = _queue.asStateFlow()

    /**
     * The toast currently in its hold phase — the only window in
     * which A/B act on it. Set by the host as phases advance, so a
     * press during the seed/beat/extend (when the user is aiming at
     * the UI underneath) can never be stolen by a toast that has
     * not finished arriving.
     */
    private val _actionable = MutableStateFlow<RiftToastEvent?>(null)
    val actionable: StateFlow<RiftToastEvent?> = _actionable.asStateFlow()

    /** Host-facing: a B press / tap asked this toast to leave now. */
    private val _dismissRequestId = MutableStateFlow<Long?>(null)
    val dismissRequestId: StateFlow<Long?> = _dismissRequestId.asStateFlow()

    private var nextId = 1L

    @Synchronized
    fun enqueue(
        kind: RiftToastKind,
        kicker: String,
        title: String,
        body: String,
        points: Int? = null,
        badgeUrl: String? = null,
        target: RiftToastTarget = RiftToastTarget.None,
        small: Boolean = false,
        dedupeKey: String? = null,
    ): Long {
        if (dedupeKey != null && _queue.value.any { it.dedupeKey == dedupeKey }) {
            return _queue.value.first { it.dedupeKey == dedupeKey }.id
        }
        val event = RiftToastEvent(
            id = nextId++, kind = kind, kicker = kicker, title = title, body = body,
            points = points, badgeUrl = badgeUrl, target = target, small = small,
            dedupeKey = dedupeKey,
        )
        _queue.value = _queue.value + event
        return event.id
    }

    /** A/B/tap asked for this toast to collapse and leave. */
    fun requestDismiss(id: Long) {
        _dismissRequestId.value = id
    }

    /** Host-facing: the exit animation finished; drop the event. */
    @Synchronized
    fun remove(id: Long) {
        _queue.value = _queue.value.filterNot { it.id == id }
        if (_actionable.value?.id == id) _actionable.value = null
        if (_dismissRequestId.value == id) _dismissRequestId.value = null
    }

    /** Host-facing: phase bookkeeping for the A/B window. */
    fun setActionable(event: RiftToastEvent?) {
        _actionable.value = event
    }
}

/**
 * Fires the RA-unlock toast(s) for one refresh result (0.5.6):
 * only unlocks earned inside the recent window celebrate, so the
 * one-time retroactive award of a long history stays silent. One
 * unlock toasts on its own badge; a handful toast one by one; a
 * burst collapses into one summary so the queue never becomes a
 * parade. Points shown are the Rift points each unlock paid.
 */
fun enqueueRaUnlockToasts(
    gameId: String,
    gameTitle: String,
    newlyUnlocked: List<RetroAchievements.RaAchievement>,
    pointsAwarded: Int,
) {
    // Gate decisions land in logcat under RiftRaRefresh: a toast
    // that does not fire names the achievement, its earned date,
    // and the verdict instead of failing silently.
    val fresh = newlyUnlocked.filter { achievement ->
        // A just-pulled unlock with no earned date is still this session's
        // unlock. Dropping it made every in-game pop-up disappear.
        val recent = achievement.earnedDate.isNullOrBlank() || RetroAchievements.earnedRecently(achievement.earnedDate)
        android.util.Log.i(
            "RiftRaRefresh",
            "toast gate game=$gameId achievement=${achievement.id} earnedDate=${achievement.earnedDate} recent=$recent",
        )
        recent
    }
    if (fresh.isEmpty()) {
        if (newlyUnlocked.isNotEmpty()) {
            android.util.Log.i("RiftRaRefresh", "toast gate game=$gameId: ${newlyUnlocked.size} newly, none recent — no toast")
        }
        return
    }
    android.util.Log.i("RiftRaRefresh", "toast enqueue game=$gameId fresh=${fresh.size} points=$pointsAwarded")
    if (fresh.size > 3) {
        RiftToastBus.enqueue(
            kind = RiftToastKind.RA_UNLOCK,
            kicker = "ACHIEVEMENTS UNLOCKED",
            title = "${fresh.size} achievements unlocked",
            body = gameTitle,
            points = pointsAwarded.takeIf { it > 0 },
            badgeUrl = RetroAchievements.badgeUrl(fresh.first().badgeName, unlocked = true),
            target = RiftToastTarget.RaGame(gameId),
            dedupeKey = "ra:$gameId:${fresh.joinToString(",") { it.id.toString() }}",
        )
        return
    }
    for (achievement in fresh) {
        RiftToastBus.enqueue(
            kind = RiftToastKind.RA_UNLOCK,
            kicker = "ACHIEVEMENT UNLOCKED",
            title = achievement.title,
            body = gameTitle,
            points = Milestones.riftPointsForRa(achievement.points).takeIf { it > 0 },
            badgeUrl = RetroAchievements.badgeUrl(achievement.badgeName, unlocked = true),
            target = RiftToastTarget.RaGame(gameId),
            dedupeKey = "ra:$gameId:${achievement.id}",
        )
    }
}
