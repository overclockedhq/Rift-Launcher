package com.overclocked.launcher.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.data.BatteryDisplayMode
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.InstalledApp
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.data.RiftThemePack
import com.overclocked.launcher.ui.components.ThemeLauncherChrome
import com.overclocked.launcher.ui.components.ThemeStatusOverlay
import com.overclocked.launcher.ui.components.batteryPercent
import com.overclocked.launcher.ui.theme.themeBaseId

data class V2ChromeArgs(
    val theme: RiftThemePack,
    val fullLayout: Boolean,
    val showShell: Boolean,
    val pane: FullLayoutPane,
    val games: List<GameEntry>,
    val playtime: Map<String, PlaytimeEntry>,
    val gameArtwork: Map<String, String>,
    val jumpBackInGame: GameEntry?,
    val jumpBackInRanked: List<GameEntry>,
    val favoriteCount: Int,
    val clock24Hour: Boolean,
    val apps: List<InstalledApp>,
    val userName: String,
    val homeScreen: Boolean,
    val libraryScreen: Boolean,
    val settingsScreen: Boolean,
    val coverDetailOpen: Boolean,
    val batteryDisplay: BatteryDisplayMode,
    val dualHideTopStatus: Boolean,
    val chromeVisible: Boolean,
    val onPane: (FullLayoutPane) -> Unit,
    val onLaunchGame: (GameEntry) -> Unit,
    val onOpenGameDetails: (GameEntry) -> Unit,
    val onOpenConsole: (GameSystem) -> Unit,
    val onLaunchApp: (InstalledApp) -> Unit,
    val onOpenSettingsSection: () -> Unit,
    val onOpenQuickSettings: () -> Unit,
    val onLongPressGreeting: () -> Unit,
)

@Composable
fun LauncherV2Chrome(args: V2ChromeArgs) {
    LauncherV2Chrome(
        theme = args.theme,
        fullLayout = args.fullLayout,
        showShell = args.showShell,
        pane = args.pane,
        games = args.games,
        playtime = args.playtime,
        gameArtwork = args.gameArtwork,
        jumpBackInGame = args.jumpBackInGame,
        jumpBackInRanked = args.jumpBackInRanked,
        favoriteCount = args.favoriteCount,
        clock24Hour = args.clock24Hour,
        apps = args.apps,
        userName = args.userName,
        homeScreen = args.homeScreen,
        libraryScreen = args.libraryScreen,
        settingsScreen = args.settingsScreen,
        coverDetailOpen = args.coverDetailOpen,
        batteryDisplay = args.batteryDisplay,
        dualHideTopStatus = args.dualHideTopStatus,
        chromeVisible = args.chromeVisible,
        onPane = args.onPane,
        onLaunchGame = args.onLaunchGame,
        onOpenGameDetails = args.onOpenGameDetails,
        onOpenConsole = args.onOpenConsole,
        onLaunchApp = args.onLaunchApp,
        onOpenSettingsSection = args.onOpenSettingsSection,
        onOpenQuickSettings = args.onOpenQuickSettings,
        onLongPressGreeting = args.onLongPressGreeting,
    )
}

