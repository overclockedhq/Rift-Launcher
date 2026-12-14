package com.overclocked.launcher.ui.screens

import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.focusable
import androidx.compose.foundation.background
import android.widget.Toast
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import com.overclocked.launcher.controlcenter.glow
import com.overclocked.launcher.ui.theme.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import com.overclocked.launcher.ui.components.AlertDialog
import com.overclocked.launcher.ui.components.StockWallpaperTile
import com.overclocked.launcher.data.StockWallpapers
import com.overclocked.launcher.ui.components.AnimatedGifView
import com.overclocked.launcher.ui.components.Dialog as HouseDialog
import com.overclocked.launcher.ui.components.HomeBackgroundLayer
import com.overclocked.launcher.ui.components.SteamQrSignIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.overclocked.launcher.clustertune.ClusterTune
import com.overclocked.launcher.data.BackgroundTarget
import com.overclocked.launcher.data.BatteryDisplayMode
import com.overclocked.launcher.data.BuiltInBackground
import com.overclocked.launcher.data.ConsoleLabelPosition
import com.overclocked.launcher.data.FocusOutlineStyle
import com.overclocked.launcher.data.isGame
import com.overclocked.launcher.data.LauncherDataFolder
import com.overclocked.launcher.data.MetadataAggregator
import com.overclocked.launcher.data.MetadataCredentials
import com.overclocked.launcher.data.ScreenScraperCreds
import com.overclocked.launcher.data.ControllerType
import com.overclocked.launcher.data.DiscordLinkState
import com.overclocked.launcher.data.DiscordSocial
import com.overclocked.launcher.data.RetroAchievements
import com.overclocked.launcher.data.DockAutoHide
import com.overclocked.launcher.data.DockPosition
import com.overclocked.launcher.data.HomeLayoutMode
import com.overclocked.launcher.data.DockSize
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.offeredOrNull
import com.overclocked.launcher.data.HomeBackground
import com.overclocked.launcher.data.HomeWidget
import com.overclocked.launcher.data.HomeWidgetType
import com.overclocked.launcher.data.LauncherRepository
import com.overclocked.launcher.data.QuickSettingsToggleDefaults
import com.overclocked.launcher.data.RomScanner
import com.overclocked.launcher.data.SteamGridDb
import com.overclocked.launcher.data.ShowroomDevice
import com.overclocked.launcher.data.StockWallpaper
import com.overclocked.launcher.data.stockWallpaperLabelFor
import com.overclocked.launcher.data.AppUpdate
import com.overclocked.launcher.data.DetectedGpu
import com.overclocked.launcher.data.DownloadsHub
import com.overclocked.launcher.data.UpdateAlerts
import com.overclocked.launcher.data.GitHubBudget
import com.overclocked.launcher.data.UpdateSchedule
import com.overclocked.launcher.data.DriverEntry
import com.overclocked.launcher.data.DriversCache
import com.overclocked.launcher.data.EmulatorCatalog
import com.overclocked.launcher.data.GpuChip
import com.overclocked.launcher.data.GpuDetect
import com.overclocked.launcher.ui.components.Kicker
import com.overclocked.launcher.ui.components.PillButton
import com.overclocked.launcher.ui.components.rememberArtworkBitmap
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.readableOn
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.content.pm.PackageManager
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.layout.ContentScale

/** Preset accent colors. White is included — the picker handles contrast. */
private val ACCENT_PRESETS = listOf(
    "Pink" to 0xFFC258A0.toInt(),
    "Cyan" to 0xFF35B5C7.toInt(),
    "Green" to 0xFF4CAF7D.toInt(),
    "Amber" to 0xFFE0B34C.toInt(),
    "Violet" to 0xFF8B6FE8.toInt(),
    "Red" to 0xFFE05C5C.toInt(),
    "White" to 0xFFF2F0F5.toInt(),
    "Slate" to 0xFF8A93A6.toInt()
)

/**
 * Settings, two-pane (v0.2.2 settings polish): the six categories live
 * in a left sidebar (icon + label, the selected one with a soft accent
 * glow) and the selected category's options fill the detail pane on
 * the right — the Cocoon FE layout, with our own Overclocked dark +
 * pink identity, not a copy. Each setting is a clean card row: small
 * icon, bold title, short muted description underneath, and its
 * control on the right — a segmented pill for either/or choices, a
 * dropdown for multi-choice, or a value that opens a dialog. No
 * setting was dropped in the redesign; the option set is exactly the
 * one from v0.2.1. No car-brand label anywhere in the UI.
 *
 * (v0.1.10, item 6): the flat ~50-option list was grouped into these
 * six categories. (v0.1.12: the home styles are widgets now, not a
 * setting.) Full screen is always on (v0.1.5, item 21), so the old
 * toggle is gone; the dock shortcut slot is gone too (item 2 — the
 * dock is exactly Home / Games / Apps / Settings).
 */
private enum class SettingsPage(
    val title: String,
    val subtitle: String,
    val icon: ImageVector
) {
    CUSTOMIZATION("Customization", "Device, colors, dock & layout", Icons.Filled.Settings),
    GAMES("Games & ROM folders", "ROM folders, platforms & per-console", Icons.Filled.PlayArrow),
    // B64: Downloads — every emulator Rift can launch into, from its
    // official source, plus the GPU drivers link-out. Its own
    // category so it is discoverable, right after Games.
    DOWNLOADS("Downloads", "Emulators & GPU drivers", Icons.Filled.ExitToApp),
    ARTWORK("Artwork & SteamGridDB", "API keys, metadata sources & game artwork", Icons.Filled.Star),
    // B65: was "Steam & Discord" — Chris went looking for his
    // RetroAchievements sign-in and could not find it, so the
    // section is "Accounts" now with all three services named in
    // the subtitle (and the RA row leads the page below).
    SOCIAL("Accounts", "Steam · Discord · RetroAchievements", Icons.Filled.Person),
    CONTROLS("Controls & panels", "Controller, quick settings & lock screen", Icons.Filled.Build),
    // v0.4.0 (31): every control center option, in one place.
    CONTROL_PANEL("Control Panel", "Control center, edge handle & visibility", Icons.Filled.Menu),
    DATA("Data & setup", "Data folder, permissions & setup", Icons.Filled.List),
    ABOUT("About", "Version & info", Icons.Filled.Info)
}

