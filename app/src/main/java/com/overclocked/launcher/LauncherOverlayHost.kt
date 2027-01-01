package com.overclocked.launcher

import android.app.Service
import android.content.Context
import android.graphics.PixelFormat
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.overclocked.launcher.controlcenter.CcControllerType
import com.overclocked.launcher.controlcenter.LocalCcControllerType
import com.overclocked.launcher.controlcenter.OverlayHost
import com.overclocked.launcher.controlcenter.OverlayRadioState
import com.overclocked.launcher.data.AppUpdate
import com.overclocked.launcher.data.BatteryDisplayMode
import com.overclocked.launcher.data.ControllerType
import com.overclocked.launcher.data.LauncherRepository
import com.overclocked.launcher.data.MilestoneTracker
import com.overclocked.launcher.data.Milestones
import com.overclocked.launcher.data.PlaySessions
import com.overclocked.launcher.data.RadioDisplay
import com.overclocked.launcher.data.RiftForeground
import com.overclocked.launcher.data.RiftRadio
import com.overclocked.launcher.data.RiftToastBus
import com.overclocked.launcher.data.RiftToastKind
import com.overclocked.launcher.data.RiftToastTarget
import com.overclocked.launcher.data.RiftThemeLive
import com.overclocked.launcher.data.UpdateAlerts
import com.overclocked.launcher.data.enqueueMilestoneToasts
import com.overclocked.launcher.ui.components.LocalControllerType
import com.overclocked.launcher.ui.components.RiftToastHost
import com.overclocked.launcher.ui.components.StatusBarContent
import com.overclocked.launcher.ui.theme.LocalRiftTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Launcher wiring for the shared overlay: accent, radio, toasts, and themed glyphs. */
class LauncherOverlayHost(context: Context) : OverlayHost {
    private val app = context.applicationContext
    private val repo = LauncherRepository(app)
    private val discordOverlay = LauncherDiscordOverlay(app)

    override val accentArgb: Flow<Int> = repo.accentArgb
    override val accentArgbOrNull: Flow<Int?> = repo.accentArgbOrNull
    override val tileOpacity: Flow<Float> = repo.tileOpacity
    override val solidTiles: Flow<Boolean> = repo.solidTiles
    override val controllerType: Flow<CcControllerType> = repo.controllerType.map { it.toCc() }
    override val uiScale: Flow<Float> = repo.uiScale.map { it / LauncherRepository.DEFAULT_UI_SCALE }
    override val reduceEffects: Flow<Boolean> = repo.reduceEffects
    override val glassTheme: Flow<Boolean> = kotlinx.coroutines.flow.flow {
        while (true) {
            emit(com.overclocked.launcher.ui.theme.isGlassTheme(RiftThemeLive.pack))
            kotlinx.coroutines.delay(400)
        }
    }
    override val sessionLabel: Flow<String?> = kotlinx.coroutines.flow.flow {
        while (true) {
            val session = runCatching { repo.activePlaySession() }.getOrNull()
            emit(
                session?.let {
                    val ms = com.overclocked.launcher.data.PlaySessions.wallClockMs(it, System.currentTimeMillis())
                    val mins = (ms / 60_000L).toInt().coerceAtLeast(0)
                    if (mins >= 60) "${mins / 60}h ${mins % 60}m" else "${mins}m"
                },
            )
            kotlinx.coroutines.delay(15_000)
        }
    }
    override suspend fun appGameOverrides(): Map<String, Boolean> = repo.appGameOverrides.first()
    override val radioAvailable: Boolean = true
    override val radioState: Flow<OverlayRadioState> = RiftRadio.state.map { st ->
        val ready = st as? RiftRadio.State.Ready
        OverlayRadioState(
            title = ready?.current?.let { RadioDisplay.title(it) },
            artist = ready?.current?.let { RadioDisplay.artist(it) },
            playing = ready?.playing == true,
        )
    }
    override fun radioProgress(): Float? {
        val pr = RiftRadio.progress() ?: return null
        return (pr.first.toFloat() / pr.second).coerceIn(0f, 1f)
    }
    override fun radioToggle() { RiftRadio.togglePlayPause() }
    override fun radioPrev() { RiftRadio.previous() }
    override fun radioNext() { RiftRadio.next() }
    override val hostsLauncherToasts: Boolean = true
    override val toastOverlayEnabled: Flow<Boolean> = repo.toastOverlayEnabled
    override fun launchActivityClass(): Class<*> = MainActivity::class.java
    override fun notificationIcon(): Int = R.drawable.ic_launcher_foreground
    override fun shouldDrawOverlay(context: Context): Boolean = true
    override val discordOverlayState = discordOverlay.state
    override fun discordToggleMute() { discordOverlay.toggleMute() }
    override fun discordToggleDeafen() { discordOverlay.toggleDeafen() }
    override fun discordLeave() { discordOverlay.leave() }
    override fun discordAnswer() { discordOverlay.answer() }
    override fun discordDecline() { discordOverlay.decline() }
    override fun discordCallFriendOnRift(userId: String) { discordOverlay.callOnRift(userId) }
    override fun discordCallFriendInDiscord(userId: String) { discordOverlay.callInDiscord(userId) }