@Composable
fun LauncherV2Chrome(
    theme: RiftThemePack,
    fullLayout: Boolean,
    showShell: Boolean,
    pane: FullLayoutPane,
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    jumpBackInGame: GameEntry?,
    jumpBackInRanked: List<GameEntry>,
    favoriteCount: Int,
    clock24Hour: Boolean,
    apps: List<InstalledApp>,
    userName: String,
    homeScreen: Boolean,
    libraryScreen: Boolean,
    settingsScreen: Boolean,
    coverDetailOpen: Boolean,
    batteryDisplay: BatteryDisplayMode,
    dualHideTopStatus: Boolean,
    chromeVisible: Boolean,
    onPane: (FullLayoutPane) -> Unit,
    onLaunchGame: (GameEntry) -> Unit,
    onOpenGameDetails: (GameEntry) -> Unit,
    onOpenConsole: (GameSystem) -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onOpenSettingsSection: () -> Unit,
    onOpenQuickSettings: () -> Unit,
    onLongPressGreeting: () -> Unit,
    settingsHost: (@androidx.compose.runtime.Composable (String) -> Unit)? = null,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val chromeInsets = com.overclocked.launcher.ui.theme.themeChromeInsets(
        pack = theme,
        showStatus = !dualHideTopStatus,
        fullLayout = fullLayout,
    )
    Box(Modifier.fillMaxSize()) {
    if (showShell) {
        CompactFullLayout(
            cyber = theme.baseId == "cyber" || theme.id == "cyber",
            games = games,
            playtime = playtime,
            gameArtwork = gameArtwork,
            jumpBackInGame = jumpBackInGame,
            jumpBackInRanked = jumpBackInRanked,
            favoriteCount = favoriteCount,
            clock24Hour = clock24Hour,
            apps = apps,
            pane = pane,
            themeLabel = theme.name,
            onPane = onPane,
            onLaunchGame = onLaunchGame,
            onOpenGameDetails = onOpenGameDetails,
            onOpenConsole = onOpenConsole,
            onLaunchApp = onLaunchApp,
            onOpenSettingsSection = { onOpenSettingsSection() },
            onOpenQuickSettings = onOpenQuickSettings,
            settingsHost = settingsHost,
            modifier = Modifier.fillMaxSize().padding(
                start = chromeInsets.start,
                end = chromeInsets.end,
                bottom = chromeInsets.bottom,
            ),
        )
    }
    val greeting = if (homeScreen) {
        val hour = java.time.LocalTime.now().hour
        val part = when {
            hour < 12 -> "Good morning"
            hour < 18 -> "Good afternoon"
            else -> "Good evening"
        }
        if (userName.isBlank()) part else "$part, $userName"
    } else null
    if (chromeVisible) ThemeLauncherChrome(
        greeting = greeting,
        greetingSubline = if (homeScreen) {
            java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("EEEE, MMM d"))
        } else null,
        userName = userName,
        use24Hour = clock24Hour,
        batteryDisplay = batteryDisplay,
        batteryPercent = batteryPercent(context),
        onLongPressGreeting = onLongPressGreeting,
        scrim = !settingsScreen && !(libraryScreen && !coverDetailOpen),
        title = null,
        subtitle = null,
        showStatusPill = !dualHideTopStatus,
        titleVisible = !coverDetailOpen,
        fullLayout = fullLayout,
        modifier = Modifier.align(Alignment.TopCenter),
    )
    val overlayNav = theme.slots.nav
    val showRightSidebar = chromeVisible && !dualHideTopStatus && com.overclocked.launcher.ui.theme.themeUsesRightSidebar(theme)
    val showBottomStatus = chromeVisible && !fullLayout && !dualHideTopStatus && com.overclocked.launcher.ui.theme.themeUsesBottomStatus(theme)
    if (showRightSidebar || showBottomStatus) {
        ThemeStatusOverlay(
            use24Hour = clock24Hour,
            batteryPercent = batteryPercent(context),
            showStatus = !dualHideTopStatus,
            fullLayout = fullLayout && !showRightSidebar,
            nav = overlayNav,
            modifier = Modifier.align(
                when {
                    showRightSidebar -> Alignment.CenterEnd
                    overlayNav == com.overclocked.launcher.data.ThemeNavStyle.ICON_RIBBON -> Alignment.BottomStart
                    else -> Alignment.BottomCenter
                }
            ).padding(
                start = if (overlayNav == com.overclocked.launcher.data.ThemeNavStyle.ICON_RIBBON) 16.dp else 0.dp,
                bottom = if (!showRightSidebar) 18.dp else 0.dp,
            ),
        )
    }
    }
}