@Composable
fun SettingsScreen(
    // v0.1.12: the home-style params are gone — the styles are
    // widgets now, and the device visual picker below is unconditional.
    showroomDevice: ShowroomDevice,
    onShowroomDeviceSelected: (ShowroomDevice) -> Unit,
    userName: String,
    onUserNameChanged: (String) -> Unit,
    uiScale: Float,
    onUiScaleChanged: (Float) -> Unit,
    accentArgb: Int,
    onAccentChanged: (Int) -> Unit,
    dockSize: DockSize,
    onDockSizeSelected: (DockSize) -> Unit,
    dockPosition: DockPosition,
    onDockPositionSelected: (DockPosition) -> Unit,
    // 0.5.5 home pages: scroll down (original) / scroll right / pages.
    homeLayoutMode: HomeLayoutMode = HomeLayoutMode.SCROLL_DOWN,
    onHomeLayoutModeSelected: (HomeLayoutMode) -> Unit = {},
    // v0.2.0, item 9: labels under the dock icons, independent of
    // the dock size.
    dockShowLabels: Boolean = true,
    onDockShowLabelsChanged: (Boolean) -> Unit = {},
    // v0.2.0, item 8: how the battery shows in the status bar.
    batteryDisplay: BatteryDisplayMode = BatteryDisplayMode.ICON_AND_PERCENT,
    onBatteryDisplaySelected: (BatteryDisplayMode) -> Unit = {},
    dockAutoHide: DockAutoHide = DockAutoHide.OFF,
    onDockAutoHideSelected: (DockAutoHide) -> Unit = {},
    clock24Hour: Boolean = false,
    onClock24HourChanged: (Boolean) -> Unit = {},
    consoleDefaultEmulators: Map<String, String> = emptyMap(),
    onConsoleDefaultEmulatorSelected: (GameSystem, String) -> Unit = { _, _ -> },
    consoleDriveModes: Map<String, ClusterTune.DriveMode> = emptyMap(),
    onConsoleDriveModeSelected: (GameSystem, ClusterTune.DriveMode?) -> Unit = { _, _ -> },
    consoleArtwork: Map<String, String> = emptyMap(),
    onChangeConsoleArtwork: (GameSystem) -> Unit = {},
    onScrapeConsoleArtwork: (GameSystem) -> Unit = {},
    onRemoveConsoleArtwork: (GameSystem) -> Unit = {},
    gridColumns: Int,
    onGridColumnsSelected: (Int) -> Unit,
    // Console tile labels (v0.1.9, item 5) and per-system game
    // counts (v0.1.9, item 6).
    consoleLabelPosition: ConsoleLabelPosition = ConsoleLabelPosition.UNDERNEATH,
    onConsoleLabelPositionSelected: (ConsoleLabelPosition) -> Unit = {},
    // Game counts on console tiles (v0.1.10, item 7A): ONE global
    // switch — shown on every console tile or hidden on every one.
    // (The v0.1.9 per-system toggles are gone.)
    // v0.2.2 settings polish: kept as-is — bug 28 removes the
    // Games-tab total count, but this switch also drives the
    // per-folder counts on console tiles, so the parent decides
    // its fate; the polish does not drop it.
    showGameCounts: Boolean = true,
    onShowGameCountsChanged: (Boolean) -> Unit = {},
    homeBackground: HomeBackground,
    // B70: the lock screen's resolved background (override, or home
    // when unset) — shown in the active-wallpaper note.
    lockBackground: HomeBackground = HomeBackground(),
    onBuiltInBackgroundSelected: (BuiltInBackground) -> Unit,
    onPickBackgroundImage: () -> Unit,
    onRemoveCustomBackground: () -> Unit,
    onPickBackgroundGif: () -> Unit = {},
    onRemoveBackgroundGif: () -> Unit = {},
    // B69: a bundled stock live wallpaper (Bao Vu's art) was chosen
    // in the preview — the asset:// URI to save as the background.
    // B70: plus where it goes — both screens, home only, lock only.
    onStockBackgroundSelected: (String, BackgroundTarget) -> Unit = { _, _ -> },
    // Ordered toggle list (v0.1.8, item 16): the panel order is saved.
    quickSettingsToggles: List<String> = QuickSettingsToggleDefaults.ALL.toList(),
    onQuickSettingsTogglesChanged: (List<String>) -> Unit = {},
    // Focus outline (v0.1.8, item 2): null color = follow the accent.
    focusOutlineArgb: Int? = null,
    onFocusOutlineColorChanged: (Int?) -> Unit = {},
    // v0.3.3: Game-vs-App classification list + the home Games widget style.
    installedApps: List<com.overclocked.launcher.data.InstalledApp> = emptyList(),
    appGameOverrides: Map<String, Boolean> = emptyMap(),
    onSetAppGame: (String, Boolean?) -> Unit = { _, _ -> },
    gamesWidgetStyle: com.overclocked.launcher.data.GamesWidgetStyle = com.overclocked.launcher.data.GamesWidgetStyle.BOX_ART,
    onGamesWidgetStyleChanged: (com.overclocked.launcher.data.GamesWidgetStyle) -> Unit = {},
    focusOutlineStyle: FocusOutlineStyle = FocusOutlineStyle.FULL,
    onFocusOutlineStyleChanged: (FocusOutlineStyle) -> Unit = {},
    // Launcher data folder (v0.1.8, item 8): null = internal storage.
    dataFolderUri: String? = null,
    onDataFolderPicked: (android.net.Uri?) -> Unit = {},
    steamGridDbKey: String = "",
    onSteamGridDbKeyChanged: (String) -> Unit = {},
    keyValid: Boolean? = null,
    onTestApiKey: (String, (SteamGridDb.KeyCheck) -> Unit) -> Unit = { _, _ -> },
    // B72 (Wave 2): the six metadata sources' optional logins/keys
    // (ScreenScraper, TheGamesDB, EmuMovies, MobyGames, IGDB) and
    // the metadata-only scrape-all.
    metadataCreds: MetadataCredentials = MetadataCredentials(),
    onMetadataCredsChanged: (MetadataCredentials) -> Unit = {},
    metadataScrapeStatus: String? = null,
    metadataScraping: Boolean = false,
    onScrapeAllMetadata: () -> Unit = {},
    // v0.4.5/B48: token login — no API key. The Steam row opens a
    // dialog with the same QR sign-in as the L2 tab; the dialog
    // reports the id + name, and sign-out clears the session.
    steamId64: String = "",
    // v0.4.5: cached Steam persona name — shown instead of the raw id.
    steamDisplayName: String = "",
    onSteamSignedIn: (String) -> Unit = {},
    onSteamSelfName: (String) -> Unit = {},
    onSteamSignOut: () -> Unit = {},
    discordClientId: String = "",
    // B62: the client ID field is hidden from Settings — the built-in
    // app ID is the default and the override plumbing above stays for
    // DiscordSocial (a stored override still points Rift at another
    // Discord app). These params are kept so the MainActivity call
    // site does not change; nothing in this file reads them any more.
    onDiscordClientIdChanged: (String) -> Unit = {},
    onOpenSetup: () -> Unit = {},
    onOpenArtwork: () -> Unit = {},
    onOpenPlatforms: () -> Unit = {},
    dockOpacity: Float = 1f,
    onDockOpacityChanged: (Float) -> Unit = {},
    tileOpacity: Float = 1f,
    reduceEffects: Boolean = false,
    onReduceEffectsChanged: (Boolean) -> Unit = {},
    showControllerHints: Boolean = true,
    onShowControllerHintsChanged: (Boolean) -> Unit = {},
    onTileOpacityChanged: (Float) -> Unit = {},
    // Custom lock screen (v0.1.13).
    lockScreenEnabled: Boolean = false,
    onLockScreenChanged: (Boolean) -> Unit = {},
    // 0.5.7: toasts over other apps.
    toastOverlayEnabled: Boolean = true,
    onToastOverlayChanged: (Boolean) -> Unit = {},
    lockScreenWidgets: List<HomeWidget> = emptyList(),
    onLockScreenWidgetsChanged: (List<HomeWidget>) -> Unit = {},
    overlayGranted: Boolean = false,
    notificationAccessGranted: Boolean = false,
    onOpenOverlaySettings: () -> Unit = {},
    onOpenNotificationAccessSettings: () -> Unit = {},
    romFolders: Map<String, List<String>>,
    parentRomFolder: String?,
    parentMatchedSystems: Set<String> = emptySet(),
    games: List<GameEntry> = emptyList(),
    controllerType: ControllerType = ControllerType.XBOX_360,
    onControllerTypeSelected: (ControllerType) -> Unit = {},
    onPickFolder: (GameSystem) -> Unit,
    onUnlinkFolder: (GameSystem, String) -> Unit,
    onPickParentFolder: () -> Unit,
    onUnlinkParentFolder: () -> Unit,
    // v0.4.0: DroidDeck sync folder (*.steam files) for the Steam / PC folder.
    droidDeckFolder: String? = null,
    droidDeckGameCount: Int = 0,
    onPickDroidDeckFolder: () -> Unit = {},
    onRescan: () -> Unit,
    scanning: Boolean,
    bottomClearance: Dp = 0.dp,
    modifier: Modifier = Modifier,
    /** Preview only: which page opens first. */
    initialPage: String? = null,
    // v0.4.2: Updates section (About page). Null in render tests — the
    // card is hidden there; MainActivity always passes the repository.
    repository: LauncherRepository? = null,
    /** Deep link target (v0.4.2): a page the launcher should jump to. */
    requestedPage: String? = null,
    /** Bumps on every deep link so the jump re-fires (v0.4.2). */
    pageRequestCount: Int = 0,
    /** Notification "Download" action (v0.4.2): start the download
     * as soon as the Updates section opens. */
    updateAutoDownload: Boolean = false,
    onUpdateAutoDownloadConsumed: () -> Unit = {},
    // 0.5.2: manual check found a newer build — pop the prompt.
    onUpdateAvailable: (tag: String, versionCode: Int?) -> Unit = { _, _ -> }
) {
    val accent = LocalAccentColor.current
    // Position memory: Settings unmounts when a sub-screen (Platforms,
    // Artwork) opens, so the page, expanded sections and scroll spots
    // below are rememberSaveable — Back lands exactly where Chris left,
    // not back at the top category.
    var showPerConsoleLinking by rememberSaveable { mutableStateOf(false) }
    var romFoldersExpanded by rememberSaveable { mutableStateOf(false) }
    var perConsoleExpanded by rememberSaveable { mutableStateOf(false) }
    var profileDialogOpen by remember { mutableStateOf(false) }
    var uiSizeDialogOpen by remember { mutableStateOf(false) }
    var accentCustomDialogOpen by remember { mutableStateOf(false) }
    var backgroundDialogOpen by remember { mutableStateOf(false) }
    // B69: the stock wallpaper being previewed (null = no preview open).
    // B70: the preview now lives inside the picker itself (right pane),
    // so this is the wallpaper the preview shows — never applied until
    // the Accept button is tapped.
    var previewWallpaper by remember { mutableStateOf<StockWallpaper?>(null) }
    // B70: where the previewed wallpaper goes when accepted.
    var applyTarget by remember { mutableStateOf(BackgroundTarget.BOTH) }
    // B70: focus requesters for the split picker — the Accept button
    // is the action, so selecting a wallpaper moves focus straight
    // to it (the B69 button was unreachable: the old preview's mock
    // home overflowed the landscape screen and pushed it off-screen).
    val acceptFocus = remember { FocusRequester() }
    val firstWallpaperFocus = remember { FocusRequester() }
    val previewWallpaperFocus = remember { FocusRequester() }
    var quickTogglesDialogOpen by remember { mutableStateOf(false) }
    var lockWidgetsDialogOpen by remember { mutableStateOf(false) }
    var outlineDialogOpen by remember { mutableStateOf(false) }
    var gamesAppsDialogOpen by remember { mutableStateOf(false) }
    // v0.2.2 settings polish: the sidebar is always visible, so
    // there is no landing page any more — the first category is
    // selected by default and Back leaves Settings (MainActivity's
    // own BackHandler returns Home from any non-home screen).
    var page by rememberSaveable(
        stateSaver = androidx.compose.runtime.saveable.Saver<SettingsPage, String>(
            save = { it.name },
            restore = { name -> SettingsPage.entries.firstOrNull { it.name == name } ?: SettingsPage.CUSTOMIZATION }
        )
    ) { mutableStateOf(SettingsPage.entries.firstOrNull { it.name == initialPage } ?: SettingsPage.CUSTOMIZATION) }
    // Per-page detail-pane scroll, encoded "PAGE=px;PAGE=px" so it
    // survives leaving Settings and coming back.
    var savedDetailScroll by rememberSaveable { mutableStateOf("") }
    val detailScroll = remember(page) {
        ScrollState(
            savedDetailScroll.split(";").firstOrNull { it.startsWith(page.name + "=") }
                ?.substringAfter("=")?.toIntOrNull() ?: 0
        )
    }
    LaunchedEffect(page, detailScroll) {
        snapshotFlow { detailScroll.value }.collect { value ->
            val others = savedDetailScroll.split(";")
                .filter { it.isNotEmpty() && !it.startsWith(page.name + "=") }
            savedDetailScroll = (others + (page.name + "=" + value)).joinToString(";")
        }
    }
    // Focus restore for the Platforms row after returning from it.
    val platformsRowFocus = remember { FocusRequester() }
    var restorePlatformsFocus by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(restorePlatformsFocus) {
        if (restorePlatformsFocus) {
            runCatching { platformsRowFocus.requestFocus() }
            restorePlatformsFocus = false
        }
    }
    // v0.4.2 (updates): the notification deep link re-targets About
    // even when Settings is already open on another page.
    LaunchedEffect(pageRequestCount) {
        if (pageRequestCount > 0) {
            requestedPage?.let { name ->
                SettingsPage.entries.firstOrNull { it.name == name }?.let { page = it }
            }
        }
    }
    var apiKeyDialogOpen by remember { mutableStateOf(false) }
    // B72 (Wave 2): metadata sources dialog (the six sources'
    // optional logins/keys — all optional, never forced).
    // 0.5.0 (B76): one dialog per source ("ss", "tgdb", "moby", "igdb", "emu"), like the SteamGridDB key.
    var metadataDialogSource by remember { mutableStateOf<String?>(null) }
    // v0.4.5/B48: Steam sign-in dialog (QR code, or account + sign-out).
    var steamSignInDialogOpen by remember { mutableStateOf(false) }
    // v0.4.5/B57: "Reset Discord" two-tap confirm — first tap
    // arms the row, second tap wipes Rift's saved Discord state.
    var discordResetArmed by remember { mutableStateOf(false) }
    // B62: RetroAchievements sign-in dialog (username + web API key).
    var raSignInDialogOpen by remember { mutableStateOf(false) }
    val raUsername by RetroAchievements.username.collectAsState()
    val raScope = rememberCoroutineScope()
    // Launcher data folder picker (v0.1.8, item 8): any folder, internal
    // or SD — the launcher creates its subfolders inside it.
    // v0.4.5/B62: Discord connection status for the SOCIAL page —
    // Linked (SDK or lite) counts as connected; anything else shows
    // the X. Driven by DiscordSocial's live link state, so it flips
    // the moment a link completes (or a reset clears it).
    val discordLinkState by DiscordSocial.linkState.collectAsState()
    val discordConnected = discordLinkState is DiscordLinkState.Linked
    val context = LocalContext.current
    // 0.5.6: Downloads update-alerts badge (unseen count on the
    // Downloads sidebar item, cleared when Downloads opens).
    val downloadsBadge by UpdateAlerts.unseenCount(context).collectAsState(initial = 0)
    // 0.5.2 fingerprint fix: is the lock-screen accessibility service on?
    // Re-checked on resume so returning from Android's accessibility
    // settings flips the pill without leaving Settings.
    var fingerprintAccessGranted by remember {
        mutableStateOf(
            com.overclocked.launcher.services.LockScreenAccessibilityService.isEnabled(context)
        )
    }
    val settingsLifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(settingsLifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                fingerprintAccessGranted =
                    com.overclocked.launcher.services.LockScreenAccessibilityService
                        .isEnabled(context)
            }
        }
        settingsLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { settingsLifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val dataFolderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> onDataFolderPicked(uri) }
    var dockOpacityDialogOpen by remember { mutableStateOf(false) }
    var tileOpacityDialogOpen by remember { mutableStateOf(false) }

    val backgroundValue = when {
        homeBackground.gifUri != null -> stockWallpaperLabelFor(homeBackground.gifUri)
            ?.let { "Live wallpaper · $it" } ?: "Animated GIF"
        homeBackground.customImageUri != null -> "Custom image"
        else -> homeBackground.builtIn.label
    }

    // v0.3.0: the wallpaper shows through (MainActivity draws it), with
    // the sidebar and every row on glass, like the redesign.
    Row(
        modifier = modifier
            .fillMaxSize()
    ) {
        // ---- Left sidebar: the six categories. ----
        Column(
            modifier = Modifier
                .width(300.dp)
                .fillMaxHeight()
                .padding(start = 20.dp, top = 14.dp, end = 12.dp, bottom = 84.dp)
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "Settings",
                    style = com.overclocked.launcher.controlcenter.riftTitle(24f, 800, OverclockedColors.TextPrimary)
                )
                Spacer(Modifier.width(10.dp))
                Text(page.title, style = com.overclocked.launcher.controlcenter.sans(11f, 600, OverclockedColors.TextMuted), modifier = Modifier.padding(bottom = 4.dp), maxLines = 1)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(com.overclocked.launcher.ui.components.GlassFill, RoundedCornerShape(18.dp))
                    .border(1.dp, com.overclocked.launcher.ui.components.GlassLine, RoundedCornerShape(18.dp))
                    .padding(8.dp)
            ) {
            // v0.4.0 (32): the section list scrolls (touch and d-pad focus follows),
            // so About is never cut off. The version line stays pinned below it.
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(
                    rememberSaveable(saver = ScrollState.Saver) { ScrollState(if (initialPage == "ABOUT") Int.MAX_VALUE / 2 else 0) }
                )
            ) {
                SettingsPage.entries.forEach { entry ->
                    SidebarItem(
                        page = entry,
                        selected = page == entry,
                        badgeCount = if (entry == SettingsPage.DOWNLOADS) downloadsBadge else 0,
                        onClick = { page = entry }
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
            Text(
                "Rift " + (runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""),
                modifier = Modifier.padding(start = 8.dp, bottom = 4.dp),
                style = OverclockedTypography.labelSmall,
                color = OverclockedColors.TextMuted
            )
            }
        }

        // ---- Right detail pane: the selected category's options.
        // Scroll position is remembered per category (and across
        // leaving Settings), so Back returns to the exact spot.
        key(page) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(detailScroll)
                    .padding(top = 56.dp, end = 20.dp, bottom = 20.dp + bottomClearance)
            ) {
                // v0.3.0: the page title moved up beside "Settings"; the
                // pane starts with the page's kicker line.
                Kicker(page.subtitle)
                Spacer(modifier = Modifier.height(10.dp))

                when (page) {
                    SettingsPage.CUSTOMIZATION -> {
                        SettingsCustomizationPage(
                            showroomDevice = showroomDevice,
                            onShowroomDeviceSelected = onShowroomDeviceSelected,
                            userName = userName,
                            uiScale = uiScale,
                            accentArgb = accentArgb,
                            onAccentChanged = onAccentChanged,
                            dockSize = dockSize,
                            onDockSizeSelected = onDockSizeSelected,
                            dockPosition = dockPosition,
                            onDockPositionSelected = onDockPositionSelected,
                            homeLayoutMode = homeLayoutMode,
                            onHomeLayoutModeSelected = onHomeLayoutModeSelected,
                            dockShowLabels = dockShowLabels,
                            onDockShowLabelsChanged = onDockShowLabelsChanged,
                            batteryDisplay = batteryDisplay,
                            onBatteryDisplaySelected = onBatteryDisplaySelected,
                            dockAutoHide = dockAutoHide,
                            onDockAutoHideSelected = onDockAutoHideSelected,
                            clock24Hour = clock24Hour,
                            onClock24HourChanged = onClock24HourChanged,
                            gridColumns = gridColumns,
                            onGridColumnsSelected = onGridColumnsSelected,
                            consoleLabelPosition = consoleLabelPosition,
                            onConsoleLabelPositionSelected = onConsoleLabelPositionSelected,
                            showGameCounts = showGameCounts,
                            onShowGameCountsChanged = onShowGameCountsChanged,
                            focusOutlineArgb = focusOutlineArgb,
                            focusOutlineStyle = focusOutlineStyle,
                            dockOpacity = dockOpacity,
                            tileOpacity = tileOpacity,
                            reduceEffects = reduceEffects,
                            onReduceEffectsChanged = onReduceEffectsChanged,
                            showControllerHints = showControllerHints,
                            onShowControllerHintsChanged = onShowControllerHintsChanged,
                            profileDialogOpen = profileDialogOpen,
                            onProfileDialogOpenChange = { profileDialogOpen = it },
                            uiSizeDialogOpen = uiSizeDialogOpen,
                            onUiSizeDialogOpenChange = { uiSizeDialogOpen = it },
                            accentCustomDialogOpen = accentCustomDialogOpen,
                            onAccentCustomDialogOpenChange = { accentCustomDialogOpen = it },
                            backgroundDialogOpen = backgroundDialogOpen,
                            onBackgroundDialogOpenChange = { backgroundDialogOpen = it },
                            outlineDialogOpen = outlineDialogOpen,
                            onOutlineDialogOpenChange = { outlineDialogOpen = it },
                            dockOpacityDialogOpen = dockOpacityDialogOpen,
                            onDockOpacityDialogOpenChange = { dockOpacityDialogOpen = it },
                            tileOpacityDialogOpen = tileOpacityDialogOpen,
                            onTileOpacityDialogOpenChange = { tileOpacityDialogOpen = it },
                            backgroundValue = backgroundValue
                        )
                    }
                    SettingsPage.CONTROL_PANEL -> {
                        SettingsControlPanelPage()
                    }
                    SettingsPage.CONTROLS -> {
                        SettingsControlsPage(
                            quickSettingsToggles = quickSettingsToggles,
                            lockScreenEnabled = lockScreenEnabled,
                            onLockScreenChanged = onLockScreenChanged,
                            toastOverlayEnabled = toastOverlayEnabled,
                            onToastOverlayChanged = onToastOverlayChanged,
                            lockScreenWidgets = lockScreenWidgets,
                            overlayGranted = overlayGranted,
                            notificationAccessGranted = notificationAccessGranted,
                            onOpenOverlaySettings = onOpenOverlaySettings,
                            onOpenNotificationAccessSettings = onOpenNotificationAccessSettings,
                            controllerType = controllerType,
                            onControllerTypeSelected = onControllerTypeSelected,
                            quickTogglesDialogOpen = quickTogglesDialogOpen,
                            onQuickTogglesDialogOpenChange = { quickTogglesDialogOpen = it },
                            lockWidgetsDialogOpen = lockWidgetsDialogOpen,
                            onLockWidgetsDialogOpenChange = { lockWidgetsDialogOpen = it },
                            context = context,
                            fingerprintAccessGranted = fingerprintAccessGranted
                        )
                    }
                    SettingsPage.ARTWORK -> {
                        SettingsArtworkPage(
                            steamGridDbKey = steamGridDbKey,
                            keyValid = keyValid,
                            metadataCreds = metadataCreds,
                            metadataScrapeStatus = metadataScrapeStatus,
                            metadataScraping = metadataScraping,
                            onScrapeAllMetadata = onScrapeAllMetadata,
                            onOpenArtwork = onOpenArtwork,
                            apiKeyDialogOpen = apiKeyDialogOpen,
                            onApiKeyDialogOpenChange = { apiKeyDialogOpen = it },
                            metadataDialogSource = metadataDialogSource,
                            onMetadataDialogSourceChange = { metadataDialogSource = it }
                        )
                    }
                    SettingsPage.SOCIAL -> {
                        SettingsSocialPage(
                            steamId64 = steamId64,
                            steamDisplayName = steamDisplayName,
                            steamSignInDialogOpen = steamSignInDialogOpen,
                            onSteamSignInDialogOpenChange = { steamSignInDialogOpen = it },
                            discordResetArmed = discordResetArmed,
                            onDiscordResetArmedChange = { discordResetArmed = it },
                            raSignInDialogOpen = raSignInDialogOpen,
                            onRaSignInDialogOpenChange = { raSignInDialogOpen = it },
                            raUsername = raUsername,
                            discordConnected = discordConnected,
                            context = context
                        )
                    }
                    SettingsPage.GAMES -> {
                        SettingsGamesPage(
                            consoleDefaultEmulators = consoleDefaultEmulators,
                            onConsoleDefaultEmulatorSelected = onConsoleDefaultEmulatorSelected,
                            consoleDriveModes = consoleDriveModes,
                            onConsoleDriveModeSelected = onConsoleDriveModeSelected,
                            consoleArtwork = consoleArtwork,
                            onChangeConsoleArtwork = onChangeConsoleArtwork,
                            onScrapeConsoleArtwork = onScrapeConsoleArtwork,
                            onRemoveConsoleArtwork = onRemoveConsoleArtwork,
                            installedApps = installedApps,
                            appGameOverrides = appGameOverrides,
                            gamesWidgetStyle = gamesWidgetStyle,
                            onGamesWidgetStyleChanged = onGamesWidgetStyleChanged,
                            onOpenPlatforms = onOpenPlatforms,
                            romFolders = romFolders,
                            parentRomFolder = parentRomFolder,
                            parentMatchedSystems = parentMatchedSystems,
                            games = games,
                            onPickFolder = onPickFolder,
                            onUnlinkFolder = onUnlinkFolder,
                            onPickParentFolder = onPickParentFolder,
                            onUnlinkParentFolder = onUnlinkParentFolder,
                            droidDeckFolder = droidDeckFolder,
                            droidDeckGameCount = droidDeckGameCount,
                            onPickDroidDeckFolder = onPickDroidDeckFolder,
                            onRescan = onRescan,
                            scanning = scanning,
                            accent = accent,
                            showPerConsoleLinking = showPerConsoleLinking,
                            onShowPerConsoleLinkingChange = { showPerConsoleLinking = it },
                            romFoldersExpanded = romFoldersExpanded,
                            onRomFoldersExpandedChange = { romFoldersExpanded = it },
                            perConsoleExpanded = perConsoleExpanded,
                            onPerConsoleExpandedChange = { perConsoleExpanded = it },
                            gamesAppsDialogOpen = gamesAppsDialogOpen,
                            onGamesAppsDialogOpenChange = { gamesAppsDialogOpen = it },
                            platformsRowFocus = platformsRowFocus,
                            restorePlatformsFocus = restorePlatformsFocus,
                            onRestorePlatformsFocusChange = { restorePlatformsFocus = it }
                        )
                    }
                    SettingsPage.DOWNLOADS -> {
                        SettingsDownloadsPage(
                            raScope = raScope,
                            context = context
                        )
                    }
                    SettingsPage.DATA -> {
                        SettingsDataPage(
                            dataFolderUri = dataFolderUri,
                            onOpenSetup = onOpenSetup,
                            dataFolderPicker = dataFolderPicker
                        )
                    }
                    SettingsPage.ABOUT -> {
                        SettingsAboutPage(
                            repository = repository,
                            updateAutoDownload = updateAutoDownload,
                            onUpdateAutoDownloadConsumed = onUpdateAutoDownloadConsumed,
                            onUpdateAvailable = onUpdateAvailable
                        )
                    }
                }
            }
        }
    }

    // ---- Dialogs (one per text / slider / multi-choice option) ----

        SettingsDialogs(
        userName = userName,
        onUserNameChanged = onUserNameChanged,
        uiScale = uiScale,
        onUiScaleChanged = onUiScaleChanged,
        accentArgb = accentArgb,
        onAccentChanged = onAccentChanged,
        homeBackground = homeBackground,
        lockBackground = lockBackground,
        onBuiltInBackgroundSelected = onBuiltInBackgroundSelected,
        onPickBackgroundImage = onPickBackgroundImage,
        onRemoveCustomBackground = onRemoveCustomBackground,
        onPickBackgroundGif = onPickBackgroundGif,
        onRemoveBackgroundGif = onRemoveBackgroundGif,
        onStockBackgroundSelected = onStockBackgroundSelected,
        quickSettingsToggles = quickSettingsToggles,
        onQuickSettingsTogglesChanged = onQuickSettingsTogglesChanged,
        focusOutlineArgb = focusOutlineArgb,
        onFocusOutlineColorChanged = onFocusOutlineColorChanged,
        installedApps = installedApps,
        appGameOverrides = appGameOverrides,
        onSetAppGame = onSetAppGame,
        focusOutlineStyle = focusOutlineStyle,
        onFocusOutlineStyleChanged = onFocusOutlineStyleChanged,
        steamGridDbKey = steamGridDbKey,
        onSteamGridDbKeyChanged = onSteamGridDbKeyChanged,
        onTestApiKey = onTestApiKey,
        metadataCreds = metadataCreds,
        onMetadataCredsChanged = onMetadataCredsChanged,
        steamId64 = steamId64,
        steamDisplayName = steamDisplayName,
        onSteamSignedIn = onSteamSignedIn,
        onSteamSelfName = onSteamSelfName,
        onSteamSignOut = onSteamSignOut,
        dockOpacity = dockOpacity,
        onDockOpacityChanged = onDockOpacityChanged,
        tileOpacity = tileOpacity,
        onTileOpacityChanged = onTileOpacityChanged,
        lockScreenWidgets = lockScreenWidgets,
        onLockScreenWidgetsChanged = onLockScreenWidgetsChanged,
        accent = accent,
        profileDialogOpen = profileDialogOpen,
        onProfileDialogOpenChange = { profileDialogOpen = it },
        uiSizeDialogOpen = uiSizeDialogOpen,
        onUiSizeDialogOpenChange = { uiSizeDialogOpen = it },
        accentCustomDialogOpen = accentCustomDialogOpen,
        onAccentCustomDialogOpenChange = { accentCustomDialogOpen = it },
        backgroundDialogOpen = backgroundDialogOpen,
        onBackgroundDialogOpenChange = { backgroundDialogOpen = it },
        previewWallpaper = previewWallpaper,
        onPreviewWallpaperChange = { previewWallpaper = it },
        applyTarget = applyTarget,
        onApplyTargetChange = { applyTarget = it },
        acceptFocus = acceptFocus,
        firstWallpaperFocus = firstWallpaperFocus,
        previewWallpaperFocus = previewWallpaperFocus,
        quickTogglesDialogOpen = quickTogglesDialogOpen,
        onQuickTogglesDialogOpenChange = { quickTogglesDialogOpen = it },
        lockWidgetsDialogOpen = lockWidgetsDialogOpen,
        onLockWidgetsDialogOpenChange = { lockWidgetsDialogOpen = it },
        outlineDialogOpen = outlineDialogOpen,
        onOutlineDialogOpenChange = { outlineDialogOpen = it },
        gamesAppsDialogOpen = gamesAppsDialogOpen,
        onGamesAppsDialogOpenChange = { gamesAppsDialogOpen = it },
        apiKeyDialogOpen = apiKeyDialogOpen,
        onApiKeyDialogOpenChange = { apiKeyDialogOpen = it },
        metadataDialogSource = metadataDialogSource,
        onMetadataDialogSourceChange = { metadataDialogSource = it },
        steamSignInDialogOpen = steamSignInDialogOpen,
        onSteamSignInDialogOpenChange = { steamSignInDialogOpen = it },
        raSignInDialogOpen = raSignInDialogOpen,
        onRaSignInDialogOpenChange = { raSignInDialogOpen = it },
        raUsername = raUsername,
        raScope = raScope,
        context = context,
        dockOpacityDialogOpen = dockOpacityDialogOpen,
        onDockOpacityDialogOpenChange = { dockOpacityDialogOpen = it },
        tileOpacityDialogOpen = tileOpacityDialogOpen,
        onTileOpacityDialogOpenChange = { tileOpacityDialogOpen = it }
    )
}

// ---- Settings pages + dialogs, extracted from SettingsScreen ----
// SettingsScreen's 116-parameter body outgrew the Kotlin JVM
// backend ("Couldn't transform method node: SettingsScreen"),
// so each page branch and the dialogs block live in their own
// composable now. Bodies are moved verbatim; mutable locals
// cross the boundary as value + onXChange setter pairs.

