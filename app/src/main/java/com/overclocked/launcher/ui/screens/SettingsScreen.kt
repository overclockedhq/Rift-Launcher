package com.overclocked.launcher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.overclocked.launcher.controlcenter.glow
import com.overclocked.launcher.ui.theme.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import com.overclocked.launcher.ui.components.AlertDialog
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overclocked.launcher.clustertune.ClusterTune
import com.overclocked.launcher.data.BatteryDisplayMode
import com.overclocked.launcher.data.BuiltInBackground
import com.overclocked.launcher.data.ConsoleLabelPosition
import com.overclocked.launcher.data.FocusOutlineStyle
import com.overclocked.launcher.data.isGame
import com.overclocked.launcher.data.LauncherDataFolder
import com.overclocked.launcher.data.ControllerType
import com.overclocked.launcher.data.DockAutoHide
import com.overclocked.launcher.data.DockPosition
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
import com.overclocked.launcher.ui.components.Kicker
import com.overclocked.launcher.ui.components.rememberArtworkBitmap
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.readableOn
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.collectAsState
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
    ARTWORK("Artwork & SteamGridDB", "API key & game artwork", Icons.Filled.Star),
    // v0.4.3: Steam friends + Discord (L2 social panel).
    SOCIAL("Steam & Discord", "Friends & Rich Presence", Icons.Filled.Person),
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
    onBuiltInBackgroundSelected: (BuiltInBackground) -> Unit,
    onPickBackgroundImage: () -> Unit,
    onRemoveCustomBackground: () -> Unit,
    onPickBackgroundGif: () -> Unit = {},
    onRemoveBackgroundGif: () -> Unit = {},
    /** B69/B70: apply a stock live wallpaper (asset:// URI) to home, lock or both. */
    onStockBackgroundSelected: (String, com.overclocked.launcher.data.BackgroundTarget) -> Unit = { _, _ -> },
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
    // v0.4.3: social panel credentials (L2 Steam + Discord tabs).
    steamApiKey: String = "",
    onSteamApiKeyChanged: (String) -> Unit = {},
    steamId64: String = "",
    onSteamId64Changed: (String) -> Unit = {},
    discordClientId: String = "",
    onDiscordClientIdChanged: (String) -> Unit = {},
    onTestSteamApiKey: (String, (SteamGridDb.KeyCheck) -> Unit) -> Unit = { _, _ -> },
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
    onUpdateAutoDownloadConsumed: () -> Unit = {}
) {
    val accent = LocalAccentColor.current
    var showPerConsoleLinking by remember { mutableStateOf(false) }
    var romFoldersExpanded by remember { mutableStateOf(false) }
    var perConsoleExpanded by remember { mutableStateOf(false) }
    var profileDialogOpen by remember { mutableStateOf(false) }
    var uiSizeDialogOpen by remember { mutableStateOf(false) }
    var accentCustomDialogOpen by remember { mutableStateOf(false) }
    var backgroundDialogOpen by remember { mutableStateOf(false) }
    var quickTogglesDialogOpen by remember { mutableStateOf(false) }
    var lockWidgetsDialogOpen by remember { mutableStateOf(false) }
    var outlineDialogOpen by remember { mutableStateOf(false) }
    var gamesAppsDialogOpen by remember { mutableStateOf(false) }
    // v0.2.2 settings polish: the sidebar is always visible, so
    // there is no landing page any more — the first category is
    // selected by default and Back leaves Settings (MainActivity's
    // own BackHandler returns Home from any non-home screen).
    var page by remember { mutableStateOf(SettingsPage.entries.firstOrNull { it.name == initialPage } ?: SettingsPage.CUSTOMIZATION) }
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
    // v0.4.3: social panel credential dialogs.
    var steamApiKeyDialogOpen by remember { mutableStateOf(false) }
    var steamIdDialogOpen by remember { mutableStateOf(false) }
    var discordClientIdDialogOpen by remember { mutableStateOf(false) }
    // Launcher data folder picker (v0.1.8, item 8): any folder, internal
    // or SD — the launcher creates its subfolders inside it.
    val context = LocalContext.current
    val dataFolderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> onDataFolderPicked(uri) }
    var dockOpacityDialogOpen by remember { mutableStateOf(false) }
    var tileOpacityDialogOpen by remember { mutableStateOf(false) }

    val backgroundValue = when {
        homeBackground.gifUri != null ->
            com.overclocked.launcher.data.stockWallpaperLabelFor(homeBackground.gifUri)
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
                    style = com.overclocked.launcher.controlcenter.sans(24f, 800, OverclockedColors.TextPrimary)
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
                    androidx.compose.foundation.rememberScrollState(if (initialPage == "ABOUT") Int.MAX_VALUE / 2 else 0)
                )
            ) {
                SettingsPage.entries.forEach { entry ->
                    SidebarItem(
                        page = entry,
                        selected = page == entry,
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
        // The scroll position resets per category (v0.1.10, item 6):
        // opening a category always starts at its top.
        key(page) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(top = 56.dp, end = 20.dp, bottom = 20.dp + bottomClearance)
            ) {
                // v0.3.0: the page title moved up beside "Settings"; the
                // pane starts with the page's kicker line.
                Kicker(page.subtitle)
                Spacer(modifier = Modifier.height(10.dp))

                when (page) {
                    SettingsPage.CUSTOMIZATION -> {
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
                            onClick = { profileDialogOpen = true }
                        )
                        SettingValueRow(
                            icon = Icons.Filled.Menu,
                            title = "UI size",
                            description = "Scale tiles, text, dock and drawer together",
                            value = "${(uiScale / LauncherRepository.DEFAULT_UI_SCALE * 100).toInt()}%",
                            onClick = { uiSizeDialogOpen = true }
                        )
                        AccentColorCard(
                            accentArgb = accentArgb,
                            onAccentChanged = onAccentChanged,
                            onCustomClick = { accentCustomDialogOpen = true }
                        )
                        SettingValueRow(
                            icon = Icons.Filled.CheckCircle,
                            title = "Focus outline",
                            description = "Color and shape of the focus ring",
                            value = (focusOutlineArgb?.let { "#%06X".format(it and 0xFFFFFF) } ?: "Follows accent") +
                                " · ${focusOutlineStyle.label}",
                            onClick = { outlineDialogOpen = true }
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
                            onClick = { dockOpacityDialogOpen = true }
                        )
                        SettingValueRow(
                            icon = Icons.Filled.Create,
                            title = "Tile transparency",
                            description = "How see-through home and Games tiles are",
                            value = "${(tileOpacity * 100).toInt()}%",
                            onClick = { tileOpacityDialogOpen = true }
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
                            onClick = { backgroundDialogOpen = true }
                        )
                    }
                    SettingsPage.CONTROL_PANEL -> {
                        val (ccCfg, ccPerms, ccActions) = rememberCcPanelState()
                        ControlPanelSettings(ccCfg, ccPerms, ccActions)
                    }
                    SettingsPage.CONTROLS -> {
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
                            onClick = { quickTogglesDialogOpen = true }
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
                            description = "Lets the lock screen appear on wake",
                            granted = overlayGranted,
                            onClick = onOpenOverlaySettings
                        )
                        SettingPillRow(
                            icon = Icons.Filled.Notifications,
                            label = "Notification access",
                            description = "Lets the lock screen show notifications",
                            granted = notificationAccessGranted,
                            onClick = onOpenNotificationAccessSettings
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
                            onClick = { lockWidgetsDialogOpen = true }
                        )
                    }
                    SettingsPage.ARTWORK -> {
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
                            onClick = { apiKeyDialogOpen = true }
                        )
                        SettingValueRow(
                            icon = Icons.Filled.Star,
                            title = "Artwork",
                            description = "View & scrape game art",
                            value = "Open",
                            onClick = onOpenArtwork
                        )
                    }
                    SettingsPage.SOCIAL -> {
                        SettingValueRow(
                            icon = Icons.Filled.Create,
                            title = "Steam Web API key",
                            description = "Free key from steamcommunity.com/dev/apikey",
                            value = if (steamApiKey.isBlank()) "Not set" else "Set",
                            onClick = { steamApiKeyDialogOpen = true }
                        )
                        SettingValueRow(
                            icon = Icons.Filled.Person,
                            title = "SteamID64",
                            description = "Your 17-digit Steam id, or your profile / vanity name",
                            value = if (steamId64.isBlank()) "Not set" else steamId64,
                            onClick = { steamIdDialogOpen = true }
                        )
                        SettingValueRow(
                            icon = Icons.Filled.Person,
                            title = "Discord client ID",
                            description = "From your Discord app — needed before Discord can link",
                            value = if (discordClientId.isBlank()) "Not set" else "Set",
                            onClick = { discordClientIdDialogOpen = true }
                        )
                    }
                    SettingsPage.GAMES -> {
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
                            onClick = { gamesAppsDialogOpen = true }
                        )
                        SettingValueRow(
                            icon = Icons.Filled.PlayArrow,
                            title = "Platforms",
                            description = "Manage linked platforms",
                            value = if (romFolders.isEmpty()) "Manage platforms" else "${romFolders.size} linked",
                            onClick = onOpenPlatforms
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
                            onClick = { romFoldersExpanded = !romFoldersExpanded }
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
                            TextButton(onClick = { showPerConsoleLinking = !showPerConsoleLinking }) {
                                Text(
                                    if (showPerConsoleLinking) "Hide single-console linking" else "Link a single console folder instead (unusual layouts)",
                                    style = OverclockedTypography.labelMedium,
                                    color = accent
                                )
                            }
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
                            TextButton(onClick = onRescan, enabled = !scanning) {
                                Text(
                                    if (scanning) "Scanning…" else "Rescan all folders",
                                    style = OverclockedTypography.labelMedium,
                                    color = accent
                                )
                            }
                        }
                        // Per-console settings — expands inline to the full UI.
                        SettingExpandRow(
                            icon = Icons.Filled.Settings,
                            title = "Per-console settings",
                            description = "Default emulator, drive mode & artwork",
                            value = "${GameSystem.romSystems.size + 1} consoles",
                            expanded = perConsoleExpanded,
                            onClick = { perConsoleExpanded = !perConsoleExpanded }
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
                                                style = OverclockedTypography.labelSmall,
                                                color = OverclockedColors.TextMuted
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
                                                            style = OverclockedTypography.labelMedium,
                                                            color = if (selected) accent.readableOn() else OverclockedColors.TextPrimary
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Text(
                                                "Drive mode",
                                                style = OverclockedTypography.labelSmall,
                                                color = OverclockedColors.TextMuted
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
                                                        style = OverclockedTypography.labelMedium,
                                                        color = if (defaultSelected) accent.readableOn() else OverclockedColors.TextPrimary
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
                                                            style = OverclockedTypography.labelMedium,
                                                            color = if (selected) accent.readableOn() else OverclockedColors.TextPrimary
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Text(
                                                "Artwork",
                                                style = OverclockedTypography.labelSmall,
                                                color = OverclockedColors.TextMuted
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
                    SettingsPage.DATA -> {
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
                    SettingsPage.ABOUT -> {
                        com.overclocked.launcher.ui.components.AboutCard()
                        // v0.4.2: Updates section — daily check toggle,
                        // manual check, and the in-launcher download.
                        if (repository != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            com.overclocked.launcher.ui.components.UpdatesCard(
                                repository = repository,
                                autoDownload = updateAutoDownload,
                                onAutoDownloadConsumed = onUpdateAutoDownloadConsumed
                            )
                        }
                    }
                }
            }
        }
    }

    // ---- Dialogs (one per text / slider / multi-choice option) ----

    if (profileDialogOpen) {
        var draft by remember { mutableStateOf(userName) }
        AlertDialog(
            onDismissRequest = { profileDialogOpen = false },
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
                    profileDialogOpen = false
                }) { Text("Save", color = accent, style = OverclockedTypography.labelLarge) }
            },
            dismissButton = {
                TextButton(onClick = { profileDialogOpen = false }) {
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
            onDismissRequest = { uiSizeDialogOpen = false },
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
                    TextButton(onClick = { draft = LauncherRepository.DEFAULT_UI_SCALE }) {
                        Text("Reset to standard", style = OverclockedTypography.labelMedium, color = accent)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUiScaleChanged(draft)
                    uiSizeDialogOpen = false
                }) { Text("Save", color = accent, style = OverclockedTypography.labelLarge) }
            },
            dismissButton = {
                TextButton(onClick = { uiSizeDialogOpen = false }) {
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
            onDismissRequest = { dockOpacityDialogOpen = false },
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
                    dockOpacityDialogOpen = false
                }) { Text("Save", color = accent, style = OverclockedTypography.labelLarge) }
            },
            dismissButton = {
                TextButton(onClick = { dockOpacityDialogOpen = false }) {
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
            onDismissRequest = { tileOpacityDialogOpen = false },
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
                    tileOpacityDialogOpen = false
                }) { Text("Save", color = accent, style = OverclockedTypography.labelLarge) }
            },
            dismissButton = {
                TextButton(onClick = { tileOpacityDialogOpen = false }) {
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
            onDismissRequest = { accentCustomDialogOpen = false },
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
                TextButton(onClick = { accentCustomDialogOpen = false }) { Text("Done", color = accent, style = OverclockedTypography.labelLarge) }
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
            onDismiss = { gamesAppsDialogOpen = false }
        )
    }

    if (outlineDialogOpen) {
        AlertDialog(
            onDismissRequest = { outlineDialogOpen = false },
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
                            style = OverclockedTypography.labelMedium,
                            color = OverclockedColors.TextMuted
                        )
                        TextButton(onClick = { onFocusOutlineColorChanged(null) }) {
                            Text("Follow accent", style = OverclockedTypography.labelMedium, color = accent)
                        }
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
                TextButton(onClick = { outlineDialogOpen = false }) { Text("Done", color = accent, style = OverclockedTypography.labelLarge) }
            },
            containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
        )
    }

    if (backgroundDialogOpen) {
        AlertDialog(
            onDismissRequest = { backgroundDialogOpen = false },
            title = { Text("Home background", color = OverclockedColors.TextPrimary, style = OverclockedTypography.headlineSmall) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "Applies to the home screen and the Games tab. Other screens keep the default dark background.",
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextMuted
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    StockWallpaperPicker(
                        currentGifUri = homeBackground.gifUri,
                        onApply = { uri, target ->
                            onStockBackgroundSelected(uri, target)
                            backgroundDialogOpen = false
                        }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    // v0.2.2 settings polish: one row of swatches —
                    // the old rows of 3 had the same overflow as the
                    // accent swatches (v0.1.10, item 5).
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        BuiltInBackground.entries.forEach { bg ->
                            val color = Color(bg.argb)
                            val selected = homeBackground.customImageUri == null &&
                                homeBackground.gifUri == null && homeBackground.builtIn == bg
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .then(
                                            if (selected) Modifier.border(2.dp, Color.White, CircleShape)
                                            else Modifier
                                        )
                                        .clickable { onBuiltInBackgroundSelected(bg) }.focusOutline(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Text("✓", color = Color.White, style = OverclockedTypography.labelMedium)
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(bg.label, style = OverclockedTypography.labelSmall, color = OverclockedColors.TextMuted)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onPickBackgroundImage(); backgroundDialogOpen = false },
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
                            onClick = { onPickBackgroundGif(); backgroundDialogOpen = false },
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
                    if (homeBackground.gifUri != null) {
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
                }
            },
            confirmButton = {
                TextButton(onClick = { backgroundDialogOpen = false }) { Text("Done", color = accent, style = OverclockedTypography.labelLarge) }
            },
            containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
        )
    }

    if (quickTogglesDialogOpen) {
        var selected by remember { mutableStateOf(quickSettingsToggles) }
        AlertDialog(
            onDismissRequest = { quickTogglesDialogOpen = false },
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
                    quickTogglesDialogOpen = false
                }) { Text("Save", color = accent, style = OverclockedTypography.labelLarge) }
            },
            dismissButton = {
                TextButton(onClick = { quickTogglesDialogOpen = false }) {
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
            onDismissRequest = { lockWidgetsDialogOpen = false },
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
                    lockWidgetsDialogOpen = false
                }) { Text("Save", color = accent, style = OverclockedTypography.labelLarge) }
            },
            dismissButton = {
                TextButton(onClick = { lockWidgetsDialogOpen = false }) {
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
            onDismissRequest = { apiKeyDialogOpen = false },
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
                    apiKeyDialogOpen = false
                }) { Text("Save", color = accent, style = OverclockedTypography.labelLarge) }
            },
            dismissButton = {
                TextButton(onClick = { apiKeyDialogOpen = false }) {
                    Text("Cancel", color = OverclockedColors.TextMuted, style = OverclockedTypography.labelLarge)
                }
            },
            containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
        )
    }

    // v0.4.3: Steam Web API key dialog (mirrors the SteamGridDB one).
    if (steamApiKeyDialogOpen) {
        var draft by remember { mutableStateOf(steamApiKey) }
        var testingKey by remember { mutableStateOf(false) }
        var keyTestResult by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { steamApiKeyDialogOpen = false },
            title = { Text("Steam Web API key", color = OverclockedColors.TextPrimary, style = OverclockedTypography.headlineSmall) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "Get a free key at steamcommunity.com/dev/apikey (sign in with Steam, pick any domain name), then paste it here. It is shown in plain text. It is stored on this device only and is only used to read your friends list. The key is never logged or shared. Your profile and friends list must both be Public for the friends list to load.",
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
                                onTestSteamApiKey(draft) { result ->
                                    testingKey = false
                                    keyTestResult = when (result) {
                                        SteamGridDb.KeyCheck.VALID -> "Key is valid ✓"
                                        SteamGridDb.KeyCheck.INVALID -> "Key was rejected (401). Check the key"
                                        SteamGridDb.KeyCheck.NETWORK_ERROR -> "Couldn't reach Steam. Check the connection and try again"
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
                    onSteamApiKeyChanged(draft)
                    steamApiKeyDialogOpen = false
                }) { Text("Save", color = accent, style = OverclockedTypography.labelLarge) }
            },
            dismissButton = {
                TextButton(onClick = { steamApiKeyDialogOpen = false }) {
                    Text("Cancel", color = OverclockedColors.TextMuted, style = OverclockedTypography.labelLarge)
                }
            },
            containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
        )
    }

    // v0.4.3: SteamID64 / vanity name dialog.
    if (steamIdDialogOpen) {
        var draft by remember { mutableStateOf(steamId64) }
        AlertDialog(
            onDismissRequest = { steamIdDialogOpen = false },
            title = { Text("SteamID64", color = OverclockedColors.TextPrimary, style = OverclockedTypography.headlineSmall) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "Your 17-digit Steam id (find it at steamid.io or in your profile URL), or your profile / vanity name — the launcher resolves a name to the id when it loads friends. Your profile and friends list must both be Public.",
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextMuted
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        label = { Text("SteamID64 or profile name", color = OverclockedColors.TextMuted) },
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
                    onSteamId64Changed(draft)
                    steamIdDialogOpen = false
                }) { Text("Save", color = accent, style = OverclockedTypography.labelLarge) }
            },
            dismissButton = {
                TextButton(onClick = { steamIdDialogOpen = false }) {
                    Text("Cancel", color = OverclockedColors.TextMuted, style = OverclockedTypography.labelLarge)
                }
            },
            containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
        )
    }

    // v0.4.3: Discord client ID dialog. The client ID is public by
    // design (it is not a secret); the client secret must never be
    // entered here or stored in the app.
    if (discordClientIdDialogOpen) {
        var draft by remember { mutableStateOf(discordClientId) }
        AlertDialog(
            onDismissRequest = { discordClientIdDialogOpen = false },
            title = { Text("Discord client ID", color = OverclockedColors.TextPrimary, style = OverclockedTypography.headlineSmall) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "From the Discord app you create in the Discord Developer Portal (see DISCORD_SETUP_0.4.3.md in the project for the full checklist). Paste the Application / Client ID here — it is public, not a secret. Until the app exists and Discord approves it, the Discord tab shows the setup steps instead of a link button.",
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextMuted
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        label = { Text("Client ID", color = OverclockedColors.TextMuted) },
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
                    onDiscordClientIdChanged(draft)
                    discordClientIdDialogOpen = false
                }) { Text("Save", color = accent, style = OverclockedTypography.labelLarge) }
            },
            dismissButton = {
                TextButton(onClick = { discordClientIdDialogOpen = false }) {
                    Text("Cancel", color = OverclockedColors.TextMuted, style = OverclockedTypography.labelLarge)
                }
            },
            containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
        )
    }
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
private fun SidebarItem(page: SettingsPage, selected: Boolean, onClick: () -> Unit) {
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
        Column {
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
    trailing: @Composable RowScope.() -> Unit = {}
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = com.overclocked.launcher.ui.components.GlassFill),
        border = com.overclocked.launcher.ui.theme.TileBorder,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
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
        Text(
            "›",
            style = OverclockedTypography.titleMedium,
            color = OverclockedColors.TextMuted,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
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
 * B69/B70: the "Stock live wallpapers" section of the background picker.
 * Rows of two animated thumbnails (plain Rows, no nested scrolling), a
 * live preview of the picked wallpaper, the Both / Home only / Lock only
 * target pill and an Accept button. Picking a tile only updates the
 * preview; nothing is applied until "Use this wallpaper".
 */
@Composable
private fun StockWallpaperPicker(
    currentGifUri: String?,
    onApply: (String, com.overclocked.launcher.data.BackgroundTarget) -> Unit,
) {
    val accent = LocalAccentColor.current
    var picked by remember { mutableStateOf<String?>(null) }
    var target by remember { mutableStateOf(com.overclocked.launcher.data.BackgroundTarget.BOTH) }
    Text("Stock live wallpapers", color = OverclockedColors.TextPrimary, style = OverclockedTypography.titleSmall)
    Text(
        com.overclocked.launcher.data.STOCK_WALLPAPER_CREDIT,
        color = OverclockedColors.TextMuted,
        style = OverclockedTypography.labelSmall
    )
    Spacer(modifier = Modifier.height(8.dp))
    com.overclocked.launcher.data.STOCK_WALLPAPERS.chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            row.forEach { wp ->
                val selected = (picked ?: currentGifUri) == wp.assetUri
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                        .then(
                            if (selected) Modifier.border(2.dp, accent, androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                            else Modifier
                        )
                        .clickable { picked = wp.assetUri }
                        .focusOutline()
                ) {
                    com.overclocked.launcher.ui.components.AnimatedGifView(
                        uriString = wp.assetUri,
                        modifier = Modifier.fillMaxWidth().height(72.dp)
                    )
                    Text(
                        wp.label,
                        color = if (selected) accent else OverclockedColors.TextMuted,
                        style = OverclockedTypography.labelSmall,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }
            if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
    val previewUri = picked
    if (previewUri != null) {
        com.overclocked.launcher.ui.components.AnimatedGifView(
            uriString = previewUri,
            maxDim = 720,
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            com.overclocked.launcher.data.BackgroundTarget.entries.forEach { t ->
                val on = t == target
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (on) accent else OverclockedColors.CardElevated)
                        .clickable { target = t }
                        .focusOutline()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        t.label,
                        color = if (on) Color.White else OverclockedColors.TextPrimary,
                        style = OverclockedTypography.labelMedium
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = { onApply(previewUri, target) },
            colors = ButtonDefaults.buttonColors(containerColor = accent)
        ) { Text("Use this wallpaper", color = Color.White, style = OverclockedTypography.labelLarge) }
    }
}
