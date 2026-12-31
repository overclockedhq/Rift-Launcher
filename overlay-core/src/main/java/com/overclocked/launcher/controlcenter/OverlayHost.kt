package com.overclocked.launcher.controlcenter

import android.app.Service
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

/** Controller layouts the control center uses for button glyphs. */
enum class CcControllerType {
    XBOX_360,
    PLAYSTATION,
    NINTENDO,
}

data class OverlayRadioState(
    val title: String? = null,
    val artist: String? = null,
    val playing: Boolean = false,
)

/**
 * App-specific wiring for the shared overlay. The launcher and the
 * standalone overlay app each install one host at process start.
 */
interface OverlayHost {
    val accentArgb: Flow<Int>
    val accentArgbOrNull: Flow<Int?>
    val tileOpacity: Flow<Float>
    val solidTiles: Flow<Boolean>
    val controllerType: Flow<CcControllerType>
    /** Shown UI size as a multiplier (1 = 100%). Rest of Rift applies this on top of mockup scale. */
    val uiScale: Flow<Float> get() = flowOf(1f)
    /** Settings > Reduce effects, and the system reduced-motion preference when the host knows it. */
    val reduceEffects: Flow<Boolean> get() = flowOf(false)
    /** Glass theme uses Sally's Control Center refresh. Other themes keep the previous panel. */
    val glassTheme: Flow<Boolean> get() = flowOf(true)
    /** Live play-session length for the battery strip, or null when nothing is tracked. */
    val sessionLabel: Flow<String?> get() = flowOf(null)
    suspend fun appGameOverrides(): Map<String, Boolean>
    val radioAvailable: Boolean
    val radioState: Flow<OverlayRadioState>
    fun radioProgress(): Float?
    fun radioToggle()
    fun radioPrev()
    fun radioNext()
    val hostsLauncherToasts: Boolean
    val toastOverlayEnabled: Flow<Boolean>
    fun launchActivityClass(): Class<*>
    fun notificationIcon(): Int
    /** False when this process must not draw the overlay (standalone app stepping aside). */
    fun shouldDrawOverlay(context: Context): Boolean
    fun attachToastHost(service: Service, scope: CoroutineScope, setToastOn: (Boolean) -> Unit, metricsOn: () -> Boolean)
    fun detachToastHost() {}

    /** Live Discord call snapshot for the in-game overlay. Empty when no call is active. */
    val discordOverlayState: Flow<DiscordOverlayState>
        get() = flowOf(DiscordOverlayState())
    fun discordToggleMute() {}
    fun discordToggleDeafen() {}
    fun discordLeave() {}
    fun discordAnswer() {}
    fun discordDecline() {}
    fun discordCallFriendOnRift(userId: String) {}
    fun discordCallFriendInDiscord(userId: String) {}

    @Composable
    fun ProvideChrome(controllerType: CcControllerType, content: @Composable () -> Unit)

    @Composable
    fun HintGlyph(letter: String, color: Color, size: Dp, fontSp: Float)

    @Composable
    fun StatusBar(accent: Color, modifier: Modifier)

    /** Compact Gamer Card strip. Empty in the standalone overlay app. */
    @Composable
    fun GamerCardStrip(accent: Color, modifier: Modifier, compact: Boolean) {
    }

    /** Expanded Gamer Card host. Empty in the standalone overlay app. */
    @Composable
    fun GamerCardHost(accent: Color) {
    }

    /** In-panel Gamer Card for Control Center. Empty in the standalone overlay app. */
    @Composable
    fun GamerCardPanel(accent: Color, onClose: () -> Unit) {
    }
}

object OverlayRuntime {
    @Volatile
    private var installed: OverlayHost? = null

    fun install(host: OverlayHost) {
        installed = host
    }

    fun host(): OverlayHost = installed ?: DefaultOverlayHost

    fun host(context: Context): OverlayHost {
        installed?.let { return it }
        val fallback = DefaultOverlayHost
        installed = fallback
        return fallback
    }
}

/** Safe fallback so unit tests and first composition never crash. */
object DefaultOverlayHost : OverlayHost {
    override val accentArgb: Flow<Int> = flowOf(0xFFE05A4E.toInt())
    override val accentArgbOrNull: Flow<Int?> = flowOf(null)
    override val tileOpacity: Flow<Float> = flowOf(1f)
    override val solidTiles: Flow<Boolean> = flowOf(false)
    override val controllerType: Flow<CcControllerType> = flowOf(CcControllerType.XBOX_360)
    override suspend fun appGameOverrides(): Map<String, Boolean> = emptyMap()
    override val radioAvailable: Boolean = false
    override val radioState: Flow<OverlayRadioState> = MutableStateFlow(OverlayRadioState())
    override fun radioProgress(): Float? = null
    override fun radioToggle() {}
    override fun radioPrev() {}
    override fun radioNext() {}
    override val hostsLauncherToasts: Boolean = false
    override val toastOverlayEnabled: Flow<Boolean> = flowOf(false)
    override fun launchActivityClass(): Class<*> = ControlCenterActivity::class.java
    override fun notificationIcon(): Int = com.overclocked.overlaycore.R.drawable.ic_launcher_foreground
    override fun shouldDrawOverlay(context: Context): Boolean = true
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
}