@Composable
private fun ColumnScope.SettingsCustomizationPage(
    showroomDevice: ShowroomDevice,
    onShowroomDeviceSelected: (ShowroomDevice) -> Unit,
    userName: String,
    uiScale: Float,
    accentArgb: Int,
    onAccentChanged: (Int) -> Unit,
    dockSize: DockSize,
    onDockSizeSelected: (DockSize) -> Unit,
    dockPosition: DockPosition,
    onDockPositionSelected: (DockPosition) -> Unit,
    homeLayoutMode: HomeLayoutMode,
    onHomeLayoutModeSelected: (HomeLayoutMode) -> Unit,
    dockShowLabels: Boolean,
    onDockShowLabelsChanged: (Boolean) -> Unit,
    batteryDisplay: BatteryDisplayMode,
    onBatteryDisplaySelected: (BatteryDisplayMode) -> Unit,
    dockAutoHide: DockAutoHide,
    onDockAutoHideSelected: (DockAutoHide) -> Unit,
    clock24Hour: Boolean,
    onClock24HourChanged: (Boolean) -> Unit,
    gridColumns: Int,
    onGridColumnsSelected: (Int) -> Unit,
    consoleLabelPosition: ConsoleLabelPosition,
    onConsoleLabelPositionSelected: (ConsoleLabelPosition) -> Unit,
    showGameCounts: Boolean,
    onShowGameCountsChanged: (Boolean) -> Unit,
    focusOutlineArgb: Int?,
    focusOutlineStyle: FocusOutlineStyle,
    dockOpacity: Float,
    tileOpacity: Float,
    reduceEffects: Boolean,
    onReduceEffectsChanged: (Boolean) -> Unit,
    showControllerHints: Boolean,
    onShowControllerHintsChanged: (Boolean) -> Unit,
    profileDialogOpen: Boolean,
    onProfileDialogOpenChange: (Boolean) -> Unit,
    uiSizeDialogOpen: Boolean,
    onUiSizeDialogOpenChange: (Boolean) -> Unit,
    accentCustomDialogOpen: Boolean,
    onAccentCustomDialogOpenChange: (Boolean) -> Unit,
    backgroundDialogOpen: Boolean,
    onBackgroundDialogOpenChange: (Boolean) -> Unit,
    outlineDialogOpen: Boolean,
    onOutlineDialogOpenChange: (Boolean) -> Unit,
    dockOpacityDialogOpen: Boolean,
    onDockOpacityDialogOpenChange: (Boolean) -> Unit,
    tileOpacityDialogOpen: Boolean,
    onTileOpacityDialogOpenChange: (Boolean) -> Unit,
    backgroundValue: String
) {

    // v0.2.2 settings polish: either/or choices
    // are segmented pills; multi-choice settings
    // are dropdowns; the accent swatches are one
    // row with the custom picker at the end.
    SettingSegmentedRow(
        icon = Icons.Filled.Phone,
        title = "Device visual",
        description = "The device shown on the home screen",
        options = ShowroomDevice.entries.map { it.label },
        selected = showroomDevice.label,
        onSelect = { label ->
            ShowroomDevice.entries.firstOrNull { it.label == label }
                ?.let(onShowroomDeviceSelected)
        }
    )
    SettingValueRow(
        icon = Icons.Filled.Person,
        title = "Profile name",
        description = "Your name for the home greeting",
        value = userName.ifBlank { "Not set" },
        onClick = { onProfileDialogOpenChange( true) }
    )
    SettingValueRow(
        icon = Icons.Filled.Menu,
        title = "UI size",
        description = "Scale tiles, text, dock and drawer together",
        value = "${(uiScale / LauncherRepository.DEFAULT_UI_SCALE * 100).toInt()}%",
        onClick = { onUiSizeDialogOpenChange( true) }
    )
    AccentColorCard(
        accentArgb = accentArgb,
        onAccentChanged = onAccentChanged,
        onCustomClick = { onAccentCustomDialogOpenChange( true) }
    )
    SettingValueRow(
        icon = Icons.Filled.CheckCircle,
        title = "Focus outline",
        description = "Color and shape of the focus ring",
        value = (focusOutlineArgb?.let { "#%06X".format(it and 0xFFFFFF) } ?: "Follows accent") +
            " · ${focusOutlineStyle.label}",
        onClick = { onOutlineDialogOpenChange( true) }
    )
    SettingSegmentedRow(
        icon = Icons.Filled.List,
        title = "Menu bar size",
        description = "How big the bottom dock is",
        options = DockSize.entries.map { it.label },
        selected = dockSize.label,
        onSelect = { label ->
            DockSize.entries.firstOrNull { it.label == label }?.let(onDockSizeSelected)
        }
    )
    SettingSegmentedRow(
        icon = Icons.Filled.Place,
        title = "Menu bar position",
        description = "Where the dock sits",
        options = DockPosition.entries.map { it.label },
        selected = dockPosition.label,
        onSelect = { label ->
            DockPosition.entries.firstOrNull { it.label == label }
                ?.let(onDockPositionSelected)
        }
    )
    SettingSegmentedRow(
        icon = Icons.Filled.Home,
        title = "Home layout",
        description = "Scroll down, scroll right, or flip between pages. Extra pages are added from the home screen",
        options = HomeLayoutMode.entries.map { it.label },
        selected = homeLayoutMode.label,
        onSelect = { label ->
            HomeLayoutMode.entries.firstOrNull { it.label == label }
                ?.let(onHomeLayoutModeSelected)
        }
    )
    SettingDropdownRow(
        icon = Icons.Filled.MoreVert,
        title = "Menu bar auto-hide",
        description = "Hide the dock after a while idle",
        value = dockAutoHide.label,
        options = DockAutoHide.entries.map { it.label },
        onSelect = { label ->
            DockAutoHide.entries.firstOrNull { it.label == label }
                ?.let(onDockAutoHideSelected)
        }
    )
    // v0.2.0, item 9: labels under the dock icons,
    // on every dock size — labels or none, icons
    // sized to suit.
    SettingSegmentedRow(
        icon = Icons.Filled.Create,
        title = "Menu bar labels",
        description = "Labels under the dock icons",
        options = listOf("Show labels", "Hide labels"),
        selected = if (dockShowLabels) "Show labels" else "Hide labels",
        onSelect = { label -> onDockShowLabelsChanged(label == "Show labels") }
    )
    SettingValueRow(
        icon = Icons.Filled.Edit,
        title = "Dock transparency",
        description = "How see-through the dock is",
        value = "${(dockOpacity * 100).toInt()}%",
        onClick = { onDockOpacityDialogOpenChange( true) }
    )
    SettingValueRow(
        icon = Icons.Filled.Create,
        title = "Tile transparency",
        description = "How see-through home and Games tiles are",
        value = "${(tileOpacity * 100).toInt()}%",
        onClick = { onTileOpacityDialogOpenChange( true) }
    )
    SettingSegmentedRow(
        icon = Icons.Filled.Create,
        title = "Reduce effects",
        description = "Solid tiles and no auto-scrolling rows. Smoother on busy screens",
        options = listOf("Off", "On"),
        selected = if (reduceEffects) "On" else "Off",
        onSelect = { label -> onReduceEffectsChanged(label == "On") }
    )
    SettingSegmentedRow(
        icon = Icons.Filled.Info,
        title = "Controller hints",
        description = "Show bottom-right button hints (RB/LB, A, Y, R2)",
        options = listOf("Off", "On"),
        selected = if (showControllerHints) "On" else "Off",
        onSelect = { label -> onShowControllerHintsChanged(label == "On") }
    )
    SettingSegmentedRow(
        icon = Icons.Filled.DateRange,
        title = "Clock format",
        description = "12-hour or 24-hour clock",
        options = listOf("12-hour", "24-hour"),
        selected = if (clock24Hour) "24-hour" else "12-hour",
        onSelect = { label -> onClock24HourChanged(label == "24-hour") }
    )
    // v0.2.0, item 8: how the battery shows in the
    // status bar.
    SettingSegmentedRow(
        icon = Icons.Filled.Phone,
        title = "Battery display",
        description = "How the battery shows in the status bar",
        options = BatteryDisplayMode.entries.map { it.label },
        selected = batteryDisplay.label,
        onSelect = { label ->
            BatteryDisplayMode.entries.firstOrNull { it.label == label }
                ?.let(onBatteryDisplaySelected)
        }
    )
    SettingDropdownRow(
        icon = Icons.Filled.Menu,
        title = "Games grid",
        description = "How many tiles across in the Games tab",
        value = "$gridColumns across",
        options = (3..8).map { "$it across" },
        onSelect = { label ->
            label.removeSuffix(" across").toIntOrNull()?.let(onGridColumnsSelected)
        }
    )
    // Game counts on console tiles (v0.1.10,
    // item 7A): one global switch — shown on
    // every console tile or hidden on every one.
    SettingSegmentedRow(
        icon = Icons.Filled.AddCircle,
        title = "Game counts on tiles",
        description = "Show game counts on console tiles",
        options = listOf("Show counts", "Hide counts"),
        selected = if (showGameCounts) "Show counts" else "Hide counts",
        onSelect = { label -> onShowGameCountsChanged(label == "Show counts") }
    )
    // Console tile labels (v0.1.9, item 5):
    // underneath the box (default) or in a corner
    // of the box — one setting for all console
    // tiles in the Games tab.
    SettingSegmentedRow(
        icon = Icons.Filled.Edit,
        title = "Console tile labels",
        description = "Where the console name sits on its tile",
        options = ConsoleLabelPosition.entries.map { it.label },
        selected = consoleLabelPosition.label,
        onSelect = { label ->
            ConsoleLabelPosition.entries.firstOrNull { it.label == label }
                ?.let(onConsoleLabelPositionSelected)
        }
    )
    SettingValueRow(
        icon = Icons.Filled.Home,
        title = "Home background",
        description = "Color or image behind home and Games",
        value = backgroundValue,
        onClick = { onBackgroundDialogOpenChange( true) }
    )
}

@Composable
private fun ColumnScope.SettingsControlPanelPage() {

    val (ccCfg, ccPerms, ccActions) = rememberCcPanelState()
    ControlPanelSettings(ccCfg, ccPerms, ccActions)
}

@Composable
private fun ColumnScope.SettingsControlsPage(
    quickSettingsToggles: List<String>,
    lockScreenEnabled: Boolean,
    onLockScreenChanged: (Boolean) -> Unit,
    toastOverlayEnabled: Boolean,
    onToastOverlayChanged: (Boolean) -> Unit,
    lockScreenWidgets: List<HomeWidget>,
    overlayGranted: Boolean,
    notificationAccessGranted: Boolean,
    onOpenOverlaySettings: () -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    controllerType: ControllerType,
    onControllerTypeSelected: (ControllerType) -> Unit,
    quickTogglesDialogOpen: Boolean,
    onQuickTogglesDialogOpenChange: (Boolean) -> Unit,
    lockWidgetsDialogOpen: Boolean,
    onLockWidgetsDialogOpenChange: (Boolean) -> Unit,
    context: android.content.Context,
    fingerprintAccessGranted: Boolean
) {

    SettingSegmentedRow(
        icon = Icons.Filled.Build,
        title = "Controller",
        description = "Button glyphs shown in hints and prompts",
        options = ControllerType.entries.map { it.label },
        selected = controllerType.label,
        onSelect = { label ->
            ControllerType.entries.firstOrNull { it.label == label }
                ?.let(onControllerTypeSelected)
        }
    )
    // v0.4.0 (31): the control center rows moved to the Control Panel tab.
    SettingValueRow(
        icon = Icons.Filled.Settings,
        title = "Quick settings toggles",
        description = "Which toggles appear on the Quick settings home widget",
        value = "${quickSettingsToggles.size} of ${QuickSettingsToggleDefaults.ALL.size} shown",
        onClick = { onQuickTogglesDialogOpenChange( true) }
    )
    // Custom lock screen (v0.1.13): a wake screen
    // over the system lock — never a replacement
    // for it. Off by default so a bad build can
    // never lock anyone out; the toggle only sticks
    // once "Display over other apps" is granted.
    SettingSegmentedRow(
        icon = Icons.Filled.Lock,
        title = "Lock screen",
        description = "Wake screen over the system lock",
        options = listOf("On", "Off"),
        selected = if (lockScreenEnabled) "On" else "Off",
        onSelect = { label -> onLockScreenChanged(label == "On") }
    )
    SettingPillRow(
        icon = Icons.Filled.Warning,
        label = "Display over other apps",
        description = "Lets the lock screen, metrics overlay, and toasts appear over other apps",
        granted = overlayGranted,
        onClick = onOpenOverlaySettings
    )
    // 0.5.7: signature toasts over whatever is foreground —
    // games, browser, video. Display-only (never takes input);
    // needs the same "Display over other apps" grant above. On
    // by default: without the grant toasts wait inside Rift
    // until it is granted (the pill row above, or tapping On).
    // Off = toasts wait inside Rift exactly as before.
    SettingSegmentedRow(
        icon = Icons.Filled.Notifications,
        title = "Toasts over other apps",
        description = "Milestones, updates, and messages pop up over games and apps",
        options = listOf("On", "Off"),
        selected = if (toastOverlayEnabled) "On" else "Off",
        onSelect = { label -> onToastOverlayChanged(label == "On") }
    )
    SettingPillRow(
        icon = Icons.Filled.Notifications,
        label = "Notification access",
        description = "Lets the lock screen show notifications",
        granted = notificationAccessGranted,
        onClick = onOpenNotificationAccessSettings
    )
    // 0.5.2 fingerprint fix: Android switches the
    // fingerprint sensor off while a normal lock
    // screen covers the system lock. Granting this
    // lets Rift draw its lock screen in a way that
    // keeps fingerprint working. Optional — without
    // it, swipe up first, then use fingerprint.
    SettingPillRow(
        icon = Icons.Filled.Lock,
        label = "Fingerprint unlock",
        description = "Keeps fingerprint working while the Rift lock screen is showing. Android will warn about accessibility access — Rift only uses it to draw the lock screen and reads nothing on screen.",
        granted = fingerprintAccessGranted,
        onClick = {
            runCatching {
                context.startActivity(
                    android.content.Intent(
                        android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS
                    )
                )
            }
        }
    )
    SettingValueRow(
        icon = Icons.Filled.AddCircle,
        title = "Lock screen widgets",
        description = "Widgets shown under the lock clock",
        value = if (lockScreenWidgets.isEmpty()) "None chosen" else
            "${lockScreenWidgets.size} chosen – " + lockScreenWidgets.joinToString(", ") {
                lockScreenWidgetOptions().firstOrNull { option ->
                    option.first.type == it.type && option.first.target == it.target
                }?.second ?: it.label
            },
        onClick = { onLockWidgetsDialogOpenChange( true) }
    )
}

@Composable
private fun ColumnScope.SettingsArtworkPage(
    steamGridDbKey: String,
    keyValid: Boolean?,
    metadataCreds: MetadataCredentials,
    metadataScrapeStatus: String?,
    metadataScraping: Boolean,
    onScrapeAllMetadata: () -> Unit,
    onOpenArtwork: () -> Unit,
    apiKeyDialogOpen: Boolean,
    onApiKeyDialogOpenChange: (Boolean) -> Unit,
    metadataDialogSource: String?,
    onMetadataDialogSourceChange: (String?) -> Unit
) {

    SettingValueRow(
        icon = Icons.Filled.Create,
        title = "SteamGridDB API key",
        description = "Free image key from steamgriddb.com",
        value = when {
            steamGridDbKey.isBlank() -> "Not set"
            keyValid == true -> "✓ Verified"
            keyValid == false -> "Set. Key rejected"
            else -> "Set. Not tested"
        },
        onClick = { onApiKeyDialogOpenChange( true) }
    )
    // 0.5.0 (B76): each metadata source is its own row and
    // its own dialog, like the SteamGridDB key above. Every
    // login is optional: keyless scraping (HowLongToBeat +
    // Wikipedia) keeps working with nothing set at all.
    // Dec 10: ScreenScraper uses Rift's shared developer
    // credentials by default — the row shows whether it
    // runs on the shared pair, the user's own pair, or
    // nothing yet; the dialog takes the optional override.
    SettingValueRow(
        icon = Icons.Filled.Create,
        title = "ScreenScraper",
        description = if (ScreenScraperCreds.sharedCreds() != null) {
            "Descriptions, art, video and spines. Shared Rift credentials by default — add your own to override"
        } else {
            "Descriptions, art, video and spines. Add your ScreenScraper developer credentials"
        },
        value = when {
            metadataCreds.hasUserScreenScraper -> "Set (yours)"
            metadataCreds.hasScreenScraper -> "Set (shared)"
            else -> "Not set"
        },
        onClick = { onMetadataDialogSourceChange( "ss") }
    )
    SettingValueRow(
        icon = Icons.Filled.Create,
        title = "TheGamesDB API key",
        description = "Descriptions, art and screenshots. Free key from thegamesdb.net",
        value = if (metadataCreds.hasTheGamesDb) "Set" else "Not set",
        onClick = { onMetadataDialogSourceChange( "tgdb") }
    )
    SettingValueRow(
        icon = Icons.Filled.Create,
        title = "MobyGames API key",
        description = "Descriptions, screenshots and covers. Free key from mobygames.com",
        value = if (metadataCreds.hasMobyGames) "Set" else "Not set",
        onClick = { onMetadataDialogSourceChange( "moby") }
    )
    SettingValueRow(
        icon = Icons.Filled.Create,
        title = "IGDB",
        description = "Descriptions, trailers and ratings. Free Twitch developer app",
        value = if (metadataCreds.hasIgdb) "Set" else "Not set",
        onClick = { onMetadataDialogSourceChange( "igdb") }
    )
    SettingValueRow(
        icon = Icons.Filled.Create,
        title = "EmuMovies",
        description = "Gameplay videos and manuals. Member account",
        value = if (metadataCreds.hasEmuMovies) "Set" else "Not set",
        onClick = { onMetadataDialogSourceChange( "emu") }
    )
    SettingValueRow(
        icon = Icons.Filled.Star,
        title = "Scrape all metadata",
        description = "Fetch descriptions, facts and videos for every game. No SteamGridDB key needed",
        value = metadataScrapeStatus
            ?: if (metadataScraping) "Scraping…" else "Start",
        onClick = { if (!metadataScraping) onScrapeAllMetadata() }
    )
    SettingValueRow(
        icon = Icons.Filled.Star,
        title = "Artwork",
        description = "View & scrape game art",
        value = "Open",
        onClick = onOpenArtwork
    )
}

@Composable
private fun ColumnScope.SettingsSocialPage(
    steamId64: String,
    steamDisplayName: String,
    steamSignInDialogOpen: Boolean,
    onSteamSignInDialogOpenChange: (Boolean) -> Unit,
    discordResetArmed: Boolean,
    onDiscordResetArmedChange: (Boolean) -> Unit,
    raSignInDialogOpen: Boolean,
    onRaSignInDialogOpenChange: (Boolean) -> Unit,
    raUsername: String?,
    discordConnected: Boolean,
    context: android.content.Context
) {

    // B62: RetroAchievements sign-in — username +
    // web API key, validated against the RA Web API
    // and stored encrypted on-device. The Achievements
    // tab in the library shows the sets once signed in.
    // B65: this row LEADS the Accounts page (it was
    // third, after Steam and Discord, which is why
    // Chris could not find it) — Star icon, first
    // thing on the page.
    SettingValueRow(
        icon = Icons.Filled.Star,
        title = "RetroAchievements",
        description = "Achievements — sign in with your RetroAchievements username + API key to see achievement sets",
        value = raUsername?.let { "Signed in as $it" } ?: "Not signed in",
        onClick = { onRaSignInDialogOpenChange( true) }
    )
    SettingValueRow(
        icon = Icons.Filled.Person,
        title = "Steam sign-in",
        description = "Sign in with the Steam app — scan the QR code",
        value = when {
            steamDisplayName.isNotBlank() -> steamDisplayName
            steamId64.isNotBlank() -> "Signed in"
            else -> "Not signed in"
        },
        onClick = { onSteamSignInDialogOpenChange( true) }
    )
    // B62: Discord connection status — the client
    // ID field is gone (the built-in app ID is the
    // default; the override stays in DataStore for
    // DiscordSocial). A checkmark = linked (SDK or
    // lite); an X = not linked, and tapping it
    // starts the same link flow as the L2 tab —
    // it opens the Discord app, which must be
    // installed. Tapping a checkmark does nothing.
    SettingValueRow(
        icon = Icons.Filled.Person,
        title = "Discord",
        description = if (discordConnected) "Connected — friends show in the L2 panel" else "Tap to link — the Discord app must be installed",
        value = if (discordConnected) "✓ Connected" else "✕ Not connected",
        onClick = {
            if (!discordConnected) {
                DiscordSocial.beginLink(context)
            }
            // Connected: tapping does nothing.
        }
    )
    SettingValueRow(
        icon = Icons.Filled.Person,
        title = "Reset Discord",
        description = "Clear Rift's saved Discord login, tokens and friends — link over from scratch",
        value = if (discordResetArmed) "Tap again to confirm" else "Reset",
        onClick = {
            if (discordResetArmed) {
                DiscordSocial.resetDiscord(context)
                onDiscordResetArmedChange( false)
            } else {
                onDiscordResetArmedChange( true)
            }
        }
    )
}

