package com.overclocked.launcher.ui.dual

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.overclocked.launcher.data.DiscordSocial
import com.overclocked.launcher.data.DualBottomMode
import com.overclocked.launcher.data.DualScreenPrefs
import com.overclocked.launcher.data.Ochq
import com.overclocked.launcher.data.RiftThemeLive
import com.overclocked.launcher.ui.components.SocialPanel
import com.overclocked.launcher.ui.components.SocialTab
import com.overclocked.launcher.ui.theme.LocalAccentColor

/**
 * Dual-screen Social hub. Same Nexus / Steam / Discord shell as the
 * L2 panel, laid out to the secondary display.
 */
@Composable
fun DualSocialPanel() {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    var tab by remember { mutableStateOf(SocialTab.OCHQ) }
    val pack = RiftThemeLive.pack
    LaunchedEffect(Unit) {
        Ochq.init(context)
        DiscordSocial.init(context)
        DiscordSocial.ensureDiscordReady()
        DiscordSocial.refreshFriends()
    }
    val dm = context.resources.displayMetrics
    val density = Density(maxOf(dm.widthPixels, dm.heightPixels) / 1920f, 1f)
    Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(pack.bg))) {
        androidx.compose.runtime.CompositionLocalProvider(LocalDensity provides density) {
            SocialPanel(
                accent = accent,
                tab = tab,
                onTabSelected = { tab = it },
                onClose = { DualScreenPrefs.setBottomMode(context, DualBottomMode.CONTROL) },
                visible = true,
                embedded = true,
                onOpenSettings = {
                    context.startActivity(
                        android.content.Intent(context, com.overclocked.launcher.MainActivity::class.java)
                            .putExtra(com.overclocked.launcher.MainActivity.EXTRA_OPEN_ACCOUNTS, true)
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP),
                    )
                },
                onOpenGamerCard = {
                    com.overclocked.launcher.controlcenter.CcPanelState.gamerCardOpen = true
                },
                onLaunchSteamGame = { appId ->
                    runCatching {
                        context.startActivity(
                            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("steam://run/$appId"))
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                },
            )
        }
    }
}