    private var toastView: ComposeView? = null
    private var toastJobs: List<Job> = emptyList()
    private var toastService: Service? = null

    override fun attachToastHost(
        service: Service,
        scope: CoroutineScope,
        setToastOn: (Boolean) -> Unit,
        metricsOn: () -> Boolean,
    ) {
        toastService = service
        val launcherRepo = LauncherRepository(service.applicationContext)
        var toastOn = false
        val jobs = mutableListOf<Job>()
        jobs += scope.launch {
            launcherRepo.toastOverlayEnabled.collect { on ->
                toastOn = on
                setToastOn(on)
                if (!on) {
                    removeToastWindow()
                    if (!metricsOn()) service.stopSelf()
                }
            }
        }
        jobs += scope.launch {
            combine(RiftToastBus.queue, RiftForeground.isForeground) { queue, foreground ->
                queue.isNotEmpty() && !foreground
            }.collect { shouldShow ->
                if (shouldShow && toastOn) showToastWindow(service) else removeToastWindow()
            }
        }
        jobs += scope.launch {
            while (isActive) {
                delay(30_000)
                if (toastOn && !RiftForeground.isForeground.value) {
                    runCatching { milestoneTick(service, launcherRepo) }
                        .onFailure { Log.w(TAG, "milestone tick failed: ${it.message}") }
                }
            }
        }
        jobs += scope.launch {
            var lastAppCheckAt = 0L
            while (isActive) {
                delay(30L * 60L * 1000L)
                if (!toastOn || RiftForeground.isForeground.value) continue
                runCatching { UpdateAlerts.check(service.applicationContext) }
                    .onFailure { Log.w(TAG, "alerts poll failed: ${it.message}") }
                val now = System.currentTimeMillis()
                if (now - lastAppCheckAt >= 4L * 60L * 60L * 1000L) {
                    lastAppCheckAt = now
                    val result = runCatching {
                        AppUpdate.checkNowIfStale(service.applicationContext, launcherRepo)
                    }.getOrNull()
                    if (result != null && result.available && result.latestTag != null) {
                        RiftToastBus.enqueue(
                            kind = RiftToastKind.APP_UPDATE,
                            kicker = "RIFT UPDATE",
                            title = "Rift ${AppUpdate.displayTag(result.latestTag)} is out",
                            body = "Open Rift to download it",
                            target = RiftToastTarget.AppUpdate,
                            small = true,
                            dedupeKey = "app-update:${result.latestTag}",
                        )
                    }
                }
            }
        }
        toastJobs = jobs
    }

    override fun detachToastHost() {
        toastJobs.forEach { it.cancel() }
        toastJobs = emptyList()
        removeToastWindow()
        toastService = null
    }

    @Composable
    override fun ProvideChrome(controllerType: CcControllerType, content: @Composable () -> Unit) {
        val launcherType = controllerType.toLauncher()
        CompositionLocalProvider(
            LocalCcControllerType provides controllerType,
            LocalControllerType provides launcherType,
            LocalRiftTheme provides RiftThemeLive.pack,
        ) {
            content()
        }
    }

    @Composable
    override fun HintGlyph(letter: String, color: Color, size: Dp, fontSp: Float) {
        com.overclocked.launcher.ui.components.HintGlyph(letter, color, size, fontSp)
    }

    @Composable
    override fun StatusBar(accent: Color, modifier: Modifier) {
        val batteryDisplay by repo.batteryDisplay.collectAsState(
            initial = BatteryDisplayMode.ICON_AND_PERCENT
        )
        val clock24Hour by repo.clock24Hour.collectAsState(initial = false)
        StatusBarContent(
            use24Hour = clock24Hour,
            batteryDisplay = batteryDisplay,
            modifier = modifier,
            batteryAccent = accent,
            controlCenter = true,
        )
    }

    @Composable
    override fun GamerCardStrip(accent: Color, modifier: Modifier, compact: Boolean) {
        com.overclocked.launcher.ui.components.GamerCardStrip(
            accent = accent,
            modifier = modifier,
            compact = compact,
            inControlCenter = true,
            controlCenterStyle = true,
        )
    }

    @Composable
    override fun GamerCardHost(accent: Color) {
        com.overclocked.launcher.ui.components.GamerCardHost(accent)
    }