@Composable
private fun ColumnScope.SettingsGamesPage(
    consoleDefaultEmulators: Map<String, String>,
    onConsoleDefaultEmulatorSelected: (GameSystem, String) -> Unit,
    consoleDriveModes: Map<String, ClusterTune.DriveMode>,
    onConsoleDriveModeSelected: (GameSystem, ClusterTune.DriveMode?) -> Unit,
    consoleArtwork: Map<String, String>,
    onChangeConsoleArtwork: (GameSystem) -> Unit,
    onScrapeConsoleArtwork: (GameSystem) -> Unit,
    onRemoveConsoleArtwork: (GameSystem) -> Unit,
    installedApps: List<com.overclocked.launcher.data.InstalledApp>,
    appGameOverrides: Map<String, Boolean>,
    gamesWidgetStyle: com.overclocked.launcher.data.GamesWidgetStyle,
    onGamesWidgetStyleChanged: (com.overclocked.launcher.data.GamesWidgetStyle) -> Unit,
    onOpenPlatforms: () -> Unit,
    romFolders: Map<String, List<String>>,
    parentRomFolder: String?,
    parentMatchedSystems: Set<String>,
    games: List<GameEntry>,
    onPickFolder: (GameSystem) -> Unit,
    onUnlinkFolder: (GameSystem, String) -> Unit,
    onPickParentFolder: () -> Unit,
    onUnlinkParentFolder: () -> Unit,
    droidDeckFolder: String?,
    droidDeckGameCount: Int,
    onPickDroidDeckFolder: () -> Unit,
    onRescan: () -> Unit,
    scanning: Boolean,
    accent: Color,
    showPerConsoleLinking: Boolean,
    onShowPerConsoleLinkingChange: (Boolean) -> Unit,
    romFoldersExpanded: Boolean,
    onRomFoldersExpandedChange: (Boolean) -> Unit,
    perConsoleExpanded: Boolean,
    onPerConsoleExpandedChange: (Boolean) -> Unit,
    gamesAppsDialogOpen: Boolean,
    onGamesAppsDialogOpenChange: (Boolean) -> Unit,
    platformsRowFocus: FocusRequester,
    restorePlatformsFocus: Boolean,
    onRestorePlatformsFocusChange: (Boolean) -> Unit
) {

    SettingSegmentedRow(
        icon = Icons.Filled.Star,
        title = "Games widget",
        description = "How the home Games widget shows your library",
        options = com.overclocked.launcher.data.GamesWidgetStyle.entries.map { it.label },
        selected = gamesWidgetStyle.label,
        onSelect = { label ->
            com.overclocked.launcher.data.GamesWidgetStyle.entries
                .firstOrNull { it.label == label }?.let(onGamesWidgetStyleChanged)
        }
    )
    SettingValueRow(
        icon = Icons.Filled.PlayArrow,
        title = "Games & apps",
        description = "Playtime only counts games. Review and toggle each app",
        value = "${installedApps.count { it.isGame(appGameOverrides) }} games",
        onClick = { onGamesAppsDialogOpenChange( true) }
    )
    SettingValueRow(
        icon = Icons.Filled.PlayArrow,
        title = "Platforms",
        description = "Manage linked platforms",
        value = if (romFolders.isEmpty()) "Manage platforms" else "${romFolders.size} linked",
        onClick = {
            onRestorePlatformsFocusChange( true)
            onOpenPlatforms()
        },
        modifier = Modifier.focusRequester(platformsRowFocus)
    )
    SettingValueRow(
        icon = Icons.Filled.List,
        title = "DroidDeck games folder",
        description = "Import DroidDeck's .steam files into Steam / PC",
        value = if (droidDeckFolder == null) "Pick folder" else "$droidDeckGameCount games",
        onClick = onPickDroidDeckFolder
    )
    // ROM folders — expands inline to the full linking UI.
    SettingExpandRow(
        icon = Icons.Filled.List,
        title = "ROM folders",
        description = "Link your ROM folder once, detect consoles",
        value = if (parentRomFolder != null) {
            "${parentMatchedSystems.size} systems detected"
        } else if (romFolders.isEmpty()) "None linked" else "${romFolders.size} linked",
        expanded = romFoldersExpanded,
        onClick = { onRomFoldersExpandedChange( !romFoldersExpanded) }
    )
    if (romFoldersExpanded) {
        Spacer(modifier = Modifier.height(8.dp))
        Card(
            colors = CardDefaults.cardColors(containerColor = com.overclocked.launcher.ui.components.GlassFill), border = com.overclocked.launcher.ui.theme.TileBorder,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "Link your ROM folder",
                    style = OverclockedTypography.titleMedium,
                    color = OverclockedColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Pick one folder. Your console subfolders are detected and linked automatically, and their games show up in the Games tab. Works with the standard ES-DE layout.",
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    parentRomFolder?.let { RomScanner.folderDisplayName(it) }
                        ?: "No folder linked yet.",
                    style = OverclockedTypography.bodyMedium,
                    color = LocalAccentColor.current
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onPickParentFolder,
                        colors = ButtonDefaults.buttonColors(containerColor = accent)
                    ) {
                        Text(
                            if (parentRomFolder != null) "Change folder" else "Link your ROM folder",
                            color = accent.readableOn(),
                            style = OverclockedTypography.labelLarge
                        )
                    }
                    if (parentRomFolder != null) {
                        Button(
                            onClick = onUnlinkParentFolder,
                            colors = ButtonDefaults.buttonColors(containerColor = OverclockedColors.CardElevated)
                        ) { Text("Unlink", color = OverclockedColors.TextPrimary, style = OverclockedTypography.labelLarge) }
                    }
                }
                if (parentRomFolder != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    if (parentMatchedSystems.isEmpty()) {
                        Text(
                            "No console folders detected in that folder yet. Check it holds one subfolder per system (ps2, switch, gc…), or link a single console folder below.",
                            style = OverclockedTypography.bodyMedium,
                            color = OverclockedColors.TextMuted
                        )
                    } else {
                        Text(
                            "Detected systems",
                            style = OverclockedTypography.labelMedium,
                            color = OverclockedColors.TextMuted
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(
                                parentMatchedSystems.mapNotNull { name ->
                                    runCatching { GameSystem.valueOf(name) }.getOrNull()
                                }.sortedBy { it.ordinal }
                            ) { system ->
                                val count = games.count { it.system == system }
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = OverclockedColors.CardElevated)
                                ) {
                                    Text(
                                        text = "${system.label} · $count games",
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        style = OverclockedTypography.labelMedium,
                                        color = OverclockedColors.TextPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        PillButton(
            text = if (showPerConsoleLinking) "Hide single-console linking" else "Link a single console folder instead (unusual layouts)",
            onClick = { onShowPerConsoleLinkingChange( !showPerConsoleLinking) },
            textColor = accent
        )
        if (showPerConsoleLinking) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Fallback for folders that do not follow the one-subfolder-per-system layout. An explicit link always wins over the parent folder.",
                style = OverclockedTypography.bodyMedium,
                color = OverclockedColors.TextMuted
            )
            Spacer(modifier = Modifier.height(8.dp))
            RomFolderList(
                romFolders = romFolders,
                onPickFolder = onPickFolder,
                onUnlinkFolder = onUnlinkFolder
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        PillButton(
            text = if (scanning) "Scanning…" else "Rescan all folders",
            onClick = onRescan,
            textColor = accent,
            enabled = !scanning
        )
    }
    // Per-console settings — expands inline to the full UI.
    SettingExpandRow(
        icon = Icons.Filled.Settings,
        title = "Per-console settings",
        description = "Default emulator, drive mode & artwork",
        value = "${GameSystem.romSystems.size + 1} consoles",
        expanded = perConsoleExpanded,
        onClick = { onPerConsoleExpandedChange( !perConsoleExpanded) }
    )
    if (perConsoleExpanded) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "Default emulator, drive mode, and artwork for each console's games. Tap a game to launch it with the default; a game's own remembered choices still win.",
            style = OverclockedTypography.bodyMedium,
            color = OverclockedColors.TextMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            (GameSystem.romSystems + GameSystem.PC).forEach { system ->
                val currentEmulator = system.offeredOrNull(consoleDefaultEmulators[system.name]) ?: system.defaultEmulator
                val currentMode = consoleDriveModes[system.name]
                Card(
                    colors = CardDefaults.cardColors(containerColor = com.overclocked.launcher.ui.components.GlassFill), border = com.overclocked.launcher.ui.theme.TileBorder,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                system.label,
                                style = OverclockedTypography.titleMedium,
                                color = OverclockedColors.TextPrimary
                            )
                            val artContext = LocalContext.current
                            val consoleArt = rememberArtworkBitmap(
                                artContext, consoleArtwork[system.name]
                            )
                            if (consoleArt != null) {
                                Image(
                                    bitmap = consoleArt,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            if (system == GameSystem.PC) "Default front-end" else "Default emulator",
                            style = com.overclocked.launcher.controlcenter.sans(12f, 800, OverclockedColors.TextMuted)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            (listOf(system.defaultEmulator) + system.alternates).forEach { emulator ->
                                val selected = emulator == currentEmulator
                                Card(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable { onConsoleDefaultEmulatorSelected(system, emulator) }.focusOutline(),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (selected) accent else Color(0xB324232B)
                                    ),
                                    shape = RoundedCornerShape(999.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
                                ) {
                                    Text(
                                        text = emulator,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        style = com.overclocked.launcher.controlcenter.sans(12.5f, 800, if (selected) accent.readableOn() else OverclockedColors.TextPrimary)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            "Drive mode",
                            style = com.overclocked.launcher.controlcenter.sans(12f, 800, OverclockedColors.TextMuted)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val defaultSelected = currentMode == null
                            Card(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onConsoleDriveModeSelected(system, null) }.focusOutline(),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (defaultSelected) accent else OverclockedColors.CardElevated
                                )
                            ) {
                                Text(
                                    text = "Default",
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    style = com.overclocked.launcher.controlcenter.sans(12.5f, 800, if (defaultSelected) accent.readableOn() else OverclockedColors.TextPrimary)
                                )
                            }
                            ClusterTune.DriveMode.entries.forEach { mode ->
                                val selected = currentMode == mode
                                Card(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable { onConsoleDriveModeSelected(system, mode) }.focusOutline(),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (selected) accent else Color(0xB324232B)
                                    ),
                                    shape = RoundedCornerShape(999.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
                                ) {
                                    Text(
                                        text = mode.label,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        style = com.overclocked.launcher.controlcenter.sans(12.5f, 800, if (selected) accent.readableOn() else OverclockedColors.TextPrimary)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            "Artwork",
                            style = com.overclocked.launcher.controlcenter.sans(12f, 800, OverclockedColors.TextMuted)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onChangeConsoleArtwork(system) },
                                colors = ButtonDefaults.buttonColors(containerColor = OverclockedColors.CardElevated)
                            ) { Text("Pick image", color = OverclockedColors.TextPrimary, style = OverclockedTypography.labelLarge) }
                            Button(
                                onClick = { onScrapeConsoleArtwork(system) },
                                colors = ButtonDefaults.buttonColors(containerColor = OverclockedColors.CardElevated)
                            ) { Text("Scrape", color = OverclockedColors.TextPrimary, style = OverclockedTypography.labelLarge) }
                            if (consoleArtwork[system.name] != null) {
                                Button(
                                    onClick = { onRemoveConsoleArtwork(system) },
                                    colors = ButtonDefaults.buttonColors(containerColor = OverclockedColors.CardElevated)
                                ) { Text("Remove", color = OverclockedColors.TextPrimary, style = OverclockedTypography.labelLarge) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.SettingsDownloadsPage(
    raScope: kotlinx.coroutines.CoroutineScope,
    context: android.content.Context
) {

    // B65: Downloads — split-screen (emulators |
    // drivers), direct GitHub APK downloads with
    // Play Store / official-site link-out fallback,
    // live versions (GitHub API + drivers.json,
    // cached 24h, Refresh button), GPU filter
    // chips, and a driver versions view. Rift
    // never hosts emulator APKs or driver files.
    val emuStates by DownloadsHub.emulatorStates(context)
        .collectAsState(initial = emptyMap())
    val driversCache by DownloadsHub.drivers(context)
        .collectAsState(initial = DriversCache(null, null, 0L, false))
    val gpuFilterKey by DownloadsHub.gpuFilter(context)
        .collectAsState(initial = GpuChip.THIS_DEVICE.key)
    // 0.5.6: update-alerts toggle (toast + Notification Center +
    // badge when a dev publishes a new emulator/driver release).
    val updateAlertsOn by UpdateAlerts.enabled(context).collectAsState(initial = true)
    // 0.5.7: shared GitHub budget state (honest rate-limit status)
    // and the daily check-time schedule.
    val githubBudget by GitHubBudget.stateFlow(context)
        .collectAsState(initial = GitHubBudget.BudgetState())
    val updateSchedule by UpdateSchedule.flow(context)
        .collectAsState(initial = UpdateSchedule.Schedule())
    var detectedGpu by remember { mutableStateOf<DetectedGpu?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    var downloadingEmuId by remember { mutableStateOf<String?>(null) }
    var emuProgress by remember { mutableStateOf(0f) }
    var driverDetail by remember { mutableStateOf<DriverEntry?>(null) }
    // B67: which catalogued emulators are already
    // installed (by package name) — drives the
    // green checkmark on their rows. Re-checked
    // on open and every time the app resumes, so
    // an emulator installed just now via the
    // auto-install flow shows up without a restart.
    var installedPkgs by remember { mutableStateOf<Set<String>>(emptySet()) }
    fun refreshInstalled() {
        installedPkgs = EmulatorCatalog.entries.flatMap {
            listOfNotNull(it.packageName, it.altPackageName)
        }.filter { pkg ->
            runCatching {
                context.packageManager.getPackageInfo(
                    pkg, PackageManager.PackageInfoFlags.of(0)
                )
            }.isSuccess
        }.toSet()
    }
    // Auto-fetch on open when stale + detect this
    // device's GPU once (drives the default chip).
    LaunchedEffect(Unit) {
        detectedGpu = GpuDetect.detect()
        refreshInstalled()
        DownloadsHub.refreshIfStale(context)
        // Opening Downloads clears the badge and runs the
        // update-alerts poll (60-min floor inside).
        UpdateAlerts.markSeen(context)
        UpdateAlerts.check(context)
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshInstalled()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val activeGen: String? = when (gpuFilterKey) {
        GpuChip.ALL.key -> null
        GpuChip.THIS_DEVICE.key -> detectedGpu?.gen
        else -> GpuChip.entries
            .firstOrNull { it.key == gpuFilterKey }?.gen
    }
    val visibleEmus = EmulatorCatalog.entries
        .filter { DownloadsHub.emulatorVisibleForGpu(it, activeGen) }
    val hiddenPcCount = EmulatorCatalog.entries.size - visibleEmus.size
    val allDrivers = driversCache.drivers.orEmpty()
    val visibleDrivers = allDrivers
        .filter { DownloadsHub.driverMatchesGpu(it, activeGen) }
    val lastFetchAt = maxOf(
        emuStates.values.maxOfOrNull { it.fetchedAt } ?: 0L,
        driversCache.fetchedAt
    )
    val statusText = when {
        refreshing -> "Checking GitHub…"
        githubBudget.exhausted() ->
            "GitHub rate limit reached — versions refresh at ${formatClockTime(githubBudget.resetAtMs)}. Showing cached versions."
        emuStates.isEmpty() && driversCache.drivers == null ->
            if (driversCache.error) "Couldn't reach GitHub or overclockedhq.com — check the connection, then tap Refresh."
            else "No versions fetched yet."
        else -> "Versions updated ${formatDownloadAgo(lastFetchAt)}" +
            (if (emuStates.values.any { it.error } || driversCache.error) " · some cached" else "") +
            (driversCache.checked?.let { " · site data checked $it" } ?: "")
    }
    val thisDeviceLabel = when {
        detectedGpu == null -> "This device"
        else -> "This device · ${detectedGpu?.label?.replace(" (TM)", "")}"
    }
    Text(
        "Tap an emulator to download its APK straight from GitHub — the system installer opens when it's done. Play Store and official-site rows open in your browser instead. Drivers open a versions list; zips save to Downloads/Rift for your emulator to import.",
        style = OverclockedTypography.bodyMedium,
        color = OverclockedColors.TextMuted,
        modifier = Modifier.padding(bottom = 12.dp)
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "Update alerts",
                style = OverclockedTypography.titleSmall,
                color = OverclockedColors.TextPrimary
            )
            Text(
                "Toast when an emulator or GPU driver publishes a new release on GitHub",
                style = OverclockedTypography.bodySmall,
                color = OverclockedColors.TextMuted
            )
        }
        androidx.compose.material3.Switch(
            checked = updateAlertsOn,
            onCheckedChange = { on -> raScope.launch { UpdateAlerts.setEnabled(context, on) } }
        )
    }
    // 0.5.7: daily background check time (both update workers).
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Text(
            "Daily check time",
            style = OverclockedTypography.titleSmall,
            color = OverclockedColors.TextPrimary
        )
        Text(
            "When the daily background checks run. Launch and Downloads checks stay immediate; a custom time is approximate.",
            style = OverclockedTypography.bodySmall,
            color = OverclockedColors.TextMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        com.overclocked.launcher.ui.components.SegTrack {
            com.overclocked.launcher.ui.components.SegPill(
                "Automatic", updateSchedule.mode == UpdateSchedule.Mode.AUTO,
                onClick = {
                    raScope.launch {
                        UpdateSchedule.setSchedule(
                            context, updateSchedule.copy(mode = UpdateSchedule.Mode.AUTO)
                        )
                    }
                }
            )
            com.overclocked.launcher.ui.components.SegPill(
                "Custom", updateSchedule.mode == UpdateSchedule.Mode.CUSTOM,
                onClick = {
                    raScope.launch {
                        UpdateSchedule.setSchedule(
                            context, updateSchedule.copy(mode = UpdateSchedule.Mode.CUSTOM)
                        )
                    }
                }
            )
        }
        if (updateSchedule.mode == UpdateSchedule.Mode.CUSTOM) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Around ${formatScheduleTime(updateSchedule.hour, updateSchedule.minute)}",
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = {
                    raScope.launch {
                        UpdateSchedule.setSchedule(
                            context,
                            updateSchedule.copy(hour = (updateSchedule.hour + 23) % 24)
                        )
                    }
                }) { Text("Hour −", style = OverclockedTypography.labelLarge, color = LocalAccentColor.current) }
                TextButton(onClick = {
                    raScope.launch {
                        UpdateSchedule.setSchedule(
                            context,
                            updateSchedule.copy(hour = (updateSchedule.hour + 1) % 24)
                        )
                    }
                }) { Text("Hour +", style = OverclockedTypography.labelLarge, color = LocalAccentColor.current) }
                TextButton(onClick = {
                    raScope.launch {
                        UpdateSchedule.setSchedule(
                            context,
                            updateSchedule.copy(minute = (updateSchedule.minute + 15) % 60)
                        )
                    }
                }) { Text("Min +15", style = OverclockedTypography.labelLarge, color = LocalAccentColor.current) }
            }
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = {
            if (!refreshing) raScope.launch {
                refreshing = true
                // 0.5.7: one shared poll — refreshAll's forced
                // emulator refresh runs the catalog poll, which
                // also raises update alerts.
                DownloadsHub.refreshAll(context, force = true)
                refreshing = false
            }
        }) {
            Icon(
                Icons.Filled.Refresh,
                contentDescription = null,
                tint = LocalAccentColor.current,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Refresh", style = OverclockedTypography.labelLarge, color = LocalAccentColor.current)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(statusText, style = OverclockedTypography.bodySmall, color = OverclockedColors.TextMuted)
    }
    // GPU filter — chips, same pill style as the
    // library tabs. "This device" auto-detects the
    // GPU and pre-selects it; "All" clears it.
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        com.overclocked.launcher.ui.components.SegTrack {
            GpuChip.entries.forEach { chip ->
                val label = if (chip == GpuChip.THIS_DEVICE) thisDeviceLabel else chip.label
                com.overclocked.launcher.ui.components.SegPill(
                    label, gpuFilterKey == chip.key,
                    onClick = { raScope.launch { DownloadsHub.setGpuFilter(context, chip.key) } }
                )
            }
        }
    }
    // Split-screen: emulators on one side, drivers
    // beside them. Plain Columns (not lazy) — the
    // page itself scrolls.
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "Emulators",
                style = OverclockedTypography.labelMedium,
                color = OverclockedColors.TextMuted,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            visibleEmus.forEach { entry ->
                val state = emuStates[entry.id]
                val fallbackLabel = when {
                    entry.fallbackUrl.contains("play.google.com") -> "Play Store"
                    entry.fallbackUrl.contains("github.com") -> "GitHub"
                    else -> "Official site"
                }
                val trailing = when {
                    downloadingEmuId == entry.id ->
                        if (emuProgress >= 0f) "${(emuProgress * 100).toInt()}%" else "…"
                    state != null -> state.tag
                    entry.hasDirectDownload -> "Direct"
                    else -> fallbackLabel
                }
                DownloadRow(
                    title = entry.name,
                    description = entry.systems +
                        (if (entry.pcOnly) " · PC only" else "") +
                        (entry.note?.let { " · $it" } ?: ""),
                    trailing = trailing,
                    icon = if (entry.hasDirectDownload) Icons.Filled.KeyboardArrowDown else Icons.Filled.ExitToApp,
                    logoRes = entry.logoRes,
                    installed = (entry.packageName != null && installedPkgs.contains(entry.packageName)) ||
                        (entry.altPackageName != null && installedPkgs.contains(entry.altPackageName)),
                    onClick = {
                        if (!entry.hasDirectDownload) {
                            com.overclocked.launcher.ui.components.openExternalUrl(context, entry.fallbackUrl)
                        } else if (downloadingEmuId == null) {
                            raScope.launch {
                                downloadingEmuId = entry.id
                                emuProgress = 0f
                                val file = DownloadsHub.downloadEmulatorApk(context, entry) { done, total ->
                                    emuProgress = if (total > 0) done.toFloat() / total.toFloat() else -1f
                                }
                                downloadingEmuId = null
                                if (file == null) {
                                    Toast.makeText(context, "Couldn't download ${entry.name} — check the connection and try again", Toast.LENGTH_LONG).show()
                                } else {
                                    when (DownloadsHub.installApk(context, file)) {
                                        AppUpdate.InstallResult.Started -> Unit
                                        AppUpdate.InstallResult.NeedsUnknownSources ->
                                            Toast.makeText(context, "Allow Rift to install apps (system Settings), then tap ${entry.name} again", Toast.LENGTH_LONG).show()
                                        AppUpdate.InstallResult.Failed ->
                                            Toast.makeText(context, "Couldn't open the installer for ${entry.name}", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        }
                    }
                )
            }
            if (hiddenPcCount > 0) {
                Text(
                    "$hiddenPcCount PC-only emulators hidden by this GPU filter",
                    style = OverclockedTypography.bodySmall,
                    color = OverclockedColors.TextMuted,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "Drivers",
                style = OverclockedTypography.labelMedium,
                color = OverclockedColors.TextMuted,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            if (driversCache.drivers == null) {
                Text(
                    if (driversCache.error) "Couldn't load the driver list — check the connection, then tap Refresh."
                    else "Loading driver list…",
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted
                )
            } else {
                visibleDrivers.forEach { driver ->
                    DownloadRow(
                        title = driver.name,
                        description = "${driver.type} · ${driver.maintainer}",
                        trailing = driver.gens.joinToString(" · "),
                        icon = Icons.Filled.ExitToApp,
                        onClick = { driverDetail = driver }
                    )
                }
                if (allDrivers.size > visibleDrivers.size) {
                    Text(
                        "${allDrivers.size - visibleDrivers.size} drivers don't list this GPU",
                        style = OverclockedTypography.bodySmall,
                        color = OverclockedColors.TextMuted,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                Text(
                    "Tapping a driver shows its versions — pick the build for your GPU. Rift can't set another app's driver; import the zip in your emulator's driver manager.",
                    style = OverclockedTypography.bodySmall,
                    color = OverclockedColors.TextMuted,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
    if (driverDetail != null) {
        DriverVersionsDialog(
            driver = driverDetail!!,
            siteChecked = driversCache.checked,
            liveTags = driversCache.liveTags[driverDetail!!.id].orEmpty(),
            onClose = { driverDetail = null }
        )
    }
}

@Composable
private fun ColumnScope.SettingsDataPage(
    dataFolderUri: String?,
    onOpenSetup: () -> Unit,
    dataFolderPicker: androidx.activity.compose.ManagedActivityResultLauncher<android.net.Uri?, android.net.Uri?>
) {

    SettingValueRow(
        icon = Icons.Filled.AccountCircle,
        title = "Permissions & setup",
        description = "Re-run the setup wizard",
        value = "Open",
        onClick = onOpenSetup
    )
    // Launcher data folder (v0.1.8, item 8): where
    // scraped images and launcher files live.
    // Changeable any time; existing art keeps
    // working (it stays where it was scraped to).
    // v0.2.2 settings polish: this row used to sit
    // nested inside the Games page's ROM-folders
    // block, where its page check could never be
    // true — it never rendered. It lives under
    // Data & setup now, where it belongs.
    SettingValueRow(
        icon = Icons.Filled.Place,
        title = "Launcher data folder",
        description = "Where scraped images and files live",
        value = LauncherDataFolder.displayName(dataFolderUri) ?: "Internal storage",
        onClick = { dataFolderPicker.launch(null) }
    )
}

@Composable
private fun ColumnScope.SettingsAboutPage(
    repository: LauncherRepository?,
    updateAutoDownload: Boolean,
    onUpdateAutoDownloadConsumed: () -> Unit,
    onUpdateAvailable: (tag: String, versionCode: Int?) -> Unit
) {

    com.overclocked.launcher.ui.components.AboutCard()
    // v0.4.2: Updates section — daily check toggle,
    // manual check, and the in-launcher download.
    if (repository != null) {
        Spacer(modifier = Modifier.height(12.dp))
        com.overclocked.launcher.ui.components.UpdatesCard(
            repository = repository,
            autoDownload = updateAutoDownload,
            onAutoDownloadConsumed = onUpdateAutoDownloadConsumed,
            onUpdateAvailable = onUpdateAvailable
        )
    }
}

@Composable
private fun SettingsDialogs(
    userName: String,
    onUserNameChanged: (String) -> Unit,
    uiScale: Float,
    onUiScaleChanged: (Float) -> Unit,
    accentArgb: Int,
    onAccentChanged: (Int) -> Unit,
    homeBackground: HomeBackground,
    lockBackground: HomeBackground,
    onBuiltInBackgroundSelected: (BuiltInBackground) -> Unit,
    onPickBackgroundImage: () -> Unit,
    onRemoveCustomBackground: () -> Unit,
    onPickBackgroundGif: () -> Unit,
    onRemoveBackgroundGif: () -> Unit,
    onStockBackgroundSelected: (String, BackgroundTarget) -> Unit,
    quickSettingsToggles: List<String>,
    onQuickSettingsTogglesChanged: (List<String>) -> Unit,
    focusOutlineArgb: Int?,
    onFocusOutlineColorChanged: (Int?) -> Unit,
    installedApps: List<com.overclocked.launcher.data.InstalledApp>,
    appGameOverrides: Map<String, Boolean>,
    onSetAppGame: (String, Boolean?) -> Unit,
    focusOutlineStyle: FocusOutlineStyle,
    onFocusOutlineStyleChanged: (FocusOutlineStyle) -> Unit,
    steamGridDbKey: String,
    onSteamGridDbKeyChanged: (String) -> Unit,
    onTestApiKey: (String, (SteamGridDb.KeyCheck) -> Unit) -> Unit,
    metadataCreds: MetadataCredentials,
    onMetadataCredsChanged: (MetadataCredentials) -> Unit,
    steamId64: String,
    steamDisplayName: String,
    onSteamSignedIn: (String) -> Unit,
    onSteamSelfName: (String) -> Unit,
    onSteamSignOut: () -> Unit,
    dockOpacity: Float,
    onDockOpacityChanged: (Float) -> Unit,
    tileOpacity: Float,
    onTileOpacityChanged: (Float) -> Unit,
    lockScreenWidgets: List<HomeWidget>,
    onLockScreenWidgetsChanged: (List<HomeWidget>) -> Unit,
    accent: Color,
    profileDialogOpen: Boolean,
    onProfileDialogOpenChange: (Boolean) -> Unit,
    uiSizeDialogOpen: Boolean,
    onUiSizeDialogOpenChange: (Boolean) -> Unit,
    accentCustomDialogOpen: Boolean,
    onAccentCustomDialogOpenChange: (Boolean) -> Unit,
    backgroundDialogOpen: Boolean,
    onBackgroundDialogOpenChange: (Boolean) -> Unit,
    previewWallpaper: StockWallpaper?,
    onPreviewWallpaperChange: (StockWallpaper?) -> Unit,
    applyTarget: BackgroundTarget,
    onApplyTargetChange: (BackgroundTarget) -> Unit,
    acceptFocus: FocusRequester,
    firstWallpaperFocus: FocusRequester,
    previewWallpaperFocus: FocusRequester,
    quickTogglesDialogOpen: Boolean,
    onQuickTogglesDialogOpenChange: (Boolean) -> Unit,
    lockWidgetsDialogOpen: Boolean,
    onLockWidgetsDialogOpenChange: (Boolean) -> Unit,
    outlineDialogOpen: Boolean,
    onOutlineDialogOpenChange: (Boolean) -> Unit,
    gamesAppsDialogOpen: Boolean,
    onGamesAppsDialogOpenChange: (Boolean) -> Unit,
    apiKeyDialogOpen: Boolean,
    onApiKeyDialogOpenChange: (Boolean) -> Unit,
    metadataDialogSource: String?,
    onMetadataDialogSourceChange: (String?) -> Unit,
    steamSignInDialogOpen: Boolean,
    onSteamSignInDialogOpenChange: (Boolean) -> Unit,
    raSignInDialogOpen: Boolean,
    onRaSignInDialogOpenChange: (Boolean) -> Unit,
    raUsername: String?,
    raScope: kotlinx.coroutines.CoroutineScope,
    context: android.content.Context,
    dockOpacityDialogOpen: Boolean,
    onDockOpacityDialogOpenChange: (Boolean) -> Unit,
    tileOpacityDialogOpen: Boolean,
    onTileOpacityDialogOpenChange: (Boolean) -> Unit
) {
if (profileDialogOpen) {
        var draft by remember { mutableStateOf(userName) }
        AlertDialog(
            onDismissRequest = { onProfileDialogOpenChange( false) },
            title = { Text("Profile name", color = OverclockedColors.TextPrimary, style = OverclockedTypography.headlineSmall) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "Your profile name for this device. The home screen greets you with it, e.g. “Hello, Christopher”.",
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextMuted
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        label = { Text("Pick a display name", color = OverclockedColors.TextMuted) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = OverclockedColors.TextPrimary,
                            unfocusedTextColor = OverclockedColors.TextPrimary,
                            focusedBorderColor = accent,
                            unfocusedBorderColor = OverclockedColors.CardElevated,
                            cursorColor = accent
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUserNameChanged(draft)
                    onProfileDialogOpenChange( false)
                }) { Text("Save", color = accent, style = OverclockedTypography.labelLarge) }
            },
            dismissButton = {
                TextButton(onClick = { onProfileDialogOpenChange( false) }) {
                    Text("Cancel", color = OverclockedColors.TextMuted, style = OverclockedTypography.labelLarge)
                }
            },
            containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
        )
    }

    if (uiSizeDialogOpen) {
        var draft by remember { mutableStateOf(uiScale) }
        val displayPercent = (draft / LauncherRepository.DEFAULT_UI_SCALE * 100).toInt()
        AlertDialog(
            onDismissRequest = { onUiSizeDialogOpenChange( false) },
            title = { Text("UI size", color = OverclockedColors.TextPrimary, style = OverclockedTypography.headlineSmall) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "Makes the whole launcher bigger or smaller. Tiles, text, dock and drawer together. Standard (100%) is 90%. The best fit for this screen.",
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "$displayPercent%",
                        style = OverclockedTypography.titleMedium,
                        color = OverclockedColors.TextPrimary
                    )
                    Slider(
                        value = draft,
                        onValueChange = { draft = it },
                        valueRange = LauncherRepository.MIN_UI_SCALE..LauncherRepository.MAX_UI_SCALE,
                        steps = 7,
                        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
                    )
                    PillButton(
                        text = "Reset to standard",
                        onClick = { draft = LauncherRepository.DEFAULT_UI_SCALE },
                        textColor = accent
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUiScaleChanged(draft)
                    onUiSizeDialogOpenChange( false)
                }) { Text("Save", color = accent, style = OverclockedTypography.labelLarge) }
            },
            dismissButton = {
                TextButton(onClick = { onUiSizeDialogOpenChange( false) }) {
                    Text("Cancel", color = OverclockedColors.TextMuted, style = OverclockedTypography.labelLarge)
                }
            },
            containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
        )
    }

    if (dockOpacityDialogOpen) {
        var draft by remember { mutableStateOf(dockOpacity) }
        AlertDialog(
            onDismissRequest = { onDockOpacityDialogOpenChange( false) },
            title = { Text("Dock transparency", color = OverclockedColors.TextPrimary, style = OverclockedTypography.headlineSmall) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "How see-through the bottom dock is: 100% is fully solid, lower values let the home screen show through. Applies to the dock and its hidden-strip state.",
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "${(draft * 100).toInt()}%",
                        style = OverclockedTypography.titleMedium,
                        color = OverclockedColors.TextPrimary
                    )
                    Slider(
                        value = draft,
                        onValueChange = { draft = it },
                        valueRange = 0.25f..1f,
                        steps = 14,
                        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
                    )
                    TextButton(onClick = { draft = 1f }) {
                        Text("Reset to solid", style = OverclockedTypography.labelMedium, color = accent)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onDockOpacityChanged(draft)
                    onDockOpacityDialogOpenChange( false)
                }) { Text("Save", color = accent, style = OverclockedTypography.labelLarge) }
            },
            dismissButton = {
                TextButton(onClick = { onDockOpacityDialogOpenChange( false) }) {
                    Text("Cancel", color = OverclockedColors.TextMuted, style = OverclockedTypography.labelLarge)
                }
            },
            containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
        )
    }

    // Tile transparency (v0.1.7, item 9): same slider as the dock, but
    // the full range — 100% fully solid, 0% fully see-through. Applies
    // ONLY to tile backgrounds (home / Games-tab tiles); screens,
    // sheets and dialogs are never affected.
    if (tileOpacityDialogOpen) {
        var draft by remember { mutableStateOf(tileOpacity) }
        AlertDialog(
            onDismissRequest = { onTileOpacityDialogOpenChange( false) },
            title = { Text("Tile transparency", color = OverclockedColors.TextPrimary, style = OverclockedTypography.headlineSmall) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "How see-through the tiles are: 100% is fully solid, 0% is fully transparent, and anything in between shows the background through the tile. Applies to home-screen and Games-tab tiles only; full screens and sheets always stay solid.",
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "${(draft * 100).toInt()}%",
                        style = OverclockedTypography.titleMedium,
                        color = OverclockedColors.TextPrimary
                    )
                    Slider(
                        value = draft,
                        onValueChange = { draft = it },
                        valueRange = 0f..1f,
                        steps = 19,
                        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
                    )
                    TextButton(onClick = { draft = 1f }) {
                        Text("Reset to solid", style = OverclockedTypography.labelMedium, color = accent)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onTileOpacityChanged(draft)
                    onTileOpacityDialogOpenChange( false)
                }) { Text("Save", color = accent, style = OverclockedTypography.labelLarge) }
            },
            dismissButton = {
                TextButton(onClick = { onTileOpacityDialogOpenChange( false) }) {
                    Text("Cancel", color = OverclockedColors.TextMuted, style = OverclockedTypography.labelLarge)
                }
            },
            containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
        )
    }

    // v0.2.2 settings polish: the accent swatches live inline in the
    // detail pane now (one row, custom picker at the end) — this dialog
    // is only the custom RGB picker.
    if (accentCustomDialogOpen) {
        AlertDialog(
            onDismissRequest = { onAccentCustomDialogOpenChange( false) },
            title = { Text("Custom accent color", color = OverclockedColors.TextPrimary, style = OverclockedTypography.headlineSmall) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    val current = Color(accentArgb)
                    ColorSlider("Red", current.red) { r -> onAccentChanged(Color(r, current.green, current.blue).toArgb()) }
                    ColorSlider("Green", current.green) { g -> onAccentChanged(Color(current.red, g, current.blue).toArgb()) }
                    ColorSlider("Blue", current.blue) { b -> onAccentChanged(Color(current.red, current.green, b).toArgb()) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "#%06X".format(accentArgb and 0xFFFFFF),
                            style = OverclockedTypography.labelMedium,
                            color = OverclockedColors.TextMuted
                        )
                        TextButton(onClick = { onAccentChanged(LauncherRepository.DEFAULT_ACCENT_ARGB) }) {
                            Text("Reset to Overclocked pink", style = OverclockedTypography.labelMedium, color = accent)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { onAccentCustomDialogOpenChange( false) }) { Text("Done", color = accent, style = OverclockedTypography.labelLarge) }
            },
            containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
        )
    }

    if (gamesAppsDialogOpen) {
        GamesAppsDialog(
            apps = installedApps,
            overrides = appGameOverrides,
            onSet = onSetAppGame,
            onDismiss = { onGamesAppsDialogOpenChange( false) }
        )
    }

    if (outlineDialogOpen) {
        AlertDialog(
            onDismissRequest = { onOutlineDialogOpenChange( false) },
            title = { Text("Focus outline", color = OverclockedColors.TextPrimary, style = OverclockedTypography.headlineSmall) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "The outline drawn around the focused tile, dock item, or drawer item. Instead of the old light wash covering the whole tile. Pick a color, or follow the accent, and choose how much of the item it covers.",
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextMuted
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        "Outline color",
                        style = OverclockedTypography.titleMedium,
                        color = OverclockedColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    // v0.2.2 settings polish: one row of swatches,
                    // like the accent row — the old rows of 4
                    // overflowed the narrow dialog and clipped the
                    // last swatches off-screen (v0.1.10, item 5).
                    AccentSwatchRow(
                        selectedArgb = focusOutlineArgb ?: -1,
                        onSelect = { argb -> onFocusOutlineColorChanged(argb) },
                        onCustomClick = { /* no custom swatch here — the RGB sliders below cover custom colors */ },
                        showCustom = false
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val outlineColor = focusOutlineArgb?.let { Color(it) } ?: Color(accentArgb)
                    ColorSlider("Red", outlineColor.red) { r ->
                        onFocusOutlineColorChanged(
                            Color(r, outlineColor.green, outlineColor.blue).toArgb()
                        )
                    }
                    ColorSlider("Green", outlineColor.green) { g ->
                        onFocusOutlineColorChanged(
                            Color(outlineColor.red, g, outlineColor.blue).toArgb()
                        )
                    }
                    ColorSlider("Blue", outlineColor.blue) { b ->
                        onFocusOutlineColorChanged(
                            Color(outlineColor.red, outlineColor.green, b).toArgb()
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            focusOutlineArgb?.let { "#%06X".format(it and 0xFFFFFF) } ?: "Following accent",
                            style = com.overclocked.launcher.controlcenter.sans(12.5f, 700, OverclockedColors.TextMuted)
                        )
                        PillButton(
                            text = "Follow accent",
                            onClick = { onFocusOutlineColorChanged(null) },
                            textColor = accent
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        "Outline style",
                        style = OverclockedTypography.titleMedium,
                        color = OverclockedColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    // v0.2.2 settings polish: segmented pill instead
                    // of the radio list.
                    SegmentedPill(
                        options = FocusOutlineStyle.entries.map { it.label },
                        selected = focusOutlineStyle.label,
                        onSelect = { label ->
                            FocusOutlineStyle.entries.firstOrNull { it.label == label }
                                ?.let(onFocusOutlineStyleChanged)
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Full draws a complete rounded outline; Corners only draws corner brackets; Partial draws just the top and bottom edges.",
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextMuted
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { onOutlineDialogOpenChange( false) }) { Text("Done", color = accent, style = OverclockedTypography.labelLarge) }
            },
            containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
        )
    }

    // B70: backgrounds picker, reworked. The B69 picker was a narrow
    // AlertDialog whose stock grid scrolled inside a scrolling column,
    // and its separate full-screen preview pushed the "Use this
    // wallpaper" button below the landscape screen edge, so there was
    // no way to accept a wallpaper on-device. This is one wide split
    // dialog instead — almost double the old width:
    //   LEFT: the whole list as ONE LazyColumn from top to bottom
    //     (stock wallpapers, colors, custom image/GIF, notes) — no
    //     nested scroll anywhere (nested scrolling lists are what
    //     crashed Wave 1 in B43/B44).
    //   RIGHT: live previews of the selected wallpaper — home AND
    //     lock screen — plus the Both / Home only / Lock only
    //     choice and the Accept button, pinned at the bottom so it
    //     can never scroll or clip off-screen.
    // Selecting a wallpaper only updates the previews; Accept applies.
    // 0.5.0: stock wallpapers download on demand. The list comes from
    // the manifest (bundled copy first, then the hosted one); the
    // downloaded set re-resolves after every download / delete.
    val stockWallpapers by StockWallpapers.catalog.collectAsState()
    val stockRevision by StockWallpapers.revision.collectAsState()
    val wallpaperScope = rememberCoroutineScope()
    val wallpaperProgress = remember { androidx.compose.runtime.mutableStateMapOf<String, Float>() }
    var wallpaperDeleteTarget by remember { mutableStateOf<StockWallpaper?>(null) }
    var wallpaperDownloadFailed by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(backgroundDialogOpen) {
        if (backgroundDialogOpen || stockWallpapers.isEmpty()) StockWallpapers.refresh(context.applicationContext)
    }
    val downloadedWallpapers by androidx.compose.runtime.produceState(emptyMap<String, String>(), stockWallpapers, stockRevision) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            stockWallpapers.mapNotNull { w -> StockWallpapers.localLocation(context, w.id)?.let { w.id to it } }.toMap()
        }
    }
    wallpaperDeleteTarget?.let { target ->
        com.overclocked.launcher.ui.components.DeleteWallpaperDialog(
            label = target.label,
            onConfirm = {
                wallpaperDeleteTarget = null
                wallpaperScope.launch { StockWallpapers.delete(context.applicationContext, target.id) }
            },
            onDismiss = { wallpaperDeleteTarget = null }
        )
    }
    wallpaperDownloadFailed?.let { label ->
        LaunchedEffect(label) {
            android.widget.Toast.makeText(context, "Could not download $label. Check your connection and try again.", android.widget.Toast.LENGTH_LONG).show()
            wallpaperDownloadFailed = null
        }
    }
    if (backgroundDialogOpen) {
        // The background the previews show: the wallpaper being
        // browsed, or the current home background once a color or
        // custom pick clears the preview selection.
        val previewBackground = previewWallpaper?.let {
            HomeBackground(gifUri = it.stockUri)
        } ?: homeBackground
        LaunchedEffect(backgroundDialogOpen) {
            if (backgroundDialogOpen) {
                onPreviewWallpaperChange(stockWallpapers.firstOrNull {
                    it.stockUri == StockWallpapers.normalize(homeBackground.gifUri)
                } ?: stockWallpapers.firstOrNull())
                onApplyTargetChange(BackgroundTarget.BOTH)
                firstWallpaperFocus.requestFocus()
            }
        }
        HouseDialog(
            onDismissRequest = { onBackgroundDialogOpenChange( false) },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .fillMaxHeight(0.95f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(com.overclocked.launcher.ui.components.SheetGlass)
                    .padding(20.dp)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    // ---- LEFT: the list, one continuous scroll ----
                    LazyColumn(
                        modifier = Modifier
                            .weight(0.55f)
                            .fillMaxHeight()
                    ) {
                        item {
                            Text(
                                "Home background",
                                color = OverclockedColors.TextPrimary,
                                style = OverclockedTypography.headlineSmall
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "Applies to the home screen and the Games tab. Other screens keep the default dark background.",
                                style = OverclockedTypography.bodyMedium,
                                color = OverclockedColors.TextMuted
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                "Stock live wallpapers",
                                style = OverclockedTypography.titleMedium,
                                color = OverclockedColors.TextPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                StockWallpapers.CREDIT + ". Download the ones you want; they stay on this device.",
                                style = OverclockedTypography.bodyMedium,
                                color = OverclockedColors.TextMuted
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        items(stockWallpapers.chunked(2)) { pair ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                pair.forEach { wallpaper ->
                                    val isApplied = StockWallpapers.normalize(homeBackground.gifUri) == wallpaper.stockUri
                                    val isPreviewing = previewWallpaper == wallpaper
                                    val location = downloadedWallpapers[wallpaper.id]
                                    StockWallpaperTile(
                                        wallpaper = wallpaper,
                                        downloaded = location != null,
                                        progress = wallpaperProgress[wallpaper.id],
                                        isApplied = isApplied,
                                        isPreviewing = isPreviewing,
                                        onPreview = { onPreviewWallpaperChange( wallpaper) },
                                        onDownload = {
                                            if (wallpaper.id !in wallpaperProgress) {
                                                wallpaperProgress[wallpaper.id] = 0f
                                                wallpaperScope.launch {
                                                    val ok = StockWallpapers.download(context.applicationContext, wallpaper) { p ->
                                                        wallpaperProgress[wallpaper.id] = p
                                                    }
                                                    wallpaperProgress.remove(wallpaper.id)
                                                    if (!ok) wallpaperDownloadFailed = wallpaper.label
                                                    onPreviewWallpaperChange( wallpaper)
                                                }
                                            }
                                        },
                                        onSet = {
                                            onPreviewWallpaperChange( wallpaper)
                                            acceptFocus.requestFocus()
                                        },
                                        onDelete = { wallpaperDeleteTarget = wallpaper },
                                        liveContent = location?.let { loc ->
                                            { AnimatedGifView(uriString = loc, modifier = Modifier.fillMaxSize()) }
                                        },
                                        tileModifier = Modifier
                                            .then(
                                                if (wallpaper == stockWallpapers.first()) Modifier.focusRequester(firstWallpaperFocus)
                                                else Modifier
                                            )
                                            .then(
                                                if (isPreviewing) Modifier.focusRequester(previewWallpaperFocus)
                                                else Modifier
                                            ),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                        item {
                            // Built-in colors — tap applies immediately
                            // to both screens (and clears any lock
                            // override), like before.
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                BuiltInBackground.entries.forEach { bg ->
                                    val color = Color(bg.argb)
                                    val selected = homeBackground.customImageUri == null &&
                                        homeBackground.gifUri == null && homeBackground.builtIn == bg
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        // Square swatch with a hairline frame
                                        // so each color reads as a polished
                                        // tile, not a bare jagged circle.
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(color)
                                                .border(
                                                    if (selected) 2.dp else 1.dp,
                                                    if (selected) Color.White else Color.White.copy(alpha = 0.14f),
                                                    RoundedCornerShape(10.dp)
                                                )
                                                .clickable {
                                                    onBuiltInBackgroundSelected(bg)
                                                    onPreviewWallpaperChange( null)
                                                }.focusOutline(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (selected) {
                                                Text("✓", style = com.overclocked.launcher.controlcenter.sans(14f, 800, Color.White))
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(5.dp))
                                        Text(
                                            bg.label,
                                            style = com.overclocked.launcher.controlcenter.sans(
                                                11f, 700,
                                                if (selected) OverclockedColors.TextPrimary else OverclockedColors.TextMuted
                                            )
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onPickBackgroundImage(); onBackgroundDialogOpenChange( false) },
                                    colors = ButtonDefaults.buttonColors(containerColor = OverclockedColors.CardElevated)
                                ) {
                                    Text(
                                        if (homeBackground.customImageUri != null) "Change custom image" else "Use a custom image",
                                        color = OverclockedColors.TextPrimary,
                                        style = OverclockedTypography.labelLarge
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onPickBackgroundGif(); onBackgroundDialogOpenChange( false) },
                                    colors = ButtonDefaults.buttonColors(containerColor = OverclockedColors.CardElevated)
                                ) {
                                    Text(
                                        if (homeBackground.gifUri != null) "Change live wallpaper (GIF)" else "Live wallpaper (animated GIF)",
                                        color = OverclockedColors.TextPrimary,
                                        style = OverclockedTypography.labelLarge
                                    )
                                }
                                if (homeBackground.gifUri != null) {
                                    Button(
                                        onClick = { onRemoveBackgroundGif() },
                                        colors = ButtonDefaults.buttonColors(containerColor = OverclockedColors.CardElevated)
                                    ) { Text("Remove GIF", color = OverclockedColors.TextPrimary, style = OverclockedTypography.labelLarge) }
                                }
                                if (homeBackground.customImageUri != null) {
                                    Button(
                                        onClick = { onRemoveCustomBackground() },
                                        colors = ButtonDefaults.buttonColors(containerColor = OverclockedColors.CardElevated)
                                    ) { Text("Remove image", color = OverclockedColors.TextPrimary, style = OverclockedTypography.labelLarge) }
                                }
                            }
                            // Active-wallpaper note, scope-aware (B70).
                            val homeLabel = stockWallpaperLabelFor(homeBackground.gifUri)
                            val lockLabel = stockWallpaperLabelFor(lockBackground.gifUri)
                            if (homeLabel != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    "\"$homeLabel\" by Simon Vu is active ${
                                        if (lockLabel == homeLabel) "on your home and lock screen"
                                        else "on your home screen"
                                    }.",
                                    style = OverclockedTypography.bodyMedium,
                                    color = OverclockedColors.TextMuted
                                )
                            }
                            if (lockLabel != null && lockLabel != homeLabel) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    "\"$lockLabel\" by Simon Vu is active on your lock screen.",
                                    style = OverclockedTypography.bodyMedium,
                                    color = OverclockedColors.TextMuted
                                )
                            }
                            if (homeLabel == null && lockLabel == null && homeBackground.gifUri != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    "Live wallpaper active. The GIF plays behind the home screen and the Games tab.",
                                    style = OverclockedTypography.bodyMedium,
                                    color = OverclockedColors.TextMuted
                                )
                            }
                            if (homeBackground.customImageUri != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    "A custom image is set. It shows behind the home screen and the Games tab.",
                                    style = OverclockedTypography.bodyMedium,
                                    color = OverclockedColors.TextMuted
                                )
                            }
                            // Bottom padding so the last row can scroll
                            // clear of the dialog edge.
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    // ---- RIGHT: previews + destination + accept ----
                    Column(
                        modifier = Modifier
                            .weight(0.45f)
                            .fillMaxHeight()
                    ) {
                        Text(
                            "Preview",
                            style = OverclockedTypography.titleMedium,
                            color = OverclockedColors.TextPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                "Home",
                                style = OverclockedTypography.labelMedium,
                                color = OverclockedColors.TextMuted
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            HomePreviewCard(background = previewBackground)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                "Lock screen",
                                style = OverclockedTypography.labelMedium,
                                color = OverclockedColors.TextMuted
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            LockPreviewCard(background = previewBackground)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        // Where it goes — Both is the default, matching
                        // the pre-B70 behavior (lock mirrored home).
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            SegmentedPill(
                                options = BackgroundTarget.entries.map { it.label },
                                selected = applyTarget.label,
                                onSelect = { label ->
                                    BackgroundTarget.entries.firstOrNull { it.label == label }
                                        ?.let { onApplyTargetChange( it) }
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
                        ) {
                            TextButton(
                                onClick = { onBackgroundDialogOpenChange( false) },
                                modifier = Modifier.focusOutline()
                            ) {
                                Text(
                                    "Cancel",
                                    color = OverclockedColors.TextPrimary,
                                    style = OverclockedTypography.labelLarge
                                )
                            }
                            Button(
                                onClick = {
                                    previewWallpaper?.let {
                                        onStockBackgroundSelected(it.stockUri, applyTarget)
                                    }
                                    onBackgroundDialogOpenChange( false)
                                },
                                enabled = previewWallpaper != null,
                                colors = ButtonDefaults.buttonColors(containerColor = accent),
                                modifier = Modifier
                                    .focusRequester(acceptFocus)
                                    .focusProperties { left = previewWallpaperFocus }
                                    .focusOutline()
                            ) {
                                Text(
                                    "Use this wallpaper",
                                    color = Color.White,
                                    style = OverclockedTypography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (quickTogglesDialogOpen) {
        var selected by remember { mutableStateOf(quickSettingsToggles) }
        AlertDialog(
            onDismissRequest = { onQuickTogglesDialogOpenChange( false) },
            title = { Text("Quick settings toggles", color = OverclockedColors.TextPrimary, style = OverclockedTypography.headlineSmall) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "Which toggles appear on the Quick settings home widget. Brightness is always shown.",
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    QuickSettingsToggleDefaults.ALL.forEach { id ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selected = if (id in selected) selected - id else selected + id
                                }.focusOutline(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = id in selected,
                                onCheckedChange = { checked ->
                                    selected = if (checked) selected + id else selected - id
                                },
                                colors = CheckboxDefaults.colors(checkedColor = accent)
                            )
                            Text(
                                QuickSettingsToggleDefaults.LABELS[id] ?: id,
                                style = OverclockedTypography.bodyLarge,
                                color = OverclockedColors.TextPrimary
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onQuickSettingsTogglesChanged(selected)
                    onQuickTogglesDialogOpenChange( false)
                }) { Text("Save", color = accent, style = OverclockedTypography.labelLarge) }
            },
            dismissButton = {
                TextButton(onClick = { onQuickTogglesDialogOpenChange( false) }) {
                    Text("Cancel", color = OverclockedColors.TextMuted, style = OverclockedTypography.labelLarge)
                }
            },
            containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
        )
    }

    // Lock-screen widget picker (v0.1.13): the user picks which of
    // the launcher's own widgets appear on the lock screen. The
    // default is none — the lock screen ships nearly empty (clock,
    // date, battery) and the user adds one or two if they want them.
    if (lockWidgetsDialogOpen) {
        var selected by remember { mutableStateOf(lockScreenWidgets) }
        AlertDialog(
            onDismissRequest = { onLockWidgetsDialogOpenChange( false) },
            title = { Text("Lock screen widgets", color = OverclockedColors.TextPrimary, style = OverclockedTypography.headlineSmall) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "Which widgets appear on the lock screen, under the clock. The wallpaper stays visible above them.",
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    lockScreenWidgetOptions().forEach { (option, label) ->
                        val checked = selected.any {
                            it.type == option.type && it.target == option.target
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selected = if (checked) {
                                        selected.filterNot {
                                            it.type == option.type && it.target == option.target
                                        }
                                    } else {
                                        selected + option.copy(position = selected.size)
                                    }
                                }.focusOutline(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selected = if (isChecked) {
                                        selected + option.copy(position = selected.size)
                                    } else {
                                        selected.filterNot {
                                            it.type == option.type && it.target == option.target
                                        }
                                    }
                                },
                                colors = CheckboxDefaults.colors(checkedColor = accent)
                            )
                            Text(
                                label,
                                style = OverclockedTypography.bodyLarge,
                                color = OverclockedColors.TextPrimary
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onLockScreenWidgetsChanged(selected)
                    onLockWidgetsDialogOpenChange( false)
                }) { Text("Save", color = accent, style = OverclockedTypography.labelLarge) }
            },
            dismissButton = {
                TextButton(onClick = { onLockWidgetsDialogOpenChange( false) }) {
                    Text("Cancel", color = OverclockedColors.TextMuted, style = OverclockedTypography.labelLarge)
                }
            },
            containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
        )
    }

    if (apiKeyDialogOpen) {
        var draft by remember { mutableStateOf(steamGridDbKey) }
        var testingKey by remember { mutableStateOf(false) }
        var keyTestResult by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { onApiKeyDialogOpenChange( false) },
            title = { Text("SteamGridDB API key", color = OverclockedColors.TextPrimary, style = OverclockedTypography.headlineSmall) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "Get a free key at steamgriddb.com (Profile → API), then paste it here. It is shown in plain text. It is only an image key, not a password. It is stored on this device only, and scraping never works without it. The key is never logged or shared.",
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextMuted
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it; keyTestResult = null },
                        label = { Text("API key", color = OverclockedColors.TextMuted) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = OverclockedColors.TextPrimary,
                            unfocusedTextColor = OverclockedColors.TextPrimary,
                            focusedBorderColor = accent,
                            unfocusedBorderColor = OverclockedColors.CardElevated,
                            cursorColor = accent
                        )
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (draft.isBlank() || testingKey) return@Button
                                testingKey = true
                                keyTestResult = null
                                onTestApiKey(draft) { result ->
                                    testingKey = false
                                    keyTestResult = when (result) {
                                        SteamGridDb.KeyCheck.VALID -> "Key is valid ✓"
                                        SteamGridDb.KeyCheck.INVALID -> "Key was rejected (401). Check the key"
                                        SteamGridDb.KeyCheck.NETWORK_ERROR -> "Couldn't reach SteamGridDB. Check the connection and try again"
                                    }
                                }
                            },
                            enabled = draft.isNotBlank() && !testingKey,
                            colors = ButtonDefaults.buttonColors(containerColor = OverclockedColors.CardElevated)
                        ) {
                            Text(if (testingKey) "Testing…" else "Test key", color = OverclockedColors.TextPrimary, style = OverclockedTypography.labelLarge)
                        }
                    }
                    keyTestResult?.let { result ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            result,
                            style = OverclockedTypography.bodyMedium,
                            color = if (result.startsWith("Key is valid")) accent else OverclockedColors.TextMuted
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onSteamGridDbKeyChanged(draft)
                    onApiKeyDialogOpenChange( false)
                }) { Text("Save", color = accent, style = OverclockedTypography.labelLarge) }
            },
            dismissButton = {
                TextButton(onClick = { onApiKeyDialogOpenChange( false) }) {
                    Text("Cancel", color = OverclockedColors.TextMuted, style = OverclockedTypography.labelLarge)
                }
            },
            containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
        )
    }

    // B72 (Wave 2): metadata sources dialog — the six sources'
    // optional logins/keys. Nothing here is required: with nothing
    // set, the keyless sources (HowLongToBeat + Wikipedia) still
    // run, and SteamGridDB keeps handling the art.
    metadataDialogSource?.let { src ->
        MetadataSourceDialog(
            source = src,
            initial = metadataCreds,
            onSave = { creds ->
                onMetadataCredsChanged(creds)
                onMetadataDialogSourceChange( null)
            },
            onDismiss = { onMetadataDialogSourceChange( null) }
        )
    }

    // v0.4.5/B48: Steam sign-in dialog — the same QR sign-in as the
    // L2 tab when signed out; account info + sign-out when signed in.
    if (steamSignInDialogOpen) {
        AlertDialog(
            onDismissRequest = { onSteamSignInDialogOpenChange( false) },
            title = { Text("Steam sign-in", color = OverclockedColors.TextPrimary, style = OverclockedTypography.headlineSmall) },
            text = {
                if (steamId64.isNotBlank()) {
                    Text(
                        "Signed in as ${steamDisplayName.ifBlank { "Steam" }}. Your friends list in the L2 panel uses this sign-in — no API key needed.",
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextMuted
                    )
                } else {
                    SteamQrSignIn(
                        onSignedIn = { steamId, displayName ->
                            onSteamSignedIn(steamId)
                            displayName?.let(onSteamSelfName)
                            onSteamSignInDialogOpenChange( false)
                        },
                        qrSizeDp = 240.dp,
                    )
                }
            },
            confirmButton = {
                if (steamId64.isNotBlank()) {
                    TextButton(onClick = {
                        onSteamSignOut()
                        onSteamSignInDialogOpenChange( false)
                    }) { Text("Sign out", color = accent, style = OverclockedTypography.labelLarge) }
                }
            },
            dismissButton = {
                TextButton(onClick = { onSteamSignInDialogOpenChange( false) }) {
                    Text("Close", color = OverclockedColors.TextMuted, style = OverclockedTypography.labelLarge)
                }
            },
            containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
        )
    }


    // B62: RetroAchievements sign-in dialog — username + web API key
    // (from the user's control panel: retroachievements.org →
    // Settings → Keys). Saving validates against the RA Web API
    // first; a bad key never gets stored. The key is masked, stored
    // encrypted on-device, and never logged.
    if (raSignInDialogOpen) {
        var draftUser by remember { mutableStateOf(raUsername ?: "") }
        var draftKey by remember { mutableStateOf("") }
        var raError by remember { mutableStateOf<String?>(null) }
        var raSigningIn by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { onRaSignInDialogOpenChange( false) },
            title = { Text("RetroAchievements", color = OverclockedColors.TextPrimary, style = OverclockedTypography.headlineSmall) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    if (raUsername != null) {
                        Text(
                            "Signed in as $raUsername.",
                            style = OverclockedTypography.bodyMedium,
                            color = OverclockedColors.TextPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Text(
                        "Sign in with your RetroAchievements username and the web API key from your control panel (retroachievements.org → Settings → Keys). The key is stored encrypted on this device only, and never logged or shared.",
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextMuted
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = draftUser,
                        onValueChange = { draftUser = it; raError = null },
                        label = { Text("RetroAchievements username", color = OverclockedColors.TextMuted) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = OverclockedColors.TextPrimary,
                            unfocusedTextColor = OverclockedColors.TextPrimary,
                            focusedBorderColor = accent,
                            unfocusedBorderColor = OverclockedColors.CardElevated,
                            cursorColor = accent
                        )
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = draftKey,
                        onValueChange = { draftKey = it; raError = null },
                        label = { Text("Web API key", color = OverclockedColors.TextMuted) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = OverclockedColors.TextPrimary,
                            unfocusedTextColor = OverclockedColors.TextPrimary,
                            focusedBorderColor = accent,
                            unfocusedBorderColor = OverclockedColors.CardElevated,
                            cursorColor = accent
                        )
                    )
                    raError?.let { error ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            error,
                            style = OverclockedTypography.bodyMedium,
                            color = OverclockedColors.Bad
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (draftUser.isBlank() || draftKey.isBlank() || raSigningIn) return@TextButton
                    raSigningIn = true
                    raError = null
                    raScope.launch {
                        when (RetroAchievements.signIn(context, draftUser, draftKey)) {
                            RetroAchievements.SignInResult.Ok -> onRaSignInDialogOpenChange( false)
                            RetroAchievements.SignInResult.Invalid -> raError = "Couldn't sign in — check the username and API key."
                            RetroAchievements.SignInResult.NetworkError -> raError = "Couldn't reach retroachievements.org — check the connection and try again."
                        }
                        raSigningIn = false
                    }
                }) { Text(if (raSigningIn) "Signing in…" else "Sign in", color = accent, style = OverclockedTypography.labelLarge) }
            },
            dismissButton = {
                Row {
                    if (raUsername != null) {
                        TextButton(onClick = {
                            RetroAchievements.signOut(context)
                            onRaSignInDialogOpenChange( false)
                        }) { Text("Sign out", color = OverclockedColors.Bad, style = OverclockedTypography.labelLarge) }
                    }
                    TextButton(onClick = { onRaSignInDialogOpenChange( false) }) {
                        Text("Cancel", color = OverclockedColors.TextMuted, style = OverclockedTypography.labelLarge)
                    }
                }
            },
            containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
        )
    }

    // B62: the Discord client ID dialog is gone with the field — the
    // SOCIAL page shows the connection status instead (see above).
    // The override plumbing (discordClientId param, DataStore key)
    // stays for DiscordSocial; the client secret must never be
    // entered here or stored in the app.
}

/**
 * Widgets the lock screen can show (v0.1.13) — the launcher's own
 * home widgets, minus the ones that do not fit a lock screen:
 * CLOCK (the built-in clock covers it), GAME / APP / PHOTO (they
 * need a picked target — no target picker in v1), QUICK_SETTINGS
 * (panels do not belong on a lock screen). Each entry is the stored
 * widget + its Settings label; [HomeWidget.target] is "" except for
 * the STAT rows, which carry "battery" / "storage" / "games".
 */
private fun lockScreenWidgetOptions(): List<Pair<HomeWidget, String>> = listOf(
    HomeWidget(id = "lock-hero", type = HomeWidgetType.HERO, label = "Now Playing", target = "", position = 0) to "Now Playing",
    HomeWidget(id = "lock-jump", type = HomeWidgetType.JUMP_BACK_IN, label = "Jump back in", target = "", position = 1) to "Jump back in",
    HomeWidget(id = "lock-playtime", type = HomeWidgetType.PLAYTIME, label = "Playtime", target = "", position = 2) to "Playtime",
    HomeWidget(id = "lock-device", type = HomeWidgetType.DEVICE_VISUAL, label = "Device visual", target = "", position = 3) to "Device visual",
    HomeWidget(id = "lock-battery", type = HomeWidgetType.STAT, label = "Battery", target = "battery", position = 4) to "Battery",
    HomeWidget(id = "lock-storage", type = HomeWidgetType.STAT, label = "Storage", target = "storage", position = 5) to "Storage",
    HomeWidget(id = "lock-games", type = HomeWidgetType.STAT, label = "Games in library", target = "games", position = 6) to "Games in library"
)

// ---- v0.2.2 settings polish: the two-pane building blocks ----

/** One category in the left sidebar: icon + label, the selected one
 * with a soft accent glow and its subtitle underneath. */
@Composable
private fun SidebarItem(page: SettingsPage, selected: Boolean, badgeCount: Int = 0, onClick: () -> Unit) {
    val accent = LocalAccentColor.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(accent.copy(alpha = 0.22f), accent.copy(alpha = 0.06f)))
                else androidx.compose.ui.graphics.SolidColor(Color.Transparent)
            )
            .then(
                if (selected) Modifier.border(
                    1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp)
                ) else Modifier
            )
            .clickable(onClick = onClick).focusOutline()
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(34.dp)
                .background(if (selected) accent.copy(alpha = 0.18f) else OverclockedColors.CardElevated, RoundedCornerShape(10.dp))
                .border(1.dp, if (selected) accent.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.06f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                page.icon,
                contentDescription = null,
                tint = if (selected) accent else OverclockedColors.TextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                page.title,
                style = com.overclocked.launcher.controlcenter.sans(14f, 800, OverclockedColors.TextPrimary),
                maxLines = 1
            )
            Text(
                page.subtitle,
                style = com.overclocked.launcher.controlcenter.sans(10.5f, 600, OverclockedColors.TextMuted),
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }
        if (badgeCount > 0) {
            Box(
                Modifier
                    .background(accent, RoundedCornerShape(999.dp))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    badgeCount.toString(),
                    style = com.overclocked.launcher.controlcenter.mono(10f, 700, accent.readableOn()),
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * One clean settings row: a small icon tile, a bold title with a
 * short muted description underneath, and the setting's control on
 * the right. Rows that open something pass [onClick]; rows whose
 * control is inline (segmented pill, dropdown) leave it null so the
 * control itself takes the tap.
 */
@Composable
private fun SettingCard(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = com.overclocked.launcher.ui.components.GlassFill),
        border = com.overclocked.launcher.ui.theme.TileBorder,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .then(
                if (onClick != null) Modifier.clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onClick).focusOutline()
                else Modifier
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val accent = LocalAccentColor.current
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(accent.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                    .border(1.dp, accent.copy(alpha = 0.32f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = com.overclocked.launcher.controlcenter.sans(15f, 800, OverclockedColors.TextPrimary)
                )
                Text(
                    description,
                    style = com.overclocked.launcher.controlcenter.sans(11.5f, 600, OverclockedColors.TextMuted)
                )
            }
            trailing()
        }
    }
}

/** A [SettingCard] whose trailing is its current value + chevron;
 * tapping opens a dialog (or another screen). */
@Composable
private fun SettingValueRow(
    icon: ImageVector,
    title: String,
    description: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    SettingCard(icon = icon, title = title, description = description, onClick = onClick, modifier = modifier) {
        Text(
            value,
            style = OverclockedTypography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = accent,
            modifier = Modifier.padding(start = 12.dp)
        )
        Text(
            "›",
            style = OverclockedTypography.titleMedium,
            color = OverclockedColors.TextMuted,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

/** "3:42 PM" for rate-limit reset times. */
private fun formatClockTime(epochMs: Long): String =
    java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault())
        .format(java.util.Date(epochMs))

/** "9:00 AM" for the daily check-time picker. */
private fun formatScheduleTime(hour: Int, minute: Int): String {
    val cal = java.util.Calendar.getInstance().apply {
        set(java.util.Calendar.HOUR_OF_DAY, hour)
        set(java.util.Calendar.MINUTE, minute)
    }
    return java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault()).format(cal.time)
}

/** "Updated … ago" for the Downloads refresh status. */
private fun formatDownloadAgo(fetchedAtMs: Long): String {
    if (fetchedAtMs <= 0L) return "never"
    val mins = (System.currentTimeMillis() - fetchedAtMs) / 60_000L
    return when {
        mins < 1 -> "just now"
        mins < 60 -> "$mins min ago"
        mins < 60 * 24 -> "${mins / 60} h ago"
        else -> "${mins / (60 * 24)} d ago"
    }
}

private fun formatDriverSize(bytes: Long): String = when {
    bytes <= 0 -> ""
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
}

/**
 * One Downloads row (emulator or driver): same glass-card shape as
 * [SettingCard], but the name is bigger (16sp/800 — B64's were very
 * small) and the trailing text is the live version / GPU gens /
 * download progress instead of a setting value.
 * B67: [logoRes] shows the emulator's official logo in the icon
 * box instead of the generic vector icon; [installed] adds a green
 * checkmark when the emulator is already on the device.
 */
@Composable
private fun DownloadRow(
    title: String,
    description: String,
    trailing: String,
    icon: ImageVector,
    onClick: () -> Unit,
    logoRes: Int? = null,
    installed: Boolean = false
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = com.overclocked.launcher.ui.components.GlassFill),
        border = com.overclocked.launcher.ui.theme.TileBorder,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick).focusOutline()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val accent = LocalAccentColor.current
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(accent.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                    .border(1.dp, accent.copy(alpha = 0.32f), RoundedCornerShape(10.dp))
                    .clip(RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (logoRes != null) {
                    Image(
                        painter = painterResource(logoRes),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        // B67: Fit, not Crop — the wide MAME wordmark
                        // (760x233) must stay whole; square icons still
                        // fill the box exactly.
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = com.overclocked.launcher.controlcenter.riftTitle(16f, 800, OverclockedColors.TextPrimary),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                Text(
                    description,
                    style = com.overclocked.launcher.controlcenter.sans(11.5f, 600, OverclockedColors.TextMuted),
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
            if (trailing.isNotBlank()) {
                Text(
                    trailing,
                    style = com.overclocked.launcher.controlcenter.sans(12.5f, 800, accent),
                    modifier = Modifier.padding(start = 12.dp),
                    maxLines = 1
                )
            }
            if (installed) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = "Installed",
                    tint = com.overclocked.launcher.controlcenter.Cc.Ok,
                    modifier = Modifier.size(18.dp).padding(start = 8.dp)
                )
            }
            Text(
                "›",
                style = OverclockedTypography.titleMedium,
                color = OverclockedColors.TextMuted,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}

/**
 * B65: driver versions view — mirrors overclockedhq.com/drivers.
 * Every version (up to ~10 back) with all of its variants grouped
 * underneath it, each labelled by device/GPU, each its own direct
 * download (same GitHub mechanism as emulators where the asset is
 * GitHub-hosted). The site's recommended build is marked. Zips land
 * in Downloads/Rift — Rift never rehosts driver files, and it can't
 * set another app's driver.
 */
@Composable
private fun DriverVersionsDialog(
    driver: DriverEntry,
    siteChecked: String?,
    liveTags: Set<String> = emptySet(),
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = LocalAccentColor.current
    var downloadingAsset by remember(driver.id) { mutableStateOf<String?>(null) }
    var assetProgress by remember(driver.id) { mutableStateOf(0f) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(driver.name, color = OverclockedColors.TextPrimary, style = OverclockedTypography.headlineSmall) },
        text = {
            Column {
                Text(
                    "${driver.type} · ${driver.maintainer}",
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted
                )
                if (siteChecked != null) {
                    Text(
                        "Site data checked $siteChecked",
                        style = OverclockedTypography.bodySmall,
                        color = OverclockedColors.TextMuted
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                val versions = driver.releases.ifEmpty { driver.latest }
                val recommendedTag = driver.latest.firstOrNull()?.tag
                LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                    items(versions, key = { it.tag }) { release ->
                        Text(
                            release.tag +
                                (if (release.tag in liveTags) " · New on GitHub"
                                 else if (release.tag == recommendedTag) " · Site recommended" else "") +
                                (if (release.date.isNotBlank()) " · ${release.date}" else ""),
                            style = com.overclocked.launcher.controlcenter.sans(14f, 800, OverclockedColors.TextPrimary),
                            modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                        )
                        release.zips.forEach { asset ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = downloadingAsset == null) {
                                        scope.launch {
                                            downloadingAsset = asset.url
                                            assetProgress = 0f
                                            val ok = DownloadsHub.downloadDriverAsset(context, asset) { done, total ->
                                                assetProgress = if (total > 0) done.toFloat() / total.toFloat() else -1f
                                            }
                                            downloadingAsset = null
                                            Toast.makeText(
                                                context,
                                                if (ok) "Saved ${asset.name} to Downloads/Rift — import it in your emulator's driver manager"
                                                else "Download failed — check the connection and try again",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    }
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    asset.name,
                                    style = com.overclocked.launcher.controlcenter.sans(13f, 700, OverclockedColors.TextPrimary),
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                val sizeText = asset.size?.let { formatDriverSize(it) }.orEmpty()
                                if (sizeText.isNotBlank()) {
                                    Text(
                                        sizeText,
                                        style = OverclockedTypography.bodySmall,
                                        color = OverclockedColors.TextMuted,
                                        modifier = Modifier.padding(start = 8.dp)
                                    )
                                }
                                Text(
                                    if (downloadingAsset == asset.url) {
                                        if (assetProgress >= 0f) "${(assetProgress * 100).toInt()}%" else "…"
                                    } else "Download",
                                    style = com.overclocked.launcher.controlcenter.sans(12f, 800, accent),
                                    modifier = Modifier.padding(start = 8.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Driver zips download to Downloads/Rift — import the zip in your emulator (Settings → GPU driver manager). Rift never rehosts driver files.",
                    style = OverclockedTypography.bodySmall,
                    color = OverclockedColors.TextMuted
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onClose) {
                Text("Close", color = accent, style = OverclockedTypography.labelLarge)
            }
        },
        containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
    )
}

/** A [SettingCard] whose trailing is a segmented pill for an
 * either/or choice (one pill, active choice filled, inactive muted). */
@Composable
private fun SettingSegmentedRow(
    icon: ImageVector,
    title: String,
    description: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    SettingCard(icon = icon, title = title, description = description) {
        SegmentedPill(options = options, selected = selected, onSelect = onSelect)
    }
}

/** A [SettingCard] whose trailing is a dropdown pill for a
 * multi-choice setting (the Cocoon "Outlined (Animated)" pattern). */
@Composable
private fun SettingDropdownRow(
    icon: ImageVector,
    title: String,
    description: String,
    value: String,
    options: List<String>,
    onSelect: (String) -> Unit
) {
    SettingCard(icon = icon, title = title, description = description) {
        DropdownPill(value = value, options = options, onSelect = onSelect)
    }
}

/** A [SettingCard] that expands inline to a fuller UI underneath
 * (ROM folders, per-console settings). */
@Composable
private fun SettingExpandRow(
    icon: ImageVector,
    title: String,
    description: String,
    value: String,
    expanded: Boolean,
    onClick: () -> Unit
) {
    val accent = LocalAccentColor.current
    SettingCard(icon = icon, title = title, description = description, onClick = onClick) {
        Text(
            value,
            style = OverclockedTypography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = accent,
            modifier = Modifier.padding(start = 12.dp)
        )
        Icon(
            if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = OverclockedColors.TextMuted,
            modifier = Modifier.size(22.dp).padding(start = 4.dp)
        )
    }
}

/** A [SettingCard] whose value renders as a mockup permission pill
 * (v0.2.0, item 7): green when granted, orange-yellow when not. */
@Composable
private fun SettingPillRow(
    icon: ImageVector,
    label: String,
    description: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    SettingCard(icon = icon, title = label, description = description, onClick = onClick) {
        Box(
            modifier = Modifier
                .background(
                    color = if (granted) OverclockedColors.Ok.copy(alpha = 0.18f)
                    else OverclockedColors.Warn.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(999.dp)
                )
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                if (granted) "✓ Granted" else "Not granted",
                style = OverclockedTypography.labelMedium,
                color = if (granted) OverclockedColors.Ok else OverclockedColors.Warn
            )
        }
        Text(
            "›",
            style = OverclockedTypography.titleMedium,
            color = OverclockedColors.TextMuted,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

/**
 * Segmented pill toggle (v0.2.2 settings polish): one pill holding
 * the choices, the active one filled with the accent, the inactive
 * ones muted — the Solid / Glass pattern from the reference.
 */
@Composable
private fun SegmentedPill(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    Row(
        modifier = modifier
            .background(Color(0xFF18171D), RoundedCornerShape(999.dp))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(999.dp))
            .padding(3.dp)
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Box(
                modifier = Modifier
                    .then(if (isSelected) Modifier.glow(accent.copy(alpha = 0.45f), 12.dp, RoundedCornerShape(999.dp)) else Modifier)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (isSelected) accent else Color.Transparent)
                    .clickable { onSelect(option) }.focusOutline()
                    .padding(horizontal = 13.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    option,
                    style = OverclockedTypography.bodyMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    ),
                    color = if (isSelected) accent.readableOn() else OverclockedColors.TextMuted
                )
            }
        }
    }
}

/** Compact mock-home preview (B70): the candidate background with a
 * miniature home layout over it, so the user sees the wallpaper in
 * context. Kept short on purpose — the Accept row below it must
 * never be pushed off-screen (the B69 bug). */
@Composable
private fun HomePreviewCard(background: HomeBackground) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp)
            .clip(RoundedCornerShape(16.dp))
    ) {
        HomeBackgroundLayer(background = background, modifier = Modifier.fillMaxSize())
        Column(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Hello", style = OverclockedTypography.titleMedium, color = OverclockedColors.TextPrimary)
                Text("21:47", style = OverclockedTypography.labelMedium, color = OverclockedColors.TextPrimary)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.10f))
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text("Continue playing", style = OverclockedTypography.labelMedium, color = OverclockedColors.TextPrimary)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(3) { index ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.10f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Game ${index + 1}",
                            style = OverclockedTypography.labelSmall,
                            color = OverclockedColors.TextPrimary
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Home   •   Games   •   Apps   •   Settings",
                    style = OverclockedTypography.labelSmall,
                    color = OverclockedColors.TextPrimary
                )
            }
        }
    }
}

/** Compact mock lock-screen preview (B70): the candidate background
 * with the lock layout over it — big clock, date, battery chip,
 * swipe-up hint — mirroring LockScreenBody's lower-half content. */
@Composable
private fun LockPreviewCard(background: HomeBackground) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp)
            .clip(RoundedCornerShape(16.dp))
    ) {
        HomeBackgroundLayer(background = background, modifier = Modifier.fillMaxSize())
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                    )
                )
        )
        Column(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            Text(
                "Tuesday, December 9",
                style = OverclockedTypography.labelMedium,
                color = OverclockedColors.TextPrimary.copy(alpha = 0.88f)
            )
            Text(
                "21:47",
                style = OverclockedTypography.headlineSmall.copy(fontSize = 40.sp),
                color = OverclockedColors.TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            ) {
                Text("82%", style = OverclockedTypography.labelSmall, color = OverclockedColors.TextPrimary)
            }
            Spacer(modifier = Modifier.weight(1f))
            Text(
                "Swipe up to unlock",
                style = OverclockedTypography.labelSmall,
                color = OverclockedColors.TextPrimary
            )
        }
    }
}

/** A dropdown rendered as a dark pill with the value + a chevron,
 * opening a menu that closes after selection. */
@Composable
private fun DropdownPill(value: String, options: List<String>, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val accent = LocalAccentColor.current
    Box {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(OverclockedColors.CardElevated)
                .clickable { expanded = true }.focusOutline()
                .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                value,
                style = OverclockedTypography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = OverclockedColors.TextPrimary
            )
            Icon(
                Icons.Filled.ArrowDropDown,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(OverclockedColors.Card)
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            option,
                            style = OverclockedTypography.bodyLarge,
                            color = if (option == value) accent else OverclockedColors.TextPrimary
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    }
                )
            }
        }
    }
}

/**
 * Accent color as a single row of swatches (v0.2.2 settings polish):
 * one row, a check on the active one, and the custom-color picker at
 * the end — replacing the old rows of 4, which overflowed the narrow
 * dialog and clipped the last swatches off-screen (v0.1.10, item 5).
 */
@Composable
private fun AccentColorCard(
    accentArgb: Int,
    onAccentChanged: (Int) -> Unit,
    onCustomClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = com.overclocked.launcher.ui.components.GlassFill), border = com.overclocked.launcher.ui.theme.TileBorder,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(OverclockedColors.CardElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Star,
                        contentDescription = null,
                        tint = LocalAccentColor.current,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Accent color",
                        style = OverclockedTypography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                        color = OverclockedColors.TextPrimary
                    )
                    Text(
                        "The highlight color across the launcher",
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextMuted
                    )
                }
                Text(
                    "#%06X".format(accentArgb and 0xFFFFFF),
                    style = OverclockedTypography.labelMedium,
                    color = OverclockedColors.TextMuted
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            AccentSwatchRow(
                selectedArgb = accentArgb,
                onSelect = onAccentChanged,
                onCustomClick = onCustomClick
            )
        }
    }
}

/** One row of accent swatches + the custom picker at the end. */
@Composable
private fun AccentSwatchRow(
    selectedArgb: Int,
    onSelect: (Int) -> Unit,
    onCustomClick: () -> Unit,
    showCustom: Boolean = true
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ACCENT_PRESETS.forEach { (_, argb) ->
            val color = Color(argb)
            val selected = selectedArgb == argb
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(color)
                    .then(
                        if (selected) Modifier.border(2.dp, Color.White, CircleShape)
                        else Modifier
                    )
                    .clickable { onSelect(argb) }.focusOutline(),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Text("✓", color = color.readableOn(), style = OverclockedTypography.labelMedium)
                }
            }
        }
        // Custom color at the end of the row (the reference's
        // eyedropper swatch): opens the RGB picker dialog.
        if (showCustom) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, OverclockedColors.TextMuted, CircleShape)
                    .clickable { onCustomClick() }.focusOutline(),
                contentAlignment = Alignment.Center
            ) {
                Text("+", color = OverclockedColors.TextMuted, style = OverclockedTypography.titleMedium)
            }
        }
    }
}

