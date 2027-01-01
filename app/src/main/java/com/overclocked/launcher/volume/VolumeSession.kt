package com.overclocked.launcher.volume

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal enum class VolumeDir { UP, DOWN, SELECT }

internal data class VolumeUiState(
    val visible: Boolean = false,
    val hiding: Boolean = false,
    val expanded: Boolean = false,
    val stream: VolumeStream = VolumeStream.MEDIA,
    val dir: VolumeDir = VolumeDir.UP,
    val levels: Map<VolumeStream, StreamLevel> = emptyMap(),
    val muteTick: Int = 0,
    val inputTick: Int = 0,
    val blurEnabled: Boolean = false,
)

/**
 * Shared overlay state for the accessibility window and the in-app fallback.
 * Volume keys always change the selected stream immediately. After the
 * overlay fully hides, the rocker returns to Media.
 */
internal object VolumeSession {
    fun dndEnabled(context: Context): Boolean {
        val nm = runCatching { context.getSystemService(android.app.NotificationManager::class.java) }.getOrNull() ?: return false
        return runCatching { nm.currentInterruptionFilter != android.app.NotificationManager.INTERRUPTION_FILTER_ALL }.getOrDefault(false)
    }

    fun toggleDnd(context: Context) {
        val nm = context.getSystemService(android.app.NotificationManager::class.java) ?: return
        if (!nm.isNotificationPolicyAccessGranted) {
            runCatching {
                context.startActivity(
                    android.content.Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            return
        }
        val next = if (dndEnabled(context)) {
            android.app.NotificationManager.INTERRUPTION_FILTER_ALL
        } else {
            android.app.NotificationManager.INTERRUPTION_FILTER_PRIORITY
        }
        runCatching { nm.setInterruptionFilter(next) }
        bumpInput()
    }

    private val main = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow(VolumeUiState())
    val state: StateFlow<VolumeUiState> = _state.asStateFlow()

    /** True only while the accessibility overlay window is actually attached. */
    private val _windowAttached = MutableStateFlow(false)
    val windowAttached: StateFlow<Boolean> = _windowAttached.asStateFlow()

    fun setWindowAttached(attached: Boolean) {
        _windowAttached.value = attached
    }

    @Volatile private var audio: VolumeAudio? = null
    @Volatile private var app: Context? = null
    @Volatile var host: Host = Host.NONE
        private set

    private val hideRunnable = Runnable { beginHide() }
    private val hiddenRunnable = Runnable { finishHide() }

    enum class Host { NONE, SERVICE, ACTIVITY }

    fun attach(context: Context, host: Host) {
        val ctx = context.applicationContext
        app = ctx
        if (audio == null) audio = VolumeAudio(ctx)
        this.host = host
        audio?.startObserving { main.post { refreshFromSystem(show = false) } }
        refreshFromSystem(show = false)
    }

    fun detach(host: Host) {
        if (this.host != host) return
        hideNow()
        audio?.stopObserving()
        this.host = Host.NONE
    }

    fun audioOrNull(): VolumeAudio? = audio

    fun reducedMotion(): Boolean {
        val ctx = app ?: return false
        val animator = Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        val transition = Settings.Global.getFloat(ctx.contentResolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1f)
        return animator == 0f || transition == 0f
    }

    fun shouldHandleKeys(context: Context): Boolean {
        if (!VolumePrefs.enabled(context)) return false
        val a = audio ?: VolumeAudio(context).also { audio = it }
        if (a.inCall() || a.locked()) return false
        return true
    }

    fun onVolumeKey(raise: Boolean) {
        val a = audio ?: return
        val stream = currentStream()
        val before = a.level(stream)
        val after = a.adjust(stream, raise)
        Log.i(VolumeAudio.TAG, "volume ${if (raise) "up" else "down"} ${stream.tabLabel} ${before.percent}% -> ${after.percent}%")
        publish(
            dir = if (raise) VolumeDir.UP else VolumeDir.DOWN,
            bumpMute = before.muted != after.muted,
        )
        show()
    }

    fun setPercent(percent: Int) {
        val a = audio ?: return
        val stream = currentStream()
        val before = a.level(stream)
        val after = a.setPercent(stream, percent)
        publish(
            dir = if (after.percent >= before.percent) VolumeDir.UP else VolumeDir.DOWN,
            bumpMute = before.muted != after.muted,
        )
        bumpInput()
        show()
    }

    fun toggleMute() {
        val a = audio ?: return
        val stream = currentStream()
        a.toggleMute(stream)
        publish(dir = VolumeDir.SELECT, bumpMute = true)
        show()
    }

    fun toggleExpanded(force: Boolean? = null) {
        _state.update { it.copy(expanded = force ?: !it.expanded, hiding = false, visible = true) }
        bumpInput()
        scheduleHide()
    }

    fun selectStream(stream: VolumeStream) {
        _state.update { it.copy(stream = stream, dir = VolumeDir.SELECT, hiding = false, visible = true) }
        bumpInput()
        scheduleHide()
    }

    fun cycleStream(delta: Int) {
        val order = VolumeStream.entries
        val i = order.indexOf(currentStream())
        val next = order[(i + delta + order.size) % order.size]
        if (!_state.value.expanded) toggleExpanded(true)
        selectStream(next)
    }

    fun show() {
        main.removeCallbacks(hideRunnable)
        main.removeCallbacks(hiddenRunnable)
        refreshFromSystem(show = true)
        _state.update {
            it.copy(
                visible = true,
                hiding = false,
                expanded = if (!it.visible) false else it.expanded,
            )
        }
        scheduleHide()
    }

    fun bumpInput() {
        _state.update { it.copy(inputTick = it.inputTick + 1) }
        if (_state.value.visible && !_state.value.hiding) scheduleHide()
    }

    fun beginHide() {
        if (!_state.value.visible) return
        _state.update { it.copy(hiding = true) }
        val delay = if (reducedMotion()) 1L else 220L
        main.removeCallbacks(hiddenRunnable)
        main.postDelayed(hiddenRunnable, delay)
    }

    fun hideNow() {
        main.removeCallbacks(hideRunnable)
        main.removeCallbacks(hiddenRunnable)
        finishHide()
    }

    fun setBlurEnabled(enabled: Boolean) {
        _state.update { it.copy(blurEnabled = enabled) }
    }

    private fun finishHide() {
        _state.update {
            VolumeUiState(
                levels = it.levels,
                blurEnabled = it.blurEnabled,
                stream = VolumeStream.MEDIA,
            )
        }
    }

    private fun scheduleHide() {
        main.removeCallbacks(hideRunnable)
        main.postAtTime(hideRunnable, SystemClock.uptimeMillis() + 2000L)
    }

    private fun currentStream(): VolumeStream =
        if (_state.value.visible) _state.value.stream else VolumeStream.MEDIA

    private fun refreshFromSystem(show: Boolean) {
        val a = audio ?: return
        val levels = VolumeStream.entries.associateWith { a.level(it) }
        _state.update { it.copy(levels = levels, visible = it.visible || show) }
    }

    private fun publish(dir: VolumeDir, bumpMute: Boolean) {
        val a = audio ?: return
        val levels = VolumeStream.entries.associateWith { a.level(it) }
        _state.update {
            it.copy(
                levels = levels,
                dir = dir,
                muteTick = if (bumpMute) it.muteTick + 1 else it.muteTick,
                inputTick = it.inputTick + 1,
            )
        }
    }
}