    @Composable
    override fun GamerCardPanel(accent: Color, onClose: () -> Unit) {
        com.overclocked.launcher.ui.components.GamerCardPanel(accent = accent, onClose = onClose)
    }

    private suspend fun milestoneTick(service: Service, launcherRepo: LauncherRepository) {
        val session = launcherRepo.activePlaySession() ?: return
        if (!session.targetKey.startsWith("game:")) return
        val gameId = session.targetKey.removePrefix("game:")
        val now = System.currentTimeMillis()
        val measured = session.packageName?.let { pkg ->
            PlaySessions.foregroundMs(
                launcherRepo.usageEvents(session.startedEpochMs - 60_000, now),
                pkg, session.startedEpochMs, now,
            )
        }
        val playedMs = measured ?: PlaySessions.wallClockMs(session, now)
        val elapsedMinutes = (playedMs / 60_000).toInt()
        val playtime = launcherRepo.playtime.first()
        val games = launcherRepo.scannedGames.first()
        val beaten = launcherRepo.beatenGameIds.first()
        val today = now / 86_400_000L
        val projected = Milestones.projectSession(playtime, gameId, elapsedMinutes, today)
        val projectedLedger = com.overclocked.launcher.data.DayLedgerMath.withSession(
            launcherRepo.dayLedger.first(), gameId, now, elapsedMinutes,
        )
        val states = Milestones.evaluate(
            Milestones.MilestoneInputs(
                playtime = projected,
                games = games,
                beatenIds = beaten,
                favoriteIds = launcherRepo.favoriteGameIds.first(),
                playlistCount = launcherRepo.playlists.first().size,
                metadata = launcherRepo.gameMetadata.first(),
                raAwardedCount = com.overclocked.launcher.data.RiftPoints.awardedCount.value,
                raLinked = com.overclocked.launcher.data.RetroAchievements.username.value != null,
                capturesCount = null,
                customArtGameIds = launcherRepo.customArtGameIds.first(),
                dayLedger = projectedLedger,
                eventFlags = launcherRepo.milestoneEventFlags.first(),
                comebackGameIds = launcherRepo.comebackGameIds.first(),
                seasonsPlayed = launcherRepo.milestoneSeasons.first(),
                windowMinutes = launcherRepo.milestoneWindowMinutes.first(),
                gameFirstSeenMs = launcherRepo.gameFirstSeen.first(),
                trackingStartMs = launcherRepo.milestoneTrackingStartMs.first(),
                earnedIds = MilestoneTracker.earnedIds(service.applicationContext),
            )
        )
        val newly = MilestoneTracker.record(service.applicationContext, states)
        if (newly.isNotEmpty()) {
            Log.i(TAG, "milestone tick: ${newly.map { it.def.id }} crossed mid-session")
            enqueueMilestoneToasts(newly)
        }
    }

    private fun showToastWindow(service: Service) {
        if (toastView != null) return
        if (!Settings.canDrawOverlays(service)) return
        val owner = service as? LifecycleOwner ?: return
        val saved = service as? SavedStateRegistryOwner ?: return
        val vms = service as? ViewModelStoreOwner ?: return
        val wm = service.getSystemService(WindowManager::class.java)
        val cv = ComposeView(service).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(saved)
            setViewTreeViewModelStoreOwner(vms)
            setContent {
                ProvideChrome(CcControllerType.XBOX_360) {
                    Box(Modifier.fillMaxSize()) {
                        RiftToastHost(
                            holdAppUpdate = false,
                            onOpen = {},
                            interactive = false,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 92.dp),
                        )
                    }
                }
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            title = "RiftToastOverlay"
        }
        val ok = runCatching { wm.addView(cv, params) }.isSuccess
        if (!ok) {
            Log.w(TAG, "could not add the toast overlay window")
            runCatching { cv.disposeComposition() }
            return
        }
        toastView = cv
    }

    private fun removeToastWindow() {
        val service = toastService ?: return
        toastView?.let { v -> runCatching { service.getSystemService(WindowManager::class.java).removeView(v) } }
        toastView?.let { runCatching { it.disposeComposition() } }
        toastView = null
    }

    companion object {
        private const val TAG = "MetricsOverlay"
    }
}

private fun ControllerType.toCc(): CcControllerType = when (this) {
    ControllerType.XBOX_360 -> CcControllerType.XBOX_360
    ControllerType.PLAYSTATION -> CcControllerType.PLAYSTATION
    ControllerType.NINTENDO -> CcControllerType.NINTENDO
}

private fun CcControllerType.toLauncher(): ControllerType = when (this) {
    CcControllerType.XBOX_360 -> ControllerType.XBOX_360
    CcControllerType.PLAYSTATION -> ControllerType.PLAYSTATION
    CcControllerType.NINTENDO -> ControllerType.NINTENDO
}