/** One RGB channel slider for the custom accent picker. */
@Composable
private fun ColorSlider(label: String, value: Float, onValueChange: (Float) -> Unit) {
    val accent = LocalAccentColor.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            label,
            style = OverclockedTypography.bodyMedium,
            color = OverclockedColors.TextPrimary,
            modifier = Modifier.padding(end = 8.dp)
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0f..1f,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
        )
        Text(
            (value * 255).toInt().toString(),
            style = OverclockedTypography.bodyMedium,
            color = OverclockedColors.TextMuted,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}


/**
 * v0.3.3: review and toggle which installed apps count as GAMES. Playtime,
 * Last played and Jump back in only count games. Auto-detected from the
 * Play category / isGame flag and Steam-PC front-ends; a toggle here is a
 * saved override ("Reset" goes back to auto).
 */
@Composable
private fun GamesAppsDialog(
    apps: List<com.overclocked.launcher.data.InstalledApp>,
    overrides: Map<String, Boolean>,
    onSet: (String, Boolean?) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalAccentColor.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Games & apps", color = OverclockedColors.TextPrimary, style = OverclockedTypography.headlineSmall) },
        text = {
            Column {
                Text(
                    "Playtime only counts games. ROM entries are always games. For installed apps, switch on the ones that are games.",
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted
                )
                Spacer(Modifier.height(10.dp))
                androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(apps.size) { i ->
                        val app = apps[i]
                        val isGame = app.isGame(overrides)
                        val overridden = overrides.containsKey(app.packageName)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSet(app.packageName, !isGame) }
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(app.label, style = com.overclocked.launcher.controlcenter.sans(14f, 700, OverclockedColors.TextPrimary), maxLines = 1)
                                Text(
                                    if (overridden) "Set by you" else if (app.autoGame) "Auto: game" else "Auto: app",
                                    style = com.overclocked.launcher.controlcenter.sans(11f, 600, OverclockedColors.TextMuted)
                                )
                            }
                            Text(
                                if (isGame) "Game" else "App",
                                style = com.overclocked.launcher.controlcenter.sans(12f, 800, if (isGame) accent else OverclockedColors.TextMuted)
                            )
                            Spacer(Modifier.width(8.dp))
                            androidx.compose.material3.Switch(checked = isGame, onCheckedChange = { onSet(app.packageName, it) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done", color = accent, style = OverclockedTypography.labelLarge) }
        },
        dismissButton = {
            TextButton(onClick = { overrides.keys.toList().forEach { onSet(it, null) } }) {
                Text("Reset to auto", color = OverclockedColors.TextMuted, style = OverclockedTypography.labelLarge)
            }
        },
        containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
    )
}

/**
 * B72 (Wave 2): the metadata sources dialog — the optional
 * logins/keys for the six metadata sources. Every field is
 * optional: leave a source blank and the aggregator skips it
 * without a request, and the keyless sources (HowLongToBeat +
 * Wikipedia) always run. Credentials are stored on-device only,
 * never logged, and never leave the device except as the auth for
 * that source's own API.
 *
 * - ScreenScraper uses Rift's shared developer credentials by
 *   default (baked into the build) — no account needed. Your own
 *   dev ID + password below are an optional override (stored
 *   encrypted on this device, never shown). The user login is the
 *   optional extra that lifts the daily quota.
 * - TheGamesDB / MobyGames: free API keys from their sites.
 * - IGDB: a free Twitch developer app's client id + secret.
 * - EmuMovies: the member API key from the account page; full
 *   video access is a paid subscription. (Its endpoint is
 *   unverified — see MetadataSources.EmuMovies — so there is no
 *   Test button for it yet.)
 */
@Composable
private fun MetadataSourceDialog(
    source: String,
    initial: MetadataCredentials,
    onSave: (MetadataCredentials) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalAccentColor.current
    val scope = rememberCoroutineScope()
    var ssDevId by remember { mutableStateOf(initial.screenScraperDevId) }
    var ssDevPw by remember { mutableStateOf(initial.screenScraperDevPassword) }
    var ssUser by remember { mutableStateOf(initial.screenScraperUser) }
    var ssPw by remember { mutableStateOf(initial.screenScraperPassword) }
    var tgdbKey by remember { mutableStateOf(initial.theGamesDbKey) }
    var emuUser by remember { mutableStateOf(initial.emuMoviesUser) }
    var emuKey by remember { mutableStateOf(initial.emuMoviesKey) }
    var mobyKey by remember { mutableStateOf(initial.mobyGamesKey) }
    var igdbId by remember { mutableStateOf(initial.igdbClientId) }
    var igdbSecret by remember { mutableStateOf(initial.igdbClientSecret) }
    var ssTest by remember { mutableStateOf<String?>(null) }
    var tgdbTest by remember { mutableStateOf<String?>(null) }
    var mobyTest by remember { mutableStateOf<String?>(null) }
    var igdbTest by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf<String?>(null) }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = OverclockedColors.TextPrimary,
        unfocusedTextColor = OverclockedColors.TextPrimary,
        focusedBorderColor = accent,
        unfocusedBorderColor = OverclockedColors.CardElevated,
        cursorColor = accent
    )
    fun creds() = MetadataCredentials(
        screenScraperDevId = ssDevId.trim(),
        screenScraperDevPassword = ssDevPw.trim(),
        screenScraperUser = ssUser.trim(),
        screenScraperPassword = ssPw.trim(),
        theGamesDbKey = tgdbKey.trim(),
        emuMoviesUser = emuUser.trim(),
        emuMoviesKey = emuKey.trim(),
        mobyGamesKey = mobyKey.trim(),
        igdbClientId = igdbId.trim(),
        igdbClientSecret = igdbSecret.trim()
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(when (source) { "ss" -> "ScreenScraper"; "tgdb" -> "TheGamesDB API key"; "moby" -> "MobyGames API key"; "igdb" -> "IGDB"; else -> "EmuMovies" }, color = OverclockedColors.TextPrimary, style = OverclockedTypography.headlineSmall) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Optional. With nothing set, the keyless sources still run and SteamGridDB keeps handling the art. Stored on this device only and never logged.",
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (source == "ss") {
                val hasShared = remember { ScreenScraperCreds.sharedCreds() != null }
                Text("Primary source: descriptions, art, video, manuals and box spines", style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextPrimary)
                Text(
                    if (hasShared) {
                        "Uses Rift's shared developer credentials — nothing to enter. Add your own below only to use your own account instead. The user login is optional and lifts the daily quota."
                    } else {
                        "This build has no shared developer credentials. Enter your developer ID and password from screenscraper.fr (Developer area). The user login is optional and lifts the daily quota."
                    },
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = ssDevId, onValueChange = { ssDevId = it; ssTest = null }, label = { Text(if (hasShared) "Your developer ID (optional)" else "Developer ID", color = OverclockedColors.TextMuted) }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = fieldColors)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = ssDevPw, onValueChange = { ssDevPw = it; ssTest = null }, label = { Text(if (hasShared) "Your developer password (optional)" else "Developer password", color = OverclockedColors.TextMuted) }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), colors = fieldColors)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = ssUser, onValueChange = { ssUser = it; ssTest = null }, label = { Text("Your ScreenScraper username (optional)", color = OverclockedColors.TextMuted) }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = fieldColors)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = ssPw, onValueChange = { ssPw = it; ssTest = null }, label = { Text("Your ScreenScraper password (optional)", color = OverclockedColors.TextMuted) }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), colors = fieldColors)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (testing != null) return@Button
                            testing = "ss"; ssTest = null
                            scope.launch {
                                ssTest = when (MetadataAggregator.ScreenScraper.test(creds())) {
                                    MetadataAggregator.ScreenScraper.Check.VALID -> "ScreenScraper login works ✓"
                                    MetadataAggregator.ScreenScraper.Check.INVALID -> "Login rejected. Check your developer ID/password or ScreenScraper login"
                                    MetadataAggregator.ScreenScraper.Check.BUSY_OR_LIMIT -> "ScreenScraper is busy or rate-limited right now. Try again shortly (or add a ScreenScraper login)"
                                    MetadataAggregator.ScreenScraper.Check.NETWORK_ERROR -> "Could not reach ScreenScraper"
                                }
                                testing = null
                            }
                        },
                        // Test works with blank fields too when shared build credentials exist.
                        enabled = testing == null,
                        colors = ButtonDefaults.buttonColors(containerColor = OverclockedColors.CardElevated)
                    ) { Text(if (testing == "ss") "Testing…" else "Test ScreenScraper", color = OverclockedColors.TextPrimary, style = OverclockedTypography.labelLarge) }
                }
                ssTest?.let { Text(it, style = OverclockedTypography.bodyMedium, color = if (it.endsWith("✓")) accent else OverclockedColors.TextMuted, modifier = Modifier.padding(top = 6.dp)) }
                }
                if (source == "tgdb") {
                Text("Descriptions, art and screenshots", style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextPrimary)
                Text("Free API key from thegamesdb.net (Account → API).", style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextMuted)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = tgdbKey, onValueChange = { tgdbKey = it; tgdbTest = null }, label = { Text("TheGamesDB API key", color = OverclockedColors.TextMuted) }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = fieldColors)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (testing != null) return@Button
                            testing = "tgdb"; tgdbTest = null
                            scope.launch {
                                tgdbTest = if (MetadataAggregator.TheGamesDb.test(tgdbKey.trim())) "TheGamesDB key works ✓" else "Key rejected or unreachable. Check the key"
                                testing = null
                            }
                        },
                        enabled = tgdbKey.isNotBlank() && testing == null,
                        colors = ButtonDefaults.buttonColors(containerColor = OverclockedColors.CardElevated)
                    ) { Text(if (testing == "tgdb") "Testing…" else "Test TheGamesDB", color = OverclockedColors.TextPrimary, style = OverclockedTypography.labelLarge) }
                }
                tgdbTest?.let { Text(it, style = OverclockedTypography.bodyMedium, color = if (it.endsWith("✓")) accent else OverclockedColors.TextMuted, modifier = Modifier.padding(top = 6.dp)) }
                }
                if (source == "moby") {
                Text("Descriptions, screenshots and covers", style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextPrimary)
                Text("Free API key from mobygames.com (API section).", style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextMuted)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = mobyKey, onValueChange = { mobyKey = it; mobyTest = null }, label = { Text("MobyGames API key", color = OverclockedColors.TextMuted) }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = fieldColors)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (testing != null) return@Button
                            testing = "moby"; mobyTest = null
                            scope.launch {
                                mobyTest = if (MetadataAggregator.MobyGames.test(mobyKey.trim())) "MobyGames key works ✓" else "Key rejected or unreachable. Check the key"
                                testing = null
                            }
                        },
                        enabled = mobyKey.isNotBlank() && testing == null,
                        colors = ButtonDefaults.buttonColors(containerColor = OverclockedColors.CardElevated)
                    ) { Text(if (testing == "moby") "Testing…" else "Test MobyGames", color = OverclockedColors.TextPrimary, style = OverclockedTypography.labelLarge) }
                }
                mobyTest?.let { Text(it, style = OverclockedTypography.bodyMedium, color = if (it.endsWith("✓")) accent else OverclockedColors.TextMuted, modifier = Modifier.padding(top = 6.dp)) }
                }
                if (source == "igdb") {
                Text("Descriptions, screenshots, trailers and ratings", style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextPrimary)
                Text("Free Twitch developer app at dev.twitch.tv. Paste its client ID and secret. The token is fetched on-device and never stored.", style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextMuted)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = igdbId, onValueChange = { igdbId = it; igdbTest = null }, label = { Text("Twitch client ID", color = OverclockedColors.TextMuted) }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = fieldColors)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = igdbSecret, onValueChange = { igdbSecret = it; igdbTest = null }, label = { Text("Twitch client secret", color = OverclockedColors.TextMuted) }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), colors = fieldColors)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (testing != null) return@Button
                            testing = "igdb"; igdbTest = null
                            scope.launch {
                                igdbTest = if (MetadataAggregator.Igdb.test(creds())) "IGDB login works ✓" else "Login rejected or unreachable. Check the client ID and secret"
                                testing = null
                            }
                        },
                        enabled = igdbId.isNotBlank() && igdbSecret.isNotBlank() && testing == null,
                        colors = ButtonDefaults.buttonColors(containerColor = OverclockedColors.CardElevated)
                    ) { Text(if (testing == "igdb") "Testing…" else "Test IGDB", color = OverclockedColors.TextPrimary, style = OverclockedTypography.labelLarge) }
                }
                igdbTest?.let { Text(it, style = OverclockedTypography.bodyMedium, color = if (it.endsWith("✓")) accent else OverclockedColors.TextMuted, modifier = Modifier.padding(top = 6.dp)) }
                }
                if (source == "emu") {
                Text("Gameplay videos and manuals", style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextPrimary)
                Text("Member API key from your EmuMovies account page. Full video access is a paid subscription.", style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextMuted)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = emuUser, onValueChange = { emuUser = it }, label = { Text("EmuMovies username (optional)", color = OverclockedColors.TextMuted) }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = fieldColors)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = emuKey, onValueChange = { emuKey = it }, label = { Text("EmuMovies API key", color = OverclockedColors.TextMuted) }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = fieldColors)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(creds()) }) { Text("Save", color = accent, style = OverclockedTypography.labelLarge) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = OverclockedColors.TextMuted, style = OverclockedTypography.labelLarge)
            }
        },
        containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
    )
}
