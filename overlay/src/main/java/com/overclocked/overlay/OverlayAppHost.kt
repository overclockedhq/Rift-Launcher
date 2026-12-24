package com.overclocked.overlay

import android.app.Service
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.overclocked.launcher.controlcenter.CcControllerType
import com.overclocked.launcher.controlcenter.CcHintGlyph
import com.overclocked.launcher.controlcenter.CcStatusBar
import com.overclocked.launcher.controlcenter.DiscordAppCallMonitor
import com.overclocked.launcher.controlcenter.DiscordOverlayKind
import com.overclocked.launcher.controlcenter.DiscordOverlayState
import com.overclocked.launcher.controlcenter.LocalCcControllerType
import com.overclocked.launcher.controlcenter.OverlayHost
import com.overclocked.launcher.controlcenter.OverlayRadioState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class OverlayAppHost(context: Context) : OverlayHost {
    private val app = context.applicationContext
    private val prefs = OverlayPrefs(app)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override val accentArgb: Flow<Int> = prefs.accentArgb
    override val accentArgbOrNull: Flow<Int?> = prefs.accentArgb
    override val tileOpacity: Flow<Float> = flowOf(1f)
    override val solidTiles: Flow<Boolean> = flowOf(false)
    override val controllerType: Flow<CcControllerType> = flowOf(CcControllerType.XBOX_360)
    override suspend fun appGameOverrides(): Map<String, Boolean> = emptyMap()
    override val radioAvailable: Boolean = false
    override val radioState: Flow<OverlayRadioState> = flowOf(OverlayRadioState())
    override fun radioProgress(): Float? = null
    override fun radioToggle() {}
    override fun radioPrev() {}
    override fun radioNext() {}
    override val hostsLauncherToasts: Boolean = false
    override val toastOverlayEnabled: Flow<Boolean> = flowOf(false)
    override fun launchActivityClass(): Class<*> = OverlayMainActivity::class.java
    override fun notificationIcon(): Int = R.drawable.ic_launcher_foreground

    override fun shouldDrawOverlay(context: Context): Boolean = !launcherInstalled(context)

    override val discordOverlayState = DiscordAppCallMonitor.state.map { appCall ->
        if (!appCall.active) {
            DiscordOverlayState()
        } else {
            DiscordOverlayState(
                visible = true,
                kind = DiscordOverlayKind.DISCORD_APP,
                title = "Discord call",
                subtitle = appCall.title.ifBlank { appCall.text }.ifBlank { "Call in the Discord app" },
                connectedAtMs = appCall.connectedAtMs,
                speakingKnown = false,
                muted = appCall.muted,
                deafened = appCall.deafened,
                canMute = appCall.canMute,
                canDeafen = appCall.canDeafen,
                canLeave = appCall.canLeave,
                note = "This call is running in the Discord app. Mute, deafen, and leave use Discord's own call controls. Friends and Rift lobby calls need the Rift launcher.",
            )
        }
    }.stateIn(scope, SharingStarted.Eagerly, DiscordOverlayState())

    override fun discordToggleMute() { DiscordAppCallMonitor.mute() }
    override fun discordToggleDeafen() { DiscordAppCallMonitor.deafen() }
    override fun discordLeave() { DiscordAppCallMonitor.leave() }
    override fun discordCallFriendInDiscord(userId: String) { OverlayDiscordLinks.openFriend(app, userId) }

    override fun attachToastHost(
        service: Service,
        scope: CoroutineScope,
        setToastOn: (Boolean) -> Unit,
        metricsOn: () -> Boolean,
    ) {
        setToastOn(false)
    }

    @Composable
    override fun ProvideChrome(controllerType: CcControllerType, content: @Composable () -> Unit) {
        androidx.compose.runtime.CompositionLocalProvider(LocalCcControllerType provides controllerType) {
            content()
        }
    }

    @Composable
    override fun HintGlyph(letter: String, color: Color, size: Dp, fontSp: Float) {
        CcHintGlyph(letter, color, size, fontSp)
    }

    @Composable
    override fun StatusBar(accent: Color, modifier: Modifier) {
        CcStatusBar(accent, modifier)
    }

    companion object {
        fun launcherInstalled(context: Context): Boolean = runCatching {
            context.packageManager.getPackageInfo(OverlayPrefs.LAUNCHER_PACKAGE, 0)
            true
        }.getOrDefault(false)
    }
}
