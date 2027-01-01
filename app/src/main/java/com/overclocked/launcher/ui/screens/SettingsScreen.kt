package com.overclocked.launcher.ui.screens

import androidx.compose.ui.draw.alpha
import kotlin.math.roundToInt
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.focusable
import androidx.compose.foundation.background
import android.widget.Toast
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import com.overclocked.launcher.controlcenter.glow
import com.overclocked.launcher.ui.theme.clickable
import androidx.compose.foundation.clickable as foundationClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import com.overclocked.launcher.ui.components.AlertDialog
import com.overclocked.launcher.ui.components.StockWallpaperTile
import com.overclocked.launcher.data.StockWallpapers
import com.overclocked.launcher.ui.components.AnimatedGifView
import com.overclocked.launcher.ui.components.Dialog as HouseDialog
import com.overclocked.launcher.ui.components.HomeBackgroundLayer
import com.overclocked.launcher.ui.components.SteamQrSignIn
import com.overclocked.launcher.ui.components.RetroshelfLinkFlow
import com.overclocked.launcher.ui.components.OchqLinkFlow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.em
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
import com.overclocked.launcher.data.Retroshelf
import com.overclocked.launcher.data.Ochq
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
import com.overclocked.launcher.data.EnhancedAccess
import com.overclocked.launcher.data.ResumeDiagnostics
import com.overclocked.launcher.data.QuickSettingsToggleDefaults
import com.overclocked.launcher.data.uiDisplayPercent
import com.overclocked.launcher.data.RomScanner
import com.overclocked.launcher.data.SteamGridDb
import com.overclocked.launcher.data.StockWallpaper
import com.overclocked.launcher.data.stockWallpaperLabelFor
import com.overclocked.launcher.data.AppUpdate
import com.overclocked.launcher.data.DetectedGpu
import com.overclocked.launcher.data.DownloadManager
import com.overclocked.launcher.data.DownloadsHub
import com.overclocked.launcher.data.UpdateAlerts
import com.overclocked.launcher.data.GitHubBudget
import com.overclocked.launcher.data.UpdateSchedule
import com.overclocked.launcher.data.DriverAsset
import com.overclocked.launcher.data.DriverEntry
import com.overclocked.launcher.data.DriverRelease
import com.overclocked.launcher.data.DriversCache
import com.overclocked.launcher.data.EmulatorCatalog
import com.overclocked.launcher.data.EmulatorEntry
import com.overclocked.launcher.data.GpuChip
import com.overclocked.launcher.data.GpuDetect
import com.overclocked.launcher.controlcenter.CcIcons
import com.overclocked.launcher.ui.components.Kicker
import com.overclocked.launcher.ui.components.LocalStatusPillAnchor
import com.overclocked.launcher.ui.components.PillButton
import com.overclocked.launcher.ui.components.rememberArtworkBitmap
import com.overclocked.launcher.ui.theme.ChamferShape
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.readableOn
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.content.pm.PackageManager
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.layout.ContentScale

/** Preset accent colors. White is included — the picker handles contrast. */
private val ACCENT_PRESETS = listOf(
    "Coral" to 0xFFE05A4E.toInt(),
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
/** Equalizer-bars icon for the Radio rail row (approved mockup). */
private val RadioEqIcon: ImageVector = ImageVector.Builder(
    name = "RadioEq", defaultWidth = 24.dp, defaultHeight = 24.dp,
    viewportWidth = 24f, viewportHeight = 24f
).apply {
    // Same addPath/addPathNodes pattern as CcIcons (the pathFill/
    // pathStroke parameter names don't exist on this BOM).
    fun bar(x: Float, top: Float, h: Float) {
        addPath(
            pathData = addPathNodes("M$x,$top h2.6 v$h h-2.6 z"),
            fill = SolidColor(Color.Black)
        )
    }
    bar(3.2f, 9f, 6f); bar(7.6f, 5f, 14f); bar(12f, 10f, 4f); bar(16.4f, 3.5f, 17f); bar(20.2f, 8f, 8f)
}.build()

/** Palette icon for the Themes sidebar tab. */
private val ThemesPaletteIcon: ImageVector = ImageVector.Builder(
    name = "ThemesPalette", defaultWidth = 24.dp, defaultHeight = 24.dp,
    viewportWidth = 24f, viewportHeight = 24f
).apply {
    addPath(
        pathData = addPathNodes("M12,3c-4.4,0 -8,3.1 -8,7.2 0,2.6 1.6,4.8 4,5.8v1.5c0,1.4 1.1,2.5 2.5,2.5h1c0.8,0 1.5,-0.7 1.5,-1.5v-1.2c1.1,-0.2 2.2,-0.7 3.1,-1.4C19.4,14.3 20,12.4 20,10.2 20,6.1 16.4,3 12,3z"),
        fill = SolidColor(Color.Black)
    )
    addPath(pathData = addPathNodes("M7.2,10.2m-1.2,0a1.2,1.2 0,1 1,2.4 0a1.2,1.2 0,1 1,-2.4 0"), fill = SolidColor(Color.Black))
    addPath(pathData = addPathNodes("M10.2,7.4m-1.2,0a1.2,1.2 0,1 1,2.4 0a1.2,1.2 0,1 1,-2.4 0"), fill = SolidColor(Color.Black))
    addPath(pathData = addPathNodes("M14.2,7.4m-1.2,0a1.2,1.2 0,1 1,2.4 0a1.2,1.2 0,1 1,-2.4 0"), fill = SolidColor(Color.Black))
    addPath(pathData = addPathNodes("M16.8,10.4m-1.2,0a1.2,1.2 0,1 1,2.4 0a1.2,1.2 0,1 1,-2.4 0"), fill = SolidColor(Color.Black))
}.build()

internal enum class SettingsPage(
    val title: String,
    val subtitle: String,
    val icon: ImageVector
) {
    DOWNLOADS("Downloads & updates", "Everything that checks GitHub, in one place: Rift itself, emulators, and GPU drivers.", Icons.Filled.ExitToApp),
    APPEARANCE("Appearance", "How Rift looks: you, the theme, the home screen, and the library tiles.", Icons.Filled.Star),
    THEMES("Themes", "Built-in looks, remixes, and shareable .rifttheme packs.", ThemesPaletteIcon),
    LIBRARY("Library", "Your games: where they live, how they launch, and how they get their art.", Icons.Filled.List),
    RADIO("Radio", "Home-screen music by Rios: the station, the tracks, and the download pack.", RadioEqIcon),
    OVERLAYS("Overlays & panels", "Everything Rift draws over other apps, and the permissions that let it.", Icons.Filled.Notifications),
    ACCOUNTS("Accounts", "The services Rift talks to. All optional, never forced.", Icons.Filled.Person),
    SYSTEM("System", "The controller, the screens, your data, and what build you're on.", Icons.Filled.Settings)
}

private fun settingsPageForName(name: String?): SettingsPage = when (name) {
    "APPEARANCE", "CUSTOMIZATION", "DISPLAY", "SOUND" -> SettingsPage.APPEARANCE
    "THEMES", "THEME" -> SettingsPage.THEMES
    "LIBRARY", "GAMES", "ARTWORK" -> SettingsPage.LIBRARY
    "RADIO", "MUSIC" -> SettingsPage.RADIO
    "DOWNLOADS", "ABOUT", "PAYLOADS" -> SettingsPage.DOWNLOADS
    "OVERLAYS", "CONTROLS", "CONTROL_PANEL", "CONTROL" -> SettingsPage.OVERLAYS
    "ACCOUNTS", "SOCIAL" -> SettingsPage.ACCOUNTS
    "SYSTEM", "DATA", "ABOUT_RIFT" -> SettingsPage.SYSTEM
    else -> SettingsPage.DOWNLOADS
}

internal fun settingsPageTitle(page: SettingsPage): String {
    val base = com.overclocked.launcher.ui.theme.themeBaseId()
    return when {
        base == "cyber" && page == SettingsPage.DOWNLOADS -> "Payloads"
        base == "aero" && page == SettingsPage.DOWNLOADS -> "Downloads"
        else -> page.title
    }
}

internal fun settingsPageSubtitle(page: SettingsPage): String {
    val cyber = com.overclocked.launcher.ui.theme.themeBaseId() == "cyber"
    return settingsCopy(
        if (cyber && page == SettingsPage.DOWNLOADS) {
            "Emulators and GPU drivers from the same Rift download sources."
        } else page.subtitle,
    )
}

private data class SettingEntry(
    val id: String,
    val page: SettingsPage,
    val group: String,
    val parentFoldId: String? = null,
    val name: String,
    val description: String,
    val keywords: String = ""
) {
    val haystack: String get() = listOf(name, description, page.title, group, parentFoldName(parentFoldId), keywords).joinToString(" ").lowercase()
}

private fun parentFoldName(id: String?): String = when (id) {
    "menu_bar" -> "Menu bar"
    "metadata_sources" -> "Metadata sources"
    "panel_appearance" -> "Panel appearance"
    "discord" -> "Discord"
    "emulators" -> "Emulators"
    "gpu_drivers" -> "GPU drivers"
    else -> ""
}

// 0.5.8 gate: the six Displays entries (ids "dual_screen*") are
// filtered out while DualScreenPrefs.DUAL_SCREEN_SHIPPED is false,
// so neither the System page nor search can reach dual-screen.
// The entries and their row handlers stay in the file untouched;
// flipping the flag in 0.6.0 brings the whole group back.
private val SETTING_ENTRIES: List<SettingEntry> = listOf(
    SettingEntry("profile_name", SettingsPage.APPEARANCE, "You & theme", name = "Profile name", description = "Your name for the home greeting"),
    SettingEntry("home_background", SettingsPage.APPEARANCE, "You & theme", name = "Home background", description = "Color or image behind home and Games", keywords = "wallpaper gif image"),
    SettingEntry("accent_color", SettingsPage.APPEARANCE, "You & theme", name = "Accent color", description = "Restyles the whole launcher at once", keywords = "pink color theme"),
    SettingEntry("focus_outline", SettingsPage.APPEARANCE, "You & theme", name = "Focus outline", description = "Color and shape of the focus ring"),
    SettingEntry("home_layout", SettingsPage.APPEARANCE, "Home & layout", name = "Home layout", description = "Flip between pages, or scroll. Extra pages are added from home", keywords = "pages scroll down right"),
    SettingEntry("ui_size", SettingsPage.APPEARANCE, "Home & layout", name = "UI size", description = "Scale tiles, text, dock and drawer together", keywords = "scale percent"),
    SettingEntry("tile_transparency", SettingsPage.APPEARANCE, "Home & layout", name = "Tile transparency", description = "How see-through home and Games tiles are", keywords = "opacity slider"),
    SettingEntry("solid_tiles", SettingsPage.APPEARANCE, "Home & layout", name = "Solid tiles", description = "Tiles fully opaque, ignores the transparency slider", keywords = "opaque solid tiles transparency"),
    SettingEntry("reduce_effects", SettingsPage.APPEARANCE, "Home & layout", name = "Reduce effects", description = "Solid tiles and no auto-scrolling rows. Smoother on busy screens"),
    SettingEntry("quick_settings_toggles", SettingsPage.APPEARANCE, "Home & layout", name = "Quick settings toggles", description = "Which toggles appear on the Quick settings home widget"),
    SettingEntry("menu_bar", SettingsPage.APPEARANCE, "Home & layout", name = "Menu bar", description = "Size, position, auto-hide, labels & transparency", keywords = "dock"),
    SettingEntry("menu_bar_size", SettingsPage.APPEARANCE, "Home & layout", "menu_bar", "Menu bar size", "How big the bottom dock is", "dock small standard large"),
    SettingEntry("menu_bar_position", SettingsPage.APPEARANCE, "Home & layout", "menu_bar", "Menu bar position", "Where the dock sits", "dock left center right"),
    SettingEntry("menu_bar_auto_hide", SettingsPage.APPEARANCE, "Home & layout", "menu_bar", "Menu bar auto-hide", "Hide the dock after a while idle", "dock hide"),
    SettingEntry("menu_bar_labels", SettingsPage.APPEARANCE, "Home & layout", "menu_bar", "Menu bar labels", "Labels under the dock icons", "dock"),
    SettingEntry("dock_transparency", SettingsPage.APPEARANCE, "Home & layout", "menu_bar", "Dock transparency", "How see-through the dock is", "menu bar opacity slider"),
    SettingEntry("custom_icon_pack", SettingsPage.APPEARANCE, "Customization", name = "Icon pack", description = "Console icons independent of the theme. Import your own pack", keywords = "icons pack png svg gif import"),
    SettingEntry("custom_icon_community", SettingsPage.APPEARANCE, "Customization", name = "Community icon packs", description = "Links to author pages. Download there, then import", keywords = "community icons github"),
    SettingEntry("custom_sound_pack", SettingsPage.APPEARANCE, "Customization", name = "Sound pack", description = "Focus, menu, select, and launch sounds. Toast sound stays separate", keywords = "sound audio focus launch menu volume"),
    SettingEntry("custom_call_sound", SettingsPage.APPEARANCE, "Customization", name = "Call sound", description = "Incoming Discord call sound. Import your own file or change the volume", keywords = "discord call ring ringtone sound audio volume"),
    SettingEntry("custom_fonts", SettingsPage.APPEARANCE, "Customization", name = "Fonts", description = "Upload TTF or OTF fonts for titles and body. Font system C is the default", keywords = "font ttf otf type"),
    SettingEntry("custom_colors", SettingsPage.APPEARANCE, "Customization", name = "Custom colors", description = "Background, tiles, text, and focus. Color wheel and hex code", keywords = "color wheel hex background tiles"),
    SettingEntry("custom_glyphs", SettingsPage.APPEARANCE, "Customization", name = "Button glyph style", description = "Override the theme glyph style. Follow theme is the default", keywords = "glyphs buttons xbox nintendo playstation"),
    SettingEntry("custom_library_view", SettingsPage.APPEARANCE, "Customization", name = "Library view", description = "Grid, list, or carousel. Grid is the default", keywords = "grid list carousel cover flow"),
    SettingEntry("custom_animation", SettingsPage.APPEARANCE, "Customization", name = "Animation", description = "Transition style and speed. Reduce effects still turns motion off", keywords = "animation speed instant slide fade"),
    SettingEntry("games_grid", SettingsPage.APPEARANCE, "Library look", name = "Games grid", description = "How many tiles across in the Games tab", keywords = "columns across"),
    SettingEntry("game_counts", SettingsPage.APPEARANCE, "Library look", name = "Game counts on tiles", description = "Show game counts on console tiles"),
    SettingEntry("console_tile_labels", SettingsPage.APPEARANCE, "Library look", name = "Console tile labels", description = "Where the console name sits on its tile", keywords = "below on tile underneath corner"),
    SettingEntry("games_widget", SettingsPage.APPEARANCE, "Library look", name = "Games widget", description = "How the home Games widget shows your library", keywords = "covers box art hero collage"),
    SettingEntry("clock_format", SettingsPage.APPEARANCE, "Status bar", name = "Clock format", description = "12-hour or 24-hour clock"),
    SettingEntry("battery_display", SettingsPage.APPEARANCE, "Status bar", name = "Battery display", description = "How the battery shows in the status bar", keywords = "percent icon inside number"),
    SettingEntry("battery_level_colors", SettingsPage.APPEARANCE, "Status bar", name = "Battery level colors", description = "Use green, yellow, and red battery fills. Off keeps the battery monochrome", keywords = "battery color green yellow red monochrome"),
    SettingEntry("theme_browse", SettingsPage.THEMES, "Library", name = "Theme library", description = "Built-in themes, remixes, import and export", keywords = "theme pack rifttheme remix"),
    SettingEntry("theme_test_blade", SettingsPage.THEMES, "Testing", name = "Test Blade notification", description = "Sample Blade in the selected theme style", keywords = "blade toast test theme"),
    SettingEntry("radio_enabled", SettingsPage.RADIO, "Playback", name = "Rift Radio", description = "Home-screen music by Rios, while you cruise the library", keywords = "radio music songs play"),
    SettingEntry("radio_mix", SettingsPage.RADIO, "Playback", name = "Mix", description = "Quieter instrumental bed under the home screen", keywords = "radio bed full mix"),
    SettingEntry("radio_volume", SettingsPage.RADIO, "Playback", name = "Volume", description = "Radio only, games keep their own volume", keywords = "radio volume loud"),
    SettingEntry("radio_lofi", SettingsPage.RADIO, "Playback", name = "Lo-fi", description = "Trims lows and highs for a radio sound, more is more muffled", keywords = "lofi lo-fi radio muffled lowpass filter"),
    SettingEntry("radio_shuffle", SettingsPage.RADIO, "Playback", name = "Shuffle", description = "Mix up the order every session", keywords = "radio shuffle order"),
    SettingEntry("radio_packs", SettingsPage.RADIO, "Packs", name = "Packs", description = "Pack 1, Pack 2 and your own My Pack, rate tracks to tune your rotation", keywords = "radio packs tracks songs stars rate my pack download delete"),
    SettingEntry("radio_use_stars", SettingsPage.RADIO, "Rotation", name = "Use my stars", description = "Your ratings set how often tracks play. Off returns rotation to Rios's tiers, your ratings are kept, not deleted.", keywords = "radio stars ratings rotation tiers"),
    SettingEntry("radio_rated", SettingsPage.RADIO, "Rotation", name = "Rated tracks", description = "Ratings live on this device only", keywords = "radio stars ratings reset"),
    SettingEntry("radio_pack", SettingsPage.RADIO, "Storage", name = "Pack storage", description = "Tracks live in Rift Launcher/Radio, tap to download or repair", keywords = "radio download pack storage delete repair"),
    SettingEntry("radio_diagnostics", SettingsPage.RADIO, "Diagnostics", name = "Radio diagnostics", description = "Last lock/unlock events: pause reason, unlock triggers, focus result, player state", keywords = "radio diagnostics debug log unlock lock resume"),
    SettingEntry("rom_folders", SettingsPage.LIBRARY, "Folders", name = "ROM folders", description = "Link your ROM folder once, detect consoles", keywords = "folder linked systems"),
    SettingEntry("droiddeck_folder", SettingsPage.LIBRARY, "Folders", name = "DroidDeck games folder", description = "Import DroidDeck's .steam files into Steam / PC", keywords = "steam folder"),
    SettingEntry("platforms", SettingsPage.LIBRARY, "Platforms & launching", name = "Platforms", description = "Manage linked platforms", keywords = "manage consoles"),
    SettingEntry("games_apps", SettingsPage.LIBRARY, "Platforms & launching", name = "Games & apps", description = "Playtime only counts games. Review and toggle each app", keywords = "review apps playtime"),
    SettingEntry("artwork", SettingsPage.LIBRARY, "Artwork & metadata", name = "Artwork", description = "View & scrape game art", keywords = "open scrape"),
    SettingEntry("scrape_all", SettingsPage.LIBRARY, "Artwork & metadata", name = "Scrape all metadata", description = "Descriptions, facts and videos for every game", keywords = "run fetch"),
    SettingEntry("metadata_sources", SettingsPage.LIBRARY, "Artwork & metadata", name = "Metadata sources", description = "Six sources · ScreenScraper shared by default, the rest optional", keywords = "api key sources"),
    SettingEntry("screenscraper", SettingsPage.LIBRARY, "Artwork & metadata", "metadata_sources", "ScreenScraper", "Primary source, art, videos, manuals", "api key shared"),
    SettingEntry("steamgriddb", SettingsPage.LIBRARY, "Artwork & metadata", "metadata_sources", "SteamGridDB API key", "Free image key from steamgriddb.com", "api key"),
    SettingEntry("thegamesdb", SettingsPage.LIBRARY, "Artwork & metadata", "metadata_sources", "TheGamesDB API key", "Descriptions, art and screenshots", "api key"),
    SettingEntry("mobygames", SettingsPage.LIBRARY, "Artwork & metadata", "metadata_sources", "MobyGames API key", "Descriptions, screenshots and covers", "api key"),
    SettingEntry("igdb", SettingsPage.LIBRARY, "Artwork & metadata", "metadata_sources", "IGDB", "Descriptions, trailers and ratings. Free Twitch app", "api key"),
    SettingEntry("emumovies", SettingsPage.LIBRARY, "Artwork & metadata", "metadata_sources", "EmuMovies", "Gameplay videos and manuals. Member account", "api key"),
    SettingEntry("rift_auto_update", SettingsPage.DOWNLOADS, "Rift", name = "Check for updates automatically", description = "On launch, on wake, and daily in the background", keywords = "rift update auto"),
    SettingEntry("rift_check_now", SettingsPage.DOWNLOADS, "Rift", name = "Check for updates", description = "Installing is still up to you", keywords = "rift update check now download"),
    SettingEntry("rift_test_update_screen", SettingsPage.DOWNLOADS, "Rift", name = "Test update screen", description = "Preview the update-available screen with the latest GitHub release", keywords = "rift update test preview screen"),
    SettingEntry("update_alerts", SettingsPage.DOWNLOADS, "Emulator & driver alerts", name = "Update alerts", description = "Toast when an emulator or GPU driver publishes a new release", keywords = "github toast"),
    SettingEntry("daily_check_time", SettingsPage.DOWNLOADS, "Emulator & driver alerts", name = "Daily check time", description = "When the background check runs, device-local", keywords = "automatic custom schedule"),
    SettingEntry("emulators", SettingsPage.DOWNLOADS, "Get more", name = "Emulators", description = "Every emulator Rift can launch into, from its official source", keywords = "browse download apk"),
    SettingEntry("gpu_drivers", SettingsPage.DOWNLOADS, "Get more", name = "GPU drivers", description = "Turnip builds filtered to this device", keywords = "turnip driver versions"),
    SettingEntry("toasts_over_apps", SettingsPage.OVERLAYS, "Toasts", name = "Toasts over other apps", description = "Milestones, updates, and messages pop up over games and apps", keywords = "toast overlay games"),
    SettingEntry("toast_sound", SettingsPage.OVERLAYS, "Sounds", name = "Toast sound", description = "A soft blade shink when a Rift toast pops up", keywords = "sound shink blade toast audio"),
    SettingEntry("toast_volume", SettingsPage.OVERLAYS, "Sounds", name = "Toast volume", description = "How loud the toast shink is", keywords = "sound volume loud"),
    SettingEntry("toast_sound_preview", SettingsPage.OVERLAYS, "Sounds", name = "Preview toast sound", description = "Hear the shink at the current volume", keywords = "sound preview play test"),
    SettingEntry("volume_overlay", SettingsPage.OVERLAYS, "Volume", name = "Volume overlay", description = "Rift volume controls instead of the Android panel", keywords = "volume overlay accessibility rocker mute"),
    SettingEntry("cc_in_games", SettingsPage.OVERLAYS, "Control center", name = "Control center in games", description = "Hold Select, press R3 in any game or emulator", keywords = "panel select r3"),
    SettingEntry("cc_edge_handle", SettingsPage.OVERLAYS, "Control center", name = "Control center edge handle", description = "Swipe in or tap the screen edge over any app", keywords = "panel edge swipe"),
    SettingEntry("panel_appearance", SettingsPage.OVERLAYS, "Control center", name = "Panel appearance", description = "Visibility, side, width & the AYN side bar", keywords = "control center panel"),
    SettingEntry("edge_handle_visibility", SettingsPage.OVERLAYS, "Control center", "panel_appearance", "Edge handle visibility", "At 0% the handle is invisible, but its edge still opens the panel", "slider panel"),
    SettingEntry("panel_visibility", SettingsPage.OVERLAYS, "Control center", "panel_appearance", "Panel visibility", "How solid the control center glass is", "slider panel glass"),
    SettingEntry("panel_side", SettingsPage.OVERLAYS, "Control center", "panel_appearance", "Panel side", "Which edge the control center slides in from", "left right panel"),
    SettingEntry("panel_width", SettingsPage.OVERLAYS, "Control center", "panel_appearance", "Panel width", "", "slim standard wide narrow medium panel"),
    SettingEntry("ayn_side_bar", SettingsPage.OVERLAYS, "Control center", "panel_appearance", "AYN side bar", "AYN's stock Floating Icon strip, off so it doesn't overlap Rift's handle", "floating icon panel"),
    SettingEntry("lock_screen", SettingsPage.OVERLAYS, "Lock screen", name = "Lock screen", description = "Wake screen over the system lock"),
    SettingEntry("lock_screen_widgets", SettingsPage.OVERLAYS, "Lock screen", name = "Lock screen widgets", description = "Widgets shown on the lock screen", keywords = "choose widgets"),
    SettingEntry("lock_screen_privacy", SettingsPage.OVERLAYS, "Lock screen", name = "Hide content while locked", description = "Shows app names only, and hides Nexus details, last game, and now playing", keywords = "privacy private notifications"),
    SettingEntry("fingerprint_unlock", SettingsPage.OVERLAYS, "Lock screen", name = "Fingerprint unlock", description = "Keeps fingerprint working while the Rift lock screen is showing", keywords = "accessibility allowed"),
    SettingEntry("display_over_apps", SettingsPage.OVERLAYS, "Permissions", name = "Display over other apps", description = "Lets toasts, the control center, and the lock screen appear over games", keywords = "permission allowed overlay toast"),
    SettingEntry("notification_access", SettingsPage.OVERLAYS, "Permissions", name = "Notification access", description = "Lets the lock screen show notifications", keywords = "permission allowed lock"),
    SettingEntry("modify_system_settings", SettingsPage.OVERLAYS, "Permissions", name = "Modify system settings", description = "Lets the fan, performance and refresh rate tiles change device settings", keywords = "permission allowed panel"),
    SettingEntry("retroachievements", SettingsPage.ACCOUNTS, "Linked services", name = "RetroAchievements", description = "Achievement sets in your library, signed in with username + API key", keywords = "signed in ra api key"),
    SettingEntry("steam_sign_in", SettingsPage.ACCOUNTS, "Linked services", name = "Steam sign-in", description = "Sign in with the Steam app, scan the QR code", keywords = "signed in qr"),
    SettingEntry("discord", SettingsPage.ACCOUNTS, "Linked services", name = "Discord", description = "Connected. Friends show in the L2 panel", keywords = "link friends"),
    SettingEntry("discord_link", SettingsPage.ACCOUNTS, "Linked services", "discord", "Link Discord", "Tap to link with the Social SDK. The Discord app must be installed", "connect"),
    SettingEntry("discord_reset", SettingsPage.ACCOUNTS, "Linked services", "discord", "Reset Discord", "Clear Rift's saved Discord login, tokens and friends, then link again", "reset"),
    SettingEntry("retroshelf", SettingsPage.ACCOUNTS, "Linked services", name = "Retroshelf", description = "Sync finished play sessions to your Retroshelf shelf", keywords = "link sync play sessions handheld"),
    SettingEntry("retroshelf_link", SettingsPage.ACCOUNTS, "Linked services", "retroshelf", "Link Retroshelf", "Show a code and QR so you can approve this handheld", "connect qr"),
    SettingEntry("retroshelf_autosync", SettingsPage.ACCOUNTS, "Linked services", "retroshelf", "Auto-sync", "Upload queued sessions when a game ends, Rift returns, or the network comes back", "automatic"),
    SettingEntry("retroshelf_last_sync", SettingsPage.ACCOUNTS, "Linked services", "retroshelf", "Last synced", "When Retroshelf last accepted a session batch", "time"),
    SettingEntry("retroshelf_pending", SettingsPage.ACCOUNTS, "Linked services", "retroshelf", "Pending sessions", "Sessions waiting to upload", "queue"),
    SettingEntry("retroshelf_sync_now", SettingsPage.ACCOUNTS, "Linked services", "retroshelf", "Sync now", "Upload any queued play sessions", "upload"),
    SettingEntry("retroshelf_unlink", SettingsPage.ACCOUNTS, "Linked services", "retroshelf", "Unlink", "Stop syncing and clear this handheld's Retroshelf link", "disconnect"),
    SettingEntry("ochq", SettingsPage.ACCOUNTS, "Linked services", name = "Nexus", description = "Sign in to sync your Gamer Card and see Nexus friends", keywords = "ochq nexus account sign in gamer card friends"),
    SettingEntry("ochq_sign_in", SettingsPage.ACCOUNTS, "Linked services", "ochq", "Sign in", "Show a code and QR so you can approve this handheld", "connect qr"),
    SettingEntry("ochq_username", SettingsPage.ACCOUNTS, "Linked services", "ochq", "Username", "Nexus username for this sign-in", "account"),
    SettingEntry("ochq_device", SettingsPage.ACCOUNTS, "Linked services", "ochq", "This device", "Handheld name sent with Gamer Card sync", "device"),
    SettingEntry("ochq_sync", SettingsPage.ACCOUNTS, "Linked services", "ochq", "Sync Gamer Card", "Upload this handheld's stats and show merged totals", "sync"),
    SettingEntry("ochq_last_sync", SettingsPage.ACCOUNTS, "Linked services", "ochq", "Last synced", "When Nexus last accepted a Gamer Card sync", "time"),
    SettingEntry("ochq_sync_now", SettingsPage.ACCOUNTS, "Linked services", "ochq", "Sync now", "Upload this handheld's Gamer Card now", "upload"),
    SettingEntry("ochq_sign_out", SettingsPage.ACCOUNTS, "Linked services", "ochq", "Sign out", "Unlink this handheld and clear the saved token", "disconnect"),
    SettingEntry("ochq_compat_prompts", SettingsPage.ACCOUNTS, "Linked services", "ochq", "Ask how games ran", "After a session of about 10 minutes, offer a one-tap compatibility report", "compat report rating"),
    SettingEntry("ochq_preview_invite", SettingsPage.ACCOUNTS, "Linked services", "ochq", "Preview invite", "Show the one-time Nexus invite popup", "preview invite onboarding"),
    SettingEntry("controller", SettingsPage.SYSTEM, "Controller", name = "Controller", description = "Button glyphs shown in hints and prompts", keywords = "xbox nintendo playstation glyphs"),
    SettingEntry("controller_hints", SettingsPage.SYSTEM, "Controller", name = "Controller hints", description = "Show bottom-right button hints (RB/LB, A, Y, R2)"),
    SettingEntry("dual_screen", SettingsPage.SYSTEM, "Displays", name = "Dual screen", description = "Use the second screen for Milestones and achievements on dual-screen handhelds like the AYN Thor", keywords = "dual screen thor second display bottom 0.6.0"),
    SettingEntry("dual_screen_status_bar", SettingsPage.SYSTEM, "Displays", name = "Status bar", description = "Choose which screen shows Rift's status bar on dual-screen handhelds. Only one screen shows it.", keywords = "dual screen status bar pill top bottom thor"),
    SettingEntry("dual_screen_bottom", SettingsPage.SYSTEM, "Displays", name = "Bottom screen", description = "What the bottom screen shows when the current view has nothing for it", keywords = "dual screen bottom control panel apps home thor"),
    SettingEntry("dual_screen_director", SettingsPage.SYSTEM, "Displays", name = "Director mode", description = "Show the focused game on the other screen as a scaled preview, as if it were running", keywords = "dual screen director preview hero thor"),
    SettingEntry("dual_screen_swap", SettingsPage.SYSTEM, "Displays", name = "Swap screens", description = "Put the Milestone Map and game art on the bottom screen, and the lists on the top screen", keywords = "dual screen swap flip orientation thor"),
    SettingEntry("dual_screen_preview", SettingsPage.SYSTEM, "Displays", name = "Single-screen preview (testing)", description = "Testing aid, not a user feature. Simulates the dual-screen split on one screen: shows only the top view or only the bottom view. Flip with the on-screen button or Select.", keywords = "debug testing preview single screen simulate dual odin"),
    SettingEntry("enhanced_access", SettingsPage.SYSTEM, "Device access", name = "Enhanced device access", description = "True task-level resume for games, using this device's built-in service bridge", keywords = "resume root pserver task jump back in"),
    SettingEntry("resume_diagnostics", SettingsPage.SYSTEM, "Device access", name = "Resume diagnostics", description = "Last Jump Back In events: liveness reads, fold decisions, bring-forward results", keywords = "resume diagnostics debug log liveness"),
    SettingEntry("permissions_setup", SettingsPage.SYSTEM, "Data & setup", name = "Permissions & setup", description = "Re-run the setup wizard", keywords = "open wizard"),
    SettingEntry("data_folder", SettingsPage.SYSTEM, "Data & setup", name = "Launcher data folder", description = "Where scraped images and files live", keywords = "internal storage folder"),
    SettingEntry("share_setup", SettingsPage.THEMES, "Library", name = "Share setup", description = "Export or import theme, home layout, widgets, overlay tiles, and customization layers as one file", keywords = "setup share import export rifttheme"),
    SettingEntry("backup_restore", SettingsPage.SYSTEM, "Data & setup", name = "Backup and restore", description = "Save Rift settings, layouts, playlists, milestones, themes, and per-game profiles. Login tokens stay out.", keywords = "backup restore"),
    SettingEntry("about_rift", SettingsPage.SYSTEM, "About", name = "Rift", description = "Version and info. Update checks live in Downloads and updates", keywords = "about version")
).filter { com.overclocked.launcher.data.DualScreenPrefs.DUAL_SCREEN_SHIPPED || !it.id.startsWith("dual_screen") }

private fun settingEntry(id: String): SettingEntry = SETTING_ENTRIES.first { it.id == id }

@Composable
fun SettingsScreen(
    // v0.1.12: the home-style params are gone — the styles are
    // widgets now.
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
    onSwitch2DefaultEmulatorSelected: (String) -> Unit = {},
    onSwitchBothDefaultEmulatorSelected: (String) -> Unit = {},
    onSwitchBothDefaultEmulatorCleared: () -> Unit = {},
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
    // Dec 16 settings redo: focus-ring thickness (dp, 1..6).
    focusOutlineThickness: Float = LauncherRepository.DEFAULT_FOCUS_OUTLINE_THICKNESS,
    onFocusOutlineThicknessChanged: (Float) -> Unit = {},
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
    solidTiles: Boolean = false,
    onSolidTilesChanged: (Boolean) -> Unit = {},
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
    /** Preview only: Downloads hub tab, "emu", "drv", or "upd". */
    initialDownloadsTab: String? = null,
    downloadsConsole: GameSystem? = null,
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
    onUpdateAvailable: (tag: String, versionCode: Int?) -> Unit = { _, _ -> },
    onRegisterEntryClaim: ((() -> Boolean)?) -> Unit = {},
    restoreEntryOnReturn: Boolean = false,
    onRestoreEntryConsumed: () -> Unit = {},
    /** Cyberdeck hosts this screen in the theme center pane and hides the regular rail. */
    cyberdeckHosted: Boolean = false,
    /** Y2K hosts this screen in a themed submenu and hides the regular rail. */
    y2kHosted: Boolean = false,
) {
    val accent = LocalAccentColor.current
    val activeTheme by com.overclocked.launcher.data.RiftThemeStore.active.collectAsState()
    // Position memory: Settings unmounts when a sub-screen (Platforms,
    // Artwork) opens, so the page, expanded sections and scroll spots
    // below are rememberSaveable — Back lands exactly where Chris left,
    // not back at the top category.
    var showPerConsoleLinking by rememberSaveable { mutableStateOf(false) }
    var romFoldersExpanded by rememberSaveable { mutableStateOf(false) }
    var perConsoleExpanded by rememberSaveable { mutableStateOf(false) }
    var profileDialogOpen by remember { mutableStateOf(false) }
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
    // Dec 16 settings redo: the Quick settings / Focus outline /
    // UI size / Lock screen popups became inline folds, and Games
    // & apps became a full Library page (approved mockup).
    var quickTogglesExpanded by rememberSaveable { mutableStateOf(false) }
    var lockWidgetsExpanded by rememberSaveable { mutableStateOf(false) }
    var focusOutlineExpanded by rememberSaveable { mutableStateOf(false) }
    var uiSizeExpanded by rememberSaveable { mutableStateOf(false) }
    var gamesAppsOpen by rememberSaveable { mutableStateOf(false) }
    val gamesAppsRowFocus = remember { FocusRequester() }
    var restoreGamesAppsFocus by rememberSaveable { mutableStateOf(false) }
    // v0.2.2 settings polish: the sidebar is always visible, so
    // there is no landing page any more — the first category is
    // selected by default and Back leaves Settings (MainActivity's
    // own BackHandler returns Home from any non-home screen).
    var page by rememberSaveable(
        stateSaver = androidx.compose.runtime.saveable.Saver<SettingsPage, String>(
            save = { it.name },
            restore = { name -> settingsPageForName(name) }
        )
    ) { mutableStateOf(if (initialPage == null) SettingsPage.DOWNLOADS else settingsPageForName(initialPage)) }
    var downloadsTab by rememberSaveable { mutableStateOf(initialDownloadsTab ?: "emu") }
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
    LaunchedEffect(restoreGamesAppsFocus) {
        if (restoreGamesAppsFocus) {
            runCatching { gamesAppsRowFocus.requestFocus() }
            restoreGamesAppsFocus = false
        }
    }
    // v0.4.2 (updates): the notification deep link re-targets About
    // even when Settings is already open on another page.
    LaunchedEffect(pageRequestCount, requestedPage, cyberdeckHosted, y2kHosted) {
        if (pageRequestCount > 0 || cyberdeckHosted || y2kHosted) {
            requestedPage?.let { name ->
                page = settingsPageForName(name)
                if (name == "ABOUT") downloadsTab = "upd"
                if (name == "DOWNLOADS") downloadsTab = "emu"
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
    // v0.4.5/B57: "Reset Discord" two-tap confirm, first tap
    // arms the row, second tap wipes Rift's saved Discord state.
    var discordResetArmed by remember { mutableStateOf(false) }
    // B62: RetroAchievements sign-in dialog (username + web API key).
    var raSignInDialogOpen by remember { mutableStateOf(false) }
    val raUsername by RetroAchievements.username.collectAsState()
    val retroshelfState by Retroshelf.state.collectAsState()
    val ochqState by Ochq.state.collectAsState()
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

    // Concept A+ (0.5.7): solid settings surface, search on top,
    // 220dp rail, grouped pane, and a 252dp live preview on
    // Appearance + Overlays only. MainActivity still provides the
    // status bar and dock chrome around this screen.
    val versionName = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: com.overclocked.launcher.BuildConfig.VERSION_NAME
    }
    val (ccCfg, ccPerms, ccActions) = rememberCcPanelState()
    val updateAlertsOn by UpdateAlerts.enabled(context).collectAsState(initial = true)
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedEntryId by rememberSaveable { mutableStateOf("emulators") }
    var downloadPreview by remember { mutableStateOf<SettingsDownloadPreview?>(null) }
    var flashEntryId by remember { mutableStateOf<String?>(null) }
    var pendingScrollEntryId by remember { mutableStateOf<String?>(null) }
    var menuBarExpanded by rememberSaveable { mutableStateOf(false) }
    var metadataSourcesExpanded by rememberSaveable { mutableStateOf(false) }
    var panelAppearanceExpanded by rememberSaveable { mutableStateOf(false) }
    var discordExpanded by rememberSaveable { mutableStateOf(false) }
    var emulatorsExpanded by rememberSaveable { mutableStateOf(false) }
    var driversExpanded by rememberSaveable { mutableStateOf(false) }
    var aboutExpanded by rememberSaveable { mutableStateOf(false) }
    // Appearance Customization folds start collapsed so the page stays short.
    var customizationExpanded by rememberSaveable { mutableStateOf("") }
    val rowPositions = remember { mutableStateMapOf<String, Float>() }
    var paneTopY by remember { mutableStateOf(0f) }
    val paneScroll = detailScroll
    val searchTokens = searchQuery.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val searching = searchQuery.isNotBlank()
    val redesignedNav = com.overclocked.launcher.ui.components.usesRiftNavDock()
    val searchResults = if (!searching) emptyList() else SETTING_ENTRIES.filter { entry ->
        if (entry.id == "dock_transparency" && redesignedNav) return@filter false
        searchTokens.all { token -> token in entry.haystack }
    }
    val accentName = ACCENT_PRESETS.firstOrNull { it.second == accentArgb }?.first ?: "Custom"
    val homeLayoutShort = when (homeLayoutMode) {
        HomeLayoutMode.PAGES -> "Pages"
        HomeLayoutMode.SCROLL_DOWN -> "Down"
        HomeLayoutMode.SCROLL_RIGHT -> "Right"
    }
    val foldersLinked = parentRomFolder != null || romFolders.isNotEmpty()
    val linkedAccounts = listOf(raUsername != null, steamId64.isNotBlank() || steamDisplayName.isNotBlank(), discordConnected, retroshelfState.linked, ochqState.linked).count { it }
    val controllerShort = when (controllerType) {
        ControllerType.XBOX_360 -> "Xbox"
        ControllerType.NINTENDO -> "Nintendo"
        ControllerType.PLAYSTATION -> "PlayStation"
    }
    val radioStateForRail by com.overclocked.launcher.data.RiftRadio.state.collectAsState()
    fun statusLineFor(tab: SettingsPage): String = when (tab) {
        SettingsPage.APPEARANCE -> "$accentName accent · $homeLayoutShort"
        SettingsPage.THEMES -> activeTheme.name
        SettingsPage.LIBRARY -> if (foldersLinked) "Folders linked" else "No folders linked"
        SettingsPage.RADIO -> when (val rs = radioStateForRail) {
            is com.overclocked.launcher.data.RiftRadio.State.Off -> {
                val n = com.overclocked.launcher.data.RiftRadio.manifestTracks().size
                if (n == 0) "No tracks" else "Off · $n tracks"
            }
            is com.overclocked.launcher.data.RiftRadio.State.Downloading -> "Downloading · ${rs.percent}%"
            is com.overclocked.launcher.data.RiftRadio.State.Failed -> "Download failed"
            is com.overclocked.launcher.data.RiftRadio.State.Ready -> when {
                rs.playing && rs.current != null -> "Playing · ${com.overclocked.launcher.data.RadioDisplay.title(rs.current)}"
                rs.current != null -> "Paused · ${com.overclocked.launcher.data.RadioDisplay.title(rs.current)}"
                rs.downloadedIds.isEmpty() -> "No tracks"
                else -> "Paused"
            }
        }
        SettingsPage.DOWNLOADS -> (if (updateAlertsOn) "Alerts on" else "Alerts off") + " · Daily"
        SettingsPage.OVERLAYS -> (if (toastOverlayEnabled) "Toasts on" else "Toasts off") + " · Panel " + if (ccCfg.panelSide == com.overclocked.launcher.controlcenter.PanelSide.LEFT) "left" else "right"
        SettingsPage.ACCOUNTS -> "$linkedAccounts linked"
        SettingsPage.SYSTEM -> "$controllerShort glyphs · $versionName"
    }
    fun openFoldFor(entry: SettingEntry) {
        when (entry.parentFoldId ?: entry.id) {
            "menu_bar" -> menuBarExpanded = true
            "quick_settings_toggles" -> quickTogglesExpanded = true
            "focus_outline" -> focusOutlineExpanded = true
            "ui_size" -> uiSizeExpanded = true
            "lock_screen_widgets" -> lockWidgetsExpanded = true
            "metadata_sources" -> metadataSourcesExpanded = true
            "panel_appearance" -> panelAppearanceExpanded = true
            "discord" -> discordExpanded = true
            "retroshelf" -> RetroshelfSettingsUiState.expanded = true
            "ochq" -> OchqSettingsUiState.expanded = true
            "emulators" -> {
                emulatorsExpanded = true
                downloadsTab = "emu"
            }
            "gpu_drivers" -> {
                driversExpanded = true
                downloadsTab = "drv"
            }
        }
        if (entry.id == "rom_folders") romFoldersExpanded = true
        if (entry.id == "per_console") perConsoleExpanded = true
        if (entry.id == "about_rift") aboutExpanded = true
        if (entry.page == SettingsPage.DOWNLOADS && entry.id in listOf("rift_auto_update", "rift_check_now", "rift_test_update_screen", "update_alerts", "daily_check_time")) {
            downloadsTab = "upd"
        }
        if (entry.id == "games_apps") gamesAppsOpen = true
        if (entry.id.startsWith("custom_")) {
            customizationExpanded = openCustomizationFold(customizationExpanded, entry.id)
        }
    }
    fun jumpToEntry(entry: SettingEntry) {
        searchQuery = ""
        page = entry.page
        openFoldFor(entry)
        selectedEntryId = entry.id
        flashEntryId = entry.id
        pendingScrollEntryId = if (entry.id == "games_apps") null else entry.id
    }
    LaunchedEffect(flashEntryId) {
        if (flashEntryId != null) {
            kotlinx.coroutines.delay(2600)
            flashEntryId = null
        }
    }
    LaunchedEffect(pendingScrollEntryId, page, rowPositions[pendingScrollEntryId]) {
        val target = pendingScrollEntryId ?: return@LaunchedEffect
        val y = rowPositions[target] ?: return@LaunchedEffect
        val density = context.resources.displayMetrics.density
        val targetScroll = (paneScroll.value + (y - paneTopY) - 64f * density).toInt().coerceAtLeast(0)
        paneScroll.animateScrollTo(targetScroll)
        pendingScrollEntryId = null
    }
    BackHandler(enabled = searching) { searchQuery = "" }
    // Back-navigation focus restore: when Settings remounts after a
    // sub-screen (Artwork, Platforms) or a tab round-trip, put focus
    // back on the row Chris left from — the selected entry, or its
    // parent fold row when the selection is a fold child. The first
    // mount keeps today's seeding (rail/dock), so this only fires on
    // returns. SaveableStateHolder in MainActivity is what makes
    // settingsMountedOnce (and page/scroll above) survive the swap.
    val entryFocusRequesters = remember { mutableStateMapOf<String, FocusRequester>() }
    val railTabFocusRequesters = remember { mutableStateMapOf<String, FocusRequester>() }
    // R2 Bug 11: verification signals — which rail tab /
    // entry subtree actually holds focus. The claim below
    // retries until the target reports focus gain instead
    // of trusting requestFocus() (which cannot report
    // success and, on the #172 build's unattached
    // requester, silently did nothing while focus fell
    // into the search field).
    var landedRailTab by remember { mutableStateOf<String?>(null) }
    var landedEntryId by remember { mutableStateOf<String?>(null) }
    val currentPage by rememberUpdatedState(page)
    val currentSelectedEntryId by rememberUpdatedState(selectedEntryId)
    val currentRestoreEntryOnReturn by rememberUpdatedState(restoreEntryOnReturn)
    val currentSearching by rememberUpdatedState(searching)
    val currentCyberdeckHosted by rememberUpdatedState(cyberdeckHosted || y2kHosted)
    val claimEntry: () -> Boolean = {
        fun focusHostedPage(): Boolean {
            val targetId = SETTING_ENTRIES.firstOrNull { it.page == currentPage && it.parentFoldId == null }?.id
                ?: return false
            return runCatching {
                entryFocusRequesters.getOrPut(targetId) { FocusRequester() }.requestFocus()
                true
            }.getOrDefault(false)
        }
        if (currentRestoreEntryOnReturn) {
            val targetId = SETTING_ENTRIES.firstOrNull { it.id == currentSelectedEntryId }
                ?.let { it.parentFoldId ?: it.id }
            if (targetId != null) {
                if (rowPositions[targetId] != null) pendingScrollEntryId = targetId
                val ok = runCatching {
                    entryFocusRequesters.getOrPut(targetId) { FocusRequester() }.requestFocus()
                    true
                }.getOrDefault(false)
                if (ok) onRestoreEntryConsumed()
                ok
            } else {
                onRestoreEntryConsumed()
                if (currentCyberdeckHosted) focusHostedPage()
                else runCatching {
                    railTabFocusRequesters.getOrPut(currentPage.name) { FocusRequester() }.requestFocus()
                    true
                }.getOrDefault(false)
            }
        } else {
            if (currentSearching) searchQuery = ""
            if (currentCyberdeckHosted) focusHostedPage()
            else runCatching {
                railTabFocusRequesters.getOrPut(currentPage.name) { FocusRequester() }.requestFocus()
                true
            }.getOrDefault(false)
        }
    }
    val currentClaimEntry by rememberUpdatedState(claimEntry)
    DisposableEffect(Unit) {
        onRegisterEntryClaim { currentClaimEntry() }
        onDispose { onRegisterEntryClaim(null) }
    }
    LaunchedEffect(Unit) {
        Retroshelf.init(context)
        Ochq.init(context)
        // Fallback entry claim when SettingsScreen is mounted
        // standalone (previews/tests) without MainActivity's
        // coordinated tab-switch claim.
        kotlinx.coroutines.delay(420)
        if (landedRailTab == null && landedEntryId == null) {
            val tabName = currentPage.name
            for (attempt in 0 until 15) {
                if (currentClaimEntry()) break
                kotlinx.coroutines.delay(90)
                if (landedRailTab == tabName || landedEntryId != null) break
            }
        }
    }
    BackHandler(enabled = gamesAppsOpen) {
        gamesAppsOpen = false
        restoreGamesAppsFocus = true
    }

    val hostedSkin = when {
        cyberdeckHosted -> HostedSettingsSkin.Cyber
        y2kHosted -> HostedSettingsSkin.Y2k
        else -> HostedSettingsSkin.None
    }
    CompositionLocalProvider(LocalHostedSettingsSkin provides hostedSkin) {
    val redesign = hostedSkin == HostedSettingsSkin.None
    val chrome: @Composable () -> Unit = {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (redesign) Color.Transparent else hostedSkin.pageBackground())
            .then(
                if (cyberdeckHosted || y2kHosted || redesign) Modifier
                else Modifier.background(
                    Brush.horizontalGradient(
                        listOf(accent.copy(alpha = 0.30f), accent.copy(alpha = 0.10f), Color.Transparent)
                    )
                )
            )
    ) {
        if (!redesign) SettingsSearchBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            onClear = { searchQuery = "" }
        )
        Row(
            Modifier
                .fillMaxSize()
                .then(
                    if (redesign) Modifier.padding(
                        start = LocalSettingsMetrics.current.px(56f),
                        top = LocalSettingsMetrics.current.px(72f),
                        end = LocalSettingsMetrics.current.px(56f),
                        bottom = maxOf(bottomClearance, LocalSettingsMetrics.current.px(56f)),
                    ) else Modifier
                )
        ) {
            if (!cyberdeckHosted && !y2kHosted && redesign) SettingsRedesignRail(
                page = page,
                searching = searching,
                versionName = versionName,
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                onClear = { searchQuery = "" },
                downloadsBadge = downloadsBadge,
                tabFocusRequesters = railTabFocusRequesters,
                onTabFocusLanded = { landedRailTab = it },
                bottomClearance = 0.dp,
                onSelect = { tab ->
                    searchQuery = ""
                    gamesAppsOpen = false
                    page = tab
                    selectedEntryId = when (tab) {
                        SettingsPage.APPEARANCE -> "accent_color"
                        SettingsPage.THEMES -> "theme_browse"
                        SettingsPage.RADIO -> "radio_enabled"
                        SettingsPage.OVERLAYS -> "toasts_over_apps"
                        SettingsPage.DOWNLOADS -> "emulators"
                        else -> SETTING_ENTRIES.firstOrNull { it.page == tab }?.id ?: selectedEntryId
                    }
                }
            )
            else if (!cyberdeckHosted && !y2kHosted) SettingsRail(
                bottomClearance = bottomClearance,
                page = page,
                searching = searching,
                downloadsBadge = downloadsBadge,
                versionName = versionName,
                statusLineFor = ::statusLineFor,
                tabFocusRequesters = railTabFocusRequesters,
                onTabFocusLanded = { landedRailTab = it },
                onSelect = { tab ->
                    searchQuery = ""
                    gamesAppsOpen = false
                    page = tab
                    selectedEntryId = when (tab) {
                        SettingsPage.APPEARANCE -> "accent_color"
                        SettingsPage.THEMES -> "theme_browse"
                        SettingsPage.RADIO -> "radio_enabled"
                        SettingsPage.OVERLAYS -> "toasts_over_apps"
                        else -> SETTING_ENTRIES.firstOrNull { it.page == tab }?.id ?: selectedEntryId
                    }
                }
            )
            if (redesign) Spacer(Modifier.width(LocalSettingsMetrics.current.px(44f)))
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .onGloballyPositioned { paneTopY = it.positionInRoot().y }
            ) {
                key(if (searching) "search" else page.name) {
                    androidx.compose.runtime.CompositionLocalProvider(
                        LocalCustomizationFoldExpanded provides { id -> customizationFoldIsOpen(customizationExpanded, id) },
                        LocalCustomizationFoldToggle provides { id ->
                            customizationExpanded = toggleCustomizationFold(customizationExpanded, id)
                        },
                    ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (redesign && page == SettingsPage.DOWNLOADS && !searching && !gamesAppsOpen) Modifier else Modifier.verticalScroll(paneScroll))
                            .padding(
                                start = if (redesign) 0.dp else 18.dp,
                                top = if (redesign) 0.dp else 4.dp,
                                end = if (redesign) 0.dp else 18.dp,
                                bottom = if (redesign) LocalSettingsMetrics.current.px(30f) else 18.dp + bottomClearance,
                            )
                    ) {
                        if (redesign && !searching && !(page == SettingsPage.DOWNLOADS && !gamesAppsOpen) && page != SettingsPage.THEMES) {
                            SettingsRedesignHeader(settingsPageTitle(page), settingsPageSubtitle(page))
                        }
                        if (redesign && searching) {
                            SettingsRedesignHeader("Search", "Results from every settings page.")
                        }
                        if (searching) {
                            SettingsSearchResults(
                                query = searchQuery.trim(),
                                tokens = searchTokens,
                                results = searchResults,
                                flashEntryId = flashEntryId,
                                selectedEntryId = selectedEntryId,
                                onJump = ::jumpToEntry,
                                onSelectEntry = { selectedEntryId = it },
                                onRowPositioned = { id, y -> rowPositions[id] = y },
                                entryContent = { entry, inSearch ->
                                    SettingsEntryContent(
                                        entry = entry,
                                        inSearch = inSearch,
                                        selectedEntryId = selectedEntryId,
                                        flashEntryId = flashEntryId,
                                        onSelectEntry = { selectedEntryId = it },
                                        onJump = ::jumpToEntry,
                                        onRowPositioned = { id, y -> rowPositions[id] = y },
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
                                        onDockOpacityChanged = onDockOpacityChanged,
                                        tileOpacity = tileOpacity,
                                        onTileOpacityChanged = onTileOpacityChanged,
                                        solidTiles = solidTiles,
                                        onSolidTilesChanged = onSolidTilesChanged,
                                        reduceEffects = reduceEffects,
                                        onReduceEffectsChanged = onReduceEffectsChanged,
                                        quickSettingsToggles = quickSettingsToggles,
                                        gamesWidgetStyle = gamesWidgetStyle,
                                        onGamesWidgetStyleChanged = onGamesWidgetStyleChanged,
                                        backgroundValue = backgroundValue,
                                        onProfileDialogOpenChange = { profileDialogOpen = it },
                                        onUiScaleChanged = onUiScaleChanged,
                                        uiSizeExpanded = uiSizeExpanded,
                                        onUiSizeExpandedChange = { uiSizeExpanded = it },
                                        onAccentCustomDialogOpenChange = { accentCustomDialogOpen = it },
                                        onBackgroundDialogOpenChange = { backgroundDialogOpen = it },
                                        onFocusOutlineColorChanged = onFocusOutlineColorChanged,
                                        onFocusOutlineStyleChanged = onFocusOutlineStyleChanged,
                                        focusOutlineThickness = focusOutlineThickness,
                                        onFocusOutlineThicknessChanged = onFocusOutlineThicknessChanged,
                                        focusOutlineExpanded = focusOutlineExpanded,
                                        onFocusOutlineExpandedChange = { focusOutlineExpanded = it },
                                        onQuickSettingsTogglesChanged = onQuickSettingsTogglesChanged,
                                        quickTogglesExpanded = quickTogglesExpanded,
                                        onQuickTogglesExpandedChange = { quickTogglesExpanded = it },
                                        menuBarExpanded = menuBarExpanded,
                                        onMenuBarExpandedChange = { menuBarExpanded = it },
                                        consoleDefaultEmulators = consoleDefaultEmulators,
                                        onConsoleDefaultEmulatorSelected = onConsoleDefaultEmulatorSelected,
                                        onSwitch2DefaultEmulatorSelected = onSwitch2DefaultEmulatorSelected,
                                        onSwitchBothDefaultEmulatorSelected = onSwitchBothDefaultEmulatorSelected,
                                        onSwitchBothDefaultEmulatorCleared = onSwitchBothDefaultEmulatorCleared,
                                        consoleDriveModes = consoleDriveModes,
                                        onConsoleDriveModeSelected = onConsoleDriveModeSelected,
                                        consoleArtwork = consoleArtwork,
                                        onChangeConsoleArtwork = onChangeConsoleArtwork,
                                        onScrapeConsoleArtwork = onScrapeConsoleArtwork,
                                        onRemoveConsoleArtwork = onRemoveConsoleArtwork,
                                        installedApps = installedApps,
                                        appGameOverrides = appGameOverrides,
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
                                        onOpenGamesApps = { gamesAppsOpen = true },
                                        gamesAppsRowFocus = gamesAppsRowFocus,
                                        onSetAppGame = onSetAppGame,
                                        platformsRowFocus = platformsRowFocus,
                                        onRestorePlatformsFocusChange = { restorePlatformsFocus = it },
                                        steamGridDbKey = steamGridDbKey,
                                        keyValid = keyValid,
                                        metadataCreds = metadataCreds,
                                        metadataScrapeStatus = metadataScrapeStatus,
                                        metadataScraping = metadataScraping,
                                        onScrapeAllMetadata = onScrapeAllMetadata,
                                        onOpenArtwork = onOpenArtwork,
                                        onApiKeyDialogOpenChange = { apiKeyDialogOpen = it },
                                        onMetadataDialogSourceChange = { metadataDialogSource = it },
                                        metadataSourcesExpanded = metadataSourcesExpanded,
                                        onMetadataSourcesExpandedChange = { metadataSourcesExpanded = it },
                                        repository = repository,
                                        updateAutoDownload = updateAutoDownload,
                                        onUpdateAutoDownloadConsumed = onUpdateAutoDownloadConsumed,
                                        onUpdateAvailable = onUpdateAvailable,
                                        raScope = raScope,
                                        context = context,
                                        emulatorsExpanded = emulatorsExpanded,
                                        onEmulatorsExpandedChange = { emulatorsExpanded = it },
                                        driversExpanded = driversExpanded,
                                        onDriversExpandedChange = { driversExpanded = it },
                                        toastOverlayEnabled = toastOverlayEnabled,
                                        onToastOverlayChanged = onToastOverlayChanged,
                                        lockScreenEnabled = lockScreenEnabled,
                                        onLockScreenChanged = onLockScreenChanged,
                                        lockScreenWidgets = lockScreenWidgets,
                                        overlayGranted = overlayGranted,
                                        notificationAccessGranted = notificationAccessGranted,
                                        onOpenOverlaySettings = onOpenOverlaySettings,
                                        onOpenNotificationAccessSettings = onOpenNotificationAccessSettings,
                                        onLockScreenWidgetsChanged = onLockScreenWidgetsChanged,
                                        lockWidgetsExpanded = lockWidgetsExpanded,
                                        onLockWidgetsExpandedChange = { lockWidgetsExpanded = it },
                                        fingerprintAccessGranted = fingerprintAccessGranted,
                                        ccCfg = ccCfg,
                                        ccPerms = ccPerms,
                                        ccActions = ccActions,
                                        panelAppearanceExpanded = panelAppearanceExpanded,
                                        onPanelAppearanceExpandedChange = { panelAppearanceExpanded = it },
                                        steamId64 = steamId64,
                                        steamDisplayName = steamDisplayName,
                                        raUsername = raUsername,
                                        discordConnected = discordConnected,
                                        discordResetArmed = discordResetArmed,
                                        onDiscordResetArmedChange = { discordResetArmed = it },
                                        onSteamSignInDialogOpenChange = { steamSignInDialogOpen = it },
                                        onRaSignInDialogOpenChange = { raSignInDialogOpen = it },
                                        discordExpanded = discordExpanded,
                                        onDiscordExpandedChange = { discordExpanded = it },
                                        controllerType = controllerType,
                                        onControllerTypeSelected = onControllerTypeSelected,
                                        showControllerHints = showControllerHints,
                                        onShowControllerHintsChanged = onShowControllerHintsChanged,
                                        dataFolderUri = dataFolderUri,
                                        onOpenSetup = onOpenSetup,
                                        dataFolderPicker = dataFolderPicker,
                                        aboutExpanded = aboutExpanded,
                                        onAboutExpandedChange = { aboutExpanded = it },
                                        versionName = versionName
                                    )
                                }
                            )
                        } else if (gamesAppsOpen) {
                            GamesAppsSettingsPage(
                                apps = installedApps,
                                overrides = appGameOverrides,
                                onSet = onSetAppGame
                            )
                        } else if (redesign && page == SettingsPage.DOWNLOADS) {
                            SettingsDownloadsHubPage(
                                initialConsole = downloadsConsole,
                                tab = when (downloadsTab) {
                                    "drv" -> DownloadsHubTab.DRIVERS
                                    "upd" -> DownloadsHubTab.UPDATES
                                    else -> DownloadsHubTab.EMULATORS
                                },
                                onTabChange = { next ->
                                    downloadsTab = when (next) {
                                        DownloadsHubTab.DRIVERS -> "drv"
                                        DownloadsHubTab.UPDATES -> "upd"
                                        DownloadsHubTab.EMULATORS -> "emu"
                                    }
                                },
                                versionName = versionName,
                                updateUpToDate = true,
                                onPreview = { downloadPreview = it },
                                updatesContent = {
                                    listOf("rift_auto_update", "rift_check_now", "rift_test_update_screen", "update_alerts", "daily_check_time").forEach { id ->
                                        SettingsEntryContent(
                                            entry = settingEntry(id),
                                            inSearch = false,
                                            selectedEntryId = selectedEntryId,
                                            flashEntryId = flashEntryId,
                                            onSelectEntry = { selectedEntryId = it },
                                            onJump = ::jumpToEntry,
                                            onRowPositioned = { eid, y -> rowPositions[eid] = y },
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
                                            onDockOpacityChanged = onDockOpacityChanged,
                                            tileOpacity = tileOpacity,
                                            onTileOpacityChanged = onTileOpacityChanged,
                                            solidTiles = solidTiles,
                                            onSolidTilesChanged = onSolidTilesChanged,
                                            reduceEffects = reduceEffects,
                                            onReduceEffectsChanged = onReduceEffectsChanged,
                                            quickSettingsToggles = quickSettingsToggles,
                                            gamesWidgetStyle = gamesWidgetStyle,
                                            onGamesWidgetStyleChanged = onGamesWidgetStyleChanged,
                                            backgroundValue = backgroundValue,
                                            onProfileDialogOpenChange = { profileDialogOpen = it },
                                            onUiScaleChanged = onUiScaleChanged,
                                            uiSizeExpanded = uiSizeExpanded,
                                            onUiSizeExpandedChange = { uiSizeExpanded = it },
                                            onAccentCustomDialogOpenChange = { accentCustomDialogOpen = it },
                                            onBackgroundDialogOpenChange = { backgroundDialogOpen = it },
                                            onFocusOutlineColorChanged = onFocusOutlineColorChanged,
                                            onFocusOutlineStyleChanged = onFocusOutlineStyleChanged,
                                            focusOutlineThickness = focusOutlineThickness,
                                            onFocusOutlineThicknessChanged = onFocusOutlineThicknessChanged,
                                            focusOutlineExpanded = focusOutlineExpanded,
                                            onFocusOutlineExpandedChange = { focusOutlineExpanded = it },
                                            onQuickSettingsTogglesChanged = onQuickSettingsTogglesChanged,
                                            quickTogglesExpanded = quickTogglesExpanded,
                                            onQuickTogglesExpandedChange = { quickTogglesExpanded = it },
                                            menuBarExpanded = menuBarExpanded,
                                            onMenuBarExpandedChange = { menuBarExpanded = it },
                                            consoleDefaultEmulators = consoleDefaultEmulators,
                                            onConsoleDefaultEmulatorSelected = onConsoleDefaultEmulatorSelected,
                                            onSwitch2DefaultEmulatorSelected = onSwitch2DefaultEmulatorSelected,
                                        onSwitchBothDefaultEmulatorSelected = onSwitchBothDefaultEmulatorSelected,
                                        onSwitchBothDefaultEmulatorCleared = onSwitchBothDefaultEmulatorCleared,
                                            consoleDriveModes = consoleDriveModes,
                                            onConsoleDriveModeSelected = onConsoleDriveModeSelected,
                                            consoleArtwork = consoleArtwork,
                                            onChangeConsoleArtwork = onChangeConsoleArtwork,
                                            onScrapeConsoleArtwork = onScrapeConsoleArtwork,
                                            onRemoveConsoleArtwork = onRemoveConsoleArtwork,
                                            installedApps = installedApps,
                                            appGameOverrides = appGameOverrides,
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
                                            onOpenGamesApps = { gamesAppsOpen = true },
                                            gamesAppsRowFocus = gamesAppsRowFocus,
                                            onSetAppGame = onSetAppGame,
                                            platformsRowFocus = platformsRowFocus,
                                            onRestorePlatformsFocusChange = { restorePlatformsFocus = it },
                                            steamGridDbKey = steamGridDbKey,
                                            keyValid = keyValid,
                                            metadataCreds = metadataCreds,
                                            metadataScrapeStatus = metadataScrapeStatus,
                                            metadataScraping = metadataScraping,
                                            onScrapeAllMetadata = onScrapeAllMetadata,
                                            onOpenArtwork = onOpenArtwork,
                                            onApiKeyDialogOpenChange = { apiKeyDialogOpen = it },
                                            onMetadataDialogSourceChange = { metadataDialogSource = it },
                                            metadataSourcesExpanded = metadataSourcesExpanded,
                                            onMetadataSourcesExpandedChange = { metadataSourcesExpanded = it },
                                            repository = repository,
                                            updateAutoDownload = updateAutoDownload,
                                            onUpdateAutoDownloadConsumed = onUpdateAutoDownloadConsumed,
                                            onUpdateAvailable = onUpdateAvailable,
                                            raScope = raScope,
                                            context = context,
                                            emulatorsExpanded = emulatorsExpanded,
                                            onEmulatorsExpandedChange = { emulatorsExpanded = it },
                                            driversExpanded = driversExpanded,
                                            onDriversExpandedChange = { driversExpanded = it },
                                            toastOverlayEnabled = toastOverlayEnabled,
                                            onToastOverlayChanged = onToastOverlayChanged,
                                            lockScreenEnabled = lockScreenEnabled,
                                            onLockScreenChanged = onLockScreenChanged,
                                            lockScreenWidgets = lockScreenWidgets,
                                            overlayGranted = overlayGranted,
                                            notificationAccessGranted = notificationAccessGranted,
                                            onOpenOverlaySettings = onOpenOverlaySettings,
                                            onOpenNotificationAccessSettings = onOpenNotificationAccessSettings,
                                            onLockScreenWidgetsChanged = onLockScreenWidgetsChanged,
                                            lockWidgetsExpanded = lockWidgetsExpanded,
                                            onLockWidgetsExpandedChange = { lockWidgetsExpanded = it },
                                            fingerprintAccessGranted = fingerprintAccessGranted,
                                            ccCfg = ccCfg,
                                            ccPerms = ccPerms,
                                            ccActions = ccActions,
                                            panelAppearanceExpanded = panelAppearanceExpanded,
                                            onPanelAppearanceExpandedChange = { panelAppearanceExpanded = it },
                                            steamId64 = steamId64,
                                            steamDisplayName = steamDisplayName,
                                            raUsername = raUsername,
                                            discordConnected = discordConnected,
                                            discordResetArmed = discordResetArmed,
                                            onDiscordResetArmedChange = { discordResetArmed = it },
                                            onSteamSignInDialogOpenChange = { steamSignInDialogOpen = it },
                                            onRaSignInDialogOpenChange = { raSignInDialogOpen = it },
                                            discordExpanded = discordExpanded,
                                            onDiscordExpandedChange = { discordExpanded = it },
                                            controllerType = controllerType,
                                            onControllerTypeSelected = onControllerTypeSelected,
                                            showControllerHints = showControllerHints,
                                            onShowControllerHintsChanged = onShowControllerHintsChanged,
                                            dataFolderUri = dataFolderUri,
                                            onOpenSetup = onOpenSetup,
                                            dataFolderPicker = dataFolderPicker,
                                            aboutExpanded = aboutExpanded,
                                            onAboutExpandedChange = { aboutExpanded = it },
                                            versionName = versionName
                                        )
                                    }
                                },
                            )
                        } else {
                            SettingsTabPane(
                                page = page,
                                selectedEntryId = selectedEntryId,
                                flashEntryId = flashEntryId,
                                onSelectEntry = { selectedEntryId = it },
                                onJump = ::jumpToEntry,
                                onRowPositioned = { id, y -> rowPositions[id] = y },
                                focusRestoreEntryId = SETTING_ENTRIES.firstOrNull { it.id == selectedEntryId }
                                    ?.let { it.parentFoldId ?: it.id },
                                entryFocusRequesters = entryFocusRequesters,
                                onEntryFocusLanded = { landedEntryId = it },
                                entryContent = { entry, inSearch ->
                                    SettingsEntryContent(
                                        entry = entry,
                                        inSearch = inSearch,
                                        selectedEntryId = selectedEntryId,
                                        flashEntryId = flashEntryId,
                                        onSelectEntry = { selectedEntryId = it },
                                        onJump = ::jumpToEntry,
                                        onRowPositioned = { id, y -> rowPositions[id] = y },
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
                                        onDockOpacityChanged = onDockOpacityChanged,
                                        tileOpacity = tileOpacity,
                                        onTileOpacityChanged = onTileOpacityChanged,
                                        solidTiles = solidTiles,
                                        onSolidTilesChanged = onSolidTilesChanged,
                                        reduceEffects = reduceEffects,
                                        onReduceEffectsChanged = onReduceEffectsChanged,
                                        quickSettingsToggles = quickSettingsToggles,
                                        gamesWidgetStyle = gamesWidgetStyle,
                                        onGamesWidgetStyleChanged = onGamesWidgetStyleChanged,
                                        backgroundValue = backgroundValue,
                                        onProfileDialogOpenChange = { profileDialogOpen = it },
                                        onUiScaleChanged = onUiScaleChanged,
                                        uiSizeExpanded = uiSizeExpanded,
                                        onUiSizeExpandedChange = { uiSizeExpanded = it },
                                        onAccentCustomDialogOpenChange = { accentCustomDialogOpen = it },
                                        onBackgroundDialogOpenChange = { backgroundDialogOpen = it },
                                        onFocusOutlineColorChanged = onFocusOutlineColorChanged,
                                        onFocusOutlineStyleChanged = onFocusOutlineStyleChanged,
                                        focusOutlineThickness = focusOutlineThickness,
                                        onFocusOutlineThicknessChanged = onFocusOutlineThicknessChanged,
                                        focusOutlineExpanded = focusOutlineExpanded,
                                        onFocusOutlineExpandedChange = { focusOutlineExpanded = it },
                                        onQuickSettingsTogglesChanged = onQuickSettingsTogglesChanged,
                                        quickTogglesExpanded = quickTogglesExpanded,
                                        onQuickTogglesExpandedChange = { quickTogglesExpanded = it },
                                        menuBarExpanded = menuBarExpanded,
                                        onMenuBarExpandedChange = { menuBarExpanded = it },
                                        consoleDefaultEmulators = consoleDefaultEmulators,
                                        onConsoleDefaultEmulatorSelected = onConsoleDefaultEmulatorSelected,
                                        onSwitch2DefaultEmulatorSelected = onSwitch2DefaultEmulatorSelected,
                                        onSwitchBothDefaultEmulatorSelected = onSwitchBothDefaultEmulatorSelected,
                                        onSwitchBothDefaultEmulatorCleared = onSwitchBothDefaultEmulatorCleared,
                                        consoleDriveModes = consoleDriveModes,
                                        onConsoleDriveModeSelected = onConsoleDriveModeSelected,
                                        consoleArtwork = consoleArtwork,
                                        onChangeConsoleArtwork = onChangeConsoleArtwork,
                                        onScrapeConsoleArtwork = onScrapeConsoleArtwork,
                                        onRemoveConsoleArtwork = onRemoveConsoleArtwork,
                                        installedApps = installedApps,
                                        appGameOverrides = appGameOverrides,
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
                                        onOpenGamesApps = { gamesAppsOpen = true },
                                        gamesAppsRowFocus = gamesAppsRowFocus,
                                        onSetAppGame = onSetAppGame,
                                        platformsRowFocus = platformsRowFocus,
                                        onRestorePlatformsFocusChange = { restorePlatformsFocus = it },
                                        steamGridDbKey = steamGridDbKey,
                                        keyValid = keyValid,
                                        metadataCreds = metadataCreds,
                                        metadataScrapeStatus = metadataScrapeStatus,
                                        metadataScraping = metadataScraping,
                                        onScrapeAllMetadata = onScrapeAllMetadata,
                                        onOpenArtwork = onOpenArtwork,
                                        onApiKeyDialogOpenChange = { apiKeyDialogOpen = it },
                                        onMetadataDialogSourceChange = { metadataDialogSource = it },
                                        metadataSourcesExpanded = metadataSourcesExpanded,
                                        onMetadataSourcesExpandedChange = { metadataSourcesExpanded = it },
                                        repository = repository,
                                        updateAutoDownload = updateAutoDownload,
                                        onUpdateAutoDownloadConsumed = onUpdateAutoDownloadConsumed,
                                        onUpdateAvailable = onUpdateAvailable,
                                        raScope = raScope,
                                        context = context,
                                        emulatorsExpanded = emulatorsExpanded,
                                        onEmulatorsExpandedChange = { emulatorsExpanded = it },
                                        driversExpanded = driversExpanded,
                                        onDriversExpandedChange = { driversExpanded = it },
                                        toastOverlayEnabled = toastOverlayEnabled,
                                        onToastOverlayChanged = onToastOverlayChanged,
                                        lockScreenEnabled = lockScreenEnabled,
                                        onLockScreenChanged = onLockScreenChanged,
                                        lockScreenWidgets = lockScreenWidgets,
                                        overlayGranted = overlayGranted,
                                        notificationAccessGranted = notificationAccessGranted,
                                        onOpenOverlaySettings = onOpenOverlaySettings,
                                        onOpenNotificationAccessSettings = onOpenNotificationAccessSettings,
                                        onLockScreenWidgetsChanged = onLockScreenWidgetsChanged,
                                        lockWidgetsExpanded = lockWidgetsExpanded,
                                        onLockWidgetsExpandedChange = { lockWidgetsExpanded = it },
                                        fingerprintAccessGranted = fingerprintAccessGranted,
                                        ccCfg = ccCfg,
                                        ccPerms = ccPerms,
                                        ccActions = ccActions,
                                        panelAppearanceExpanded = panelAppearanceExpanded,
                                        onPanelAppearanceExpandedChange = { panelAppearanceExpanded = it },
                                        steamId64 = steamId64,
                                        steamDisplayName = steamDisplayName,
                                        raUsername = raUsername,
                                        discordConnected = discordConnected,
                                        discordResetArmed = discordResetArmed,
                                        onDiscordResetArmedChange = { discordResetArmed = it },
                                        onSteamSignInDialogOpenChange = { steamSignInDialogOpen = it },
                                        onRaSignInDialogOpenChange = { raSignInDialogOpen = it },
                                        discordExpanded = discordExpanded,
                                        onDiscordExpandedChange = { discordExpanded = it },
                                        controllerType = controllerType,
                                        onControllerTypeSelected = onControllerTypeSelected,
                                        showControllerHints = showControllerHints,
                                        onShowControllerHintsChanged = onShowControllerHintsChanged,
                                        dataFolderUri = dataFolderUri,
                                        onOpenSetup = onOpenSetup,
                                        dataFolderPicker = dataFolderPicker,
                                        aboutExpanded = aboutExpanded,
                                        onAboutExpandedChange = { aboutExpanded = it },
                                        versionName = versionName
                                    )
                                }
                            )
                        }
                    }
                    }
                }
                if (redesign) {
                    val fadeH = LocalSettingsMetrics.current.px(46f)
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(fadeH)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color(0xFF121116)),
                                ),
                            ),
                    )
                }
            }
            if (redesign && !searching && page == SettingsPage.THEMES) {
                Spacer(Modifier.width(LocalSettingsMetrics.current.px(40f)))
                SettingsRedesignPreview(
                    page = page,
                    userName = userName,
                    accentName = accentName,
                    uiScalePercent = uiDisplayPercent(uiScale),
                    tileOpacity = tileOpacity,
                    solidTiles = solidTiles,
                    downloadPreview = SettingsDownloadsPreview.ringPreview
                        ?: downloadPreview
                        ?: downloadsPreviewFallback(page, downloadsTab),
                    themeName = activeTheme.name,
                    accounts = listOf(
                        "RetroAchievements · ${if (raUsername != null) "Signed in" else "Not signed in"}",
                        "Steam · ${if (steamId64.isNotBlank() || steamDisplayName.isNotBlank()) "Signed in" else "Not signed in"}",
                        "Discord · ${if (discordConnected) "Linked" else "Not linked"}",
                        "Retroshelf · ${if (retroshelfState.linked) "Linked" else "Not linked"}",
                        "Nexus · ${if (ochqState.linked) "Signed in" else "Not signed in"}",
                    ),
                    radioNote = statusLineFor(SettingsPage.RADIO),
                    bottomClearance = 0.dp,
                    clock24Hour = clock24Hour,
                )
            } else if (!redesign && !searching && (page == SettingsPage.APPEARANCE || page == SettingsPage.OVERLAYS)) {
                SettingsPreviewPane(
                    bottomClearance = bottomClearance,
                    page = page,
                    selectedEntry = SETTING_ENTRIES.firstOrNull { it.id == selectedEntryId && it.page == page }
                        ?: settingEntry(if (page == SettingsPage.APPEARANCE) "accent_color" else "toasts_over_apps"),
                    accent = accent,
                    toastOverlayEnabled = toastOverlayEnabled,
                    panelSide = ccCfg.panelSide,
                    tileOpacity = tileOpacity,
                    solidTiles = solidTiles,
                    uiScale = uiScale,
                    accentArgb = accentArgb,
                    focusOutlineArgb = focusOutlineArgb,
                    focusOutlineStyle = focusOutlineStyle,
                    focusOutlineThickness = focusOutlineThickness,
                    quickSettingsToggles = quickSettingsToggles,
                    lockScreenWidgets = lockScreenWidgets
                )
            }
        }
    }
    }
    if (redesign) SettingsRedesignHost(reduceEffects) { chrome() } else chrome()

    // ---- Dialogs (one per text / slider / multi-choice option) ----

        SettingsDialogs(
        userName = userName,
        onUserNameChanged = onUserNameChanged,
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
        accent = accent,
        profileDialogOpen = profileDialogOpen,
        onProfileDialogOpenChange = { profileDialogOpen = it },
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
}

// ---- Concept A+ settings pages ----
// The entry registry above is the search index and the page map:
// tab pages and search results render the same entry composables,
// so a control edited from search edits the real setting in place.

internal val SettingsFaint = Color(0xFF6F6D7D)
private val LocalSearchTokens = androidx.compose.runtime.compositionLocalOf<List<String>> { emptyList() }
private val LocalSettingsEntryFocusRequester = androidx.compose.runtime.compositionLocalOf<FocusRequester?> { null }
private val LocalCustomizationFoldExpanded = androidx.compose.runtime.compositionLocalOf<(String) -> Boolean> { { false } }
private val LocalCustomizationFoldToggle = androidx.compose.runtime.compositionLocalOf<(String) -> Unit> { {} }

private fun customizationFoldIds(encoded: String): Set<String> =
    encoded.split(',').filter { it.isNotEmpty() }.toSet()

private fun customizationFoldIsOpen(encoded: String, id: String): Boolean =
    id in customizationFoldIds(encoded)

private fun toggleCustomizationFold(encoded: String, id: String): String {
    val ids = customizationFoldIds(encoded).toMutableSet()
    if (!ids.add(id)) ids.remove(id)
    return ids.joinToString(",")
}

private fun openCustomizationFold(encoded: String, id: String): String {
    val ids = customizationFoldIds(encoded).toMutableSet()
    ids.add(id)
    return ids.joinToString(",")
}

private fun customizationSubgroup(id: String): String = when (id) {
    "custom_icon_pack", "custom_icon_community" -> "Icons"
    "custom_sound_pack", "custom_call_sound" -> "Sound"
    "custom_fonts", "custom_colors", "custom_glyphs" -> "Style"
    "custom_library_view", "custom_animation" -> "Library and motion"
    else -> "Customization"
}

internal val SettingsElevated2 = Color(0xFF2B2A33)
internal val SettingsHairline = Color.White.copy(alpha = 0.08f)
private val SettingsStrongLine = Color.White.copy(alpha = 0.13f)

@Composable
private fun SettingsSearchBar(query: String, onQueryChange: (String) -> Unit, onClear: () -> Unit) {
    val accent = LocalAccentColor.current
    val skin = hostedSettingsSkin()
    val density = LocalDensity.current
    val pillAnchor = LocalStatusPillAnchor.current
    var focused by remember { mutableStateOf(false) }
    // R2 Bug 11 (Dec 20): two-state search field. The
    // #172 build's always-editable OutlinedTextField took
    // focus on Settings entry and trapped the D-pad (IME
    // capture + caret-first traversal). Now the bar is a
    // focusable container the D-pad can land on and leave
    // freely; A/CENTER (or tap) switches it to editing
    // and only then can the text field take focus; Back
    // exits editing and returns focus to the container.
    // The field can never grab focus on entry.
    var editing by remember { mutableStateOf(false) }
    val containerFocus = remember { FocusRequester() }
    val fieldFocus = remember { FocusRequester() }
    var barLeftPx by remember { mutableStateOf<Float?>(null) }
    var barWidthPx by remember { mutableStateOf(0f) }
    val expanded = focused || editing || query.isNotEmpty()
    var wasEditing by remember { mutableStateOf(false) }
    LaunchedEffect(editing) {
        // Claim after the canFocus flip recomposes (a
        // same-frame request would hit the still-gated
        // node): editing → field, exiting → container.
        // The container claim only fires on the
        // editing→false transition — never on entry,
        // where the rail-tab claim owns focus.
        if (editing) {
            wasEditing = true
            kotlinx.coroutines.delay(40)
            runCatching { fieldFocus.requestFocus() }
        } else if (wasEditing) {
            wasEditing = false
            kotlinx.coroutines.delay(40)
            runCatching { containerFocus.requestFocus() }
        }
    }
    BackHandler(enabled = editing) {
        editing = false
    }
    // Dec 15 (Chris): the expanded bar used a fixed 0.70 width and
    // slid under the top-right status pill once the Rift Radio
    // segment widened it. Cap the expansion at the pill's live left
    // edge (StatusPillAnchor bounds, root coords) minus a 12dp gap:
    // radio on, it stops short of the wide pill; radio off, it uses
    // the freed space. With no anchor (previews) the old widths stay.
    val pillLeftPx = pillAnchor?.bounds?.left
    val availableFraction = when {
        pillLeftPx == null -> 0.70f
        barLeftPx == null || barWidthPx <= 0f -> 0.38f
        else -> {
            val gapPx = with(density) { 12.dp.toPx() }
            ((pillLeftPx - gapPx - barLeftPx!!) / barWidthPx).coerceIn(0.24f, 0.86f)
        }
    }
    val idleFraction = minOf(0.38f, availableFraction)
    val widthFraction = androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (expanded) availableFraction else idleFraction,
        animationSpec = androidx.compose.animation.core.tween(260),
        label = "settingsSearchWidth"
    ).value
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 6.dp, end = 16.dp, bottom = 10.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .onGloballyPositioned {
                    barLeftPx = it.positionInRoot().x
                    barWidthPx = it.size.width.toFloat()
                }
        ) {
            // R2 Bug 11: the container owns D-pad focus
            // while not editing; the field beneath it is
            // focus-gated off (canFocus = editing) so
            // traversal passes over the bar without ever
            // being captured by it.
            Box(
                Modifier
                    .fillMaxWidth(widthFraction)
                    .focusRequester(containerFocus)
                    .focusProperties { canFocus = !editing }
                    .onFocusChanged { focused = it.isFocused }
                    .focusOutline()
                    .clickable { editing = true }
            ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                placeholder = { Text("Search every setting", style = skin.bodyStyle(16f, 500, skin.textFaint())) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = skin.textMuted(), modifier = Modifier.size(20.dp)) },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        Text(
                            "Clear",
                            style = skin.bodyStyle(11.5f, 800, skin.textPrimary()),
                            modifier = Modifier
                                .clip(skin.controlShape())
                                .background(skin.elevated(), skin.controlShape())
                                .focusOutline()
                                .clickable { onClear() }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                } else null,
                textStyle = skin.bodyStyle(16f, 500, skin.textPrimary()),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = skin.cardColor(),
                    unfocusedContainerColor = skin.cardColor(),
                    focusedBorderColor = if (skin == HostedSettingsSkin.Cyber) Color(0xFF00F0FF) else accent,
                    unfocusedBorderColor = skin.hairline(),
                    cursorColor = accent
                ),
                shape = skin.searchShape(),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(fieldFocus)
                    .focusProperties { canFocus = editing }
                    .onFocusChanged { focused = it.isFocused }
            )
            }
        }
    }
}

@Composable
private fun SettingsRail(
    bottomClearance: Dp,
    page: SettingsPage,
    searching: Boolean,
    downloadsBadge: Int,
    versionName: String,
    statusLineFor: (SettingsPage) -> String,
    // R2 Bug 11: entry-claim requesters + focus-gain
    // report, keyed by SettingsPage.name.
    tabFocusRequesters: MutableMap<String, FocusRequester> = mutableMapOf(),
    onTabFocusLanded: (String) -> Unit = {},
    onSelect: (SettingsPage) -> Unit
) {
    val accent = LocalAccentColor.current
    Column(
        Modifier
            .width(220.dp)
            .fillMaxHeight()
            .padding(start = 10.dp, top = 2.dp, bottom = 10.dp + bottomClearance)
            .clip(RoundedCornerShape(18.dp))
            .background(OverclockedColors.Card.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            .border(1.dp, SettingsHairline, RoundedCornerShape(18.dp))
            .padding(start = 10.dp, top = 10.dp, end = 10.dp, bottom = 12.dp)
    ) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SettingsPage.entries.forEach { tab ->
                val selected = !searching && page == tab
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) accent.copy(alpha = 0.16f) else Color.Transparent, RoundedCornerShape(12.dp))
                        .then(if (selected) Modifier.border(1.5.dp, accent, RoundedCornerShape(12.dp)) else Modifier)
                        .focusRequester(tabFocusRequesters.getOrPut(tab.name) { FocusRequester() })
                        .onFocusChanged { if (it.isFocused) onTabFocusLanded(tab.name) }
                        .focusOutline()
                        .clickable { onSelect(tab) }
                        .padding(horizontal = 11.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        tab.icon,
                        contentDescription = null,
                        tint = if (selected) accent else OverclockedColors.TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            settingsPageTitle(tab),
                            style = com.overclocked.launcher.controlcenter.sans(13f, 700, if (selected) OverclockedColors.TextPrimary else OverclockedColors.TextMuted),
                            maxLines = 1
                        )
                        Text(
                            statusLineFor(tab).uppercase(),
                            style = com.overclocked.launcher.controlcenter.mono(9.5f, 700, OverclockedColors.Ok, spacingEm = 0.02f),
                            modifier = Modifier.padding(top = 3.dp),
                            maxLines = 1
                        )
                    }
                    if (tab == SettingsPage.DOWNLOADS && downloadsBadge > 0) {
                        Box(
                            Modifier.background(accent, RoundedCornerShape(999.dp)).padding(horizontal = 7.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(downloadsBadge.toString(), style = com.overclocked.launcher.controlcenter.mono(10f, 700, accent.readableOn()), maxLines = 1)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .background(OverclockedColors.Card, RoundedCornerShape(12.dp))
                .border(1.dp, SettingsHairline, RoundedCornerShape(12.dp))
                .padding(10.dp)
        ) {
            Text("Rift $versionName", style = com.overclocked.launcher.controlcenter.sans(12f, 800, OverclockedColors.TextPrimary))
            Text("Dual screen coming in 0.6.0", style = com.overclocked.launcher.controlcenter.sans(10.5f, 600, OverclockedColors.TextMuted))
        }
    }
}

@Composable
private fun SettingsTabPane(
    page: SettingsPage,
    selectedEntryId: String,
    flashEntryId: String?,
    onSelectEntry: (String) -> Unit,
    onJump: (SettingEntry) -> Unit,
    onRowPositioned: (String, Float) -> Unit,
    focusRestoreEntryId: String? = null,
    entryFocusRequesters: MutableMap<String, FocusRequester> = mutableMapOf(),
    // R2 Bug 11: reports which entry subtree holds focus —
    // the entry claim's verification signal.
    onEntryFocusLanded: (String) -> Unit = {},
    entryContent: @Composable (SettingEntry, Boolean) -> Unit
) {
    if (page == SettingsPage.THEMES) {
        ThemesSettingsPage()
        return
    }
    val skin = hostedSettingsSkin()
    if (skin != HostedSettingsSkin.None) {
        val pageTitle = when (skin) {
            HostedSettingsSkin.Cyber -> "tty1 · ${settingsPageTitle(page).lowercase()}"
            else -> settingsPageTitle(page)
        }
        Text(pageTitle, style = skin.titleStyle(19f))
        Text(settingsPageSubtitle(page), style = skin.bodyStyle(12f, 600, skin.textFaint()), modifier = Modifier.padding(top = 2.dp, bottom = 4.dp))
    }
    if (page == SettingsPage.OVERLAYS) {
        // Real beta notice retained above the Control center group.
        // The entry renderer draws it in the Control center group.
    }
    if (page == SettingsPage.RADIO) {
        RadioNowPlayingCard()
    }
    val groups = SETTING_ENTRIES.filter { it.page == page && it.parentFoldId == null }.groupBy { it.group }
    groups.forEach { (group, entries) ->
        SettingsGroupHead(group)
        SettingsGroupCard {
            entries.forEachIndexed { index, entry ->
                val subgroup = if (group == "Customization") customizationSubgroup(entry.id) else null
                val previousSubgroup = if (index > 0 && group == "Customization") {
                    customizationSubgroup(entries[index - 1].id)
                } else {
                    null
                }
                if (subgroup != null && subgroup != previousSubgroup) {
                    if (index > 0) SettingsHairline()
                    CustomizationSubhead(subgroup)
                } else if (index > 0) {
                    SettingsHairline()
                }
                // Column, not Box (Dec 16 fold-overlap fix):
                // entryContent emits the header row AND the
                // fold body as siblings. A Box stacks both at
                // the same origin, drawing the body's first
                // element over the header; a Column lays them
                // out in sequence.
                // R2 Bug 11 (Dec 20): EVERY entry carries the
                // claim wrapper, and the wrapper is a focus
                // GROUP. The #172 build attached the requester
                // only to the restore entry's Column and the
                // Column itself was not focusable, so the
                // entry claim could never land — focus fell
                // through to the search field and the D-pad
                // died there. A focusGroup requester delegates
                // to the group's enter target (first focusable
                // row), so the claim lands on the entry's row.
                val entryRequester = entryFocusRequesters.getOrPut(entry.id) { FocusRequester() }
                Column(
                    Modifier.onFocusChanged { if (it.hasFocus) onEntryFocusLanded(entry.id) }
                ) {
                    androidx.compose.runtime.CompositionLocalProvider(
                        LocalSettingsEntryFocusRequester provides entryRequester
                    ) {
                        entryContent(entry, false)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSearchResults(
    query: String,
    tokens: List<String>,
    results: List<SettingEntry>,
    flashEntryId: String?,
    selectedEntryId: String,
    onJump: (SettingEntry) -> Unit,
    onSelectEntry: (String) -> Unit,
    onRowPositioned: (String, Float) -> Unit,
    entryContent: @Composable (SettingEntry, Boolean) -> Unit
) {
    val skin = hostedSettingsSkin()
    Text(
        if (results.size == 1) "1 setting" else "${results.size} settings",
        style = skin.titleStyle(18f)
    )
    Text(
        "for “$query”. Tap a result to jump to it",
        style = skin.bodyStyle(12f, 600, skin.textFaint()),
        modifier = Modifier.padding(top = 2.dp, bottom = 4.dp)
    )
    if (results.isEmpty()) {
        Text("Nothing in Rift settings matches “$query”.", style = skin.bodyStyle(14f, 700, skin.textPrimary()), modifier = Modifier.padding(top = 18.dp))
        Text("Try “toast”, “transparency”, “api key”, “dock” or “panel”.", style = skin.bodyStyle(12.5f, 600, skin.textMuted()), modifier = Modifier.padding(top = 6.dp))
        return
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalSearchTokens provides tokens) {
    SettingsPage.entries.forEach { tab ->
        val tabResults = results.filter { it.page == tab }
        if (tabResults.isEmpty()) return@forEach
        Row(
            Modifier.fillMaxWidth().padding(top = 15.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(tab.icon, contentDescription = null, tint = LocalAccentColor.current, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(8.dp))
            Text(tab.title, style = hostedSettingsSkin().bodyStyle(13.5f, 800, hostedSettingsSkin().textPrimary()))
            Spacer(Modifier.width(8.dp))
            Text(tabResults.size.toString(), style = com.overclocked.launcher.controlcenter.mono(10f, 700, hostedSettingsSkin().textFaint()))
        }
        SettingsGroupCard {
            tabResults.forEachIndexed { index, entry ->
                if (index > 0) SettingsHairline()
                Column {
                    Text(
                        (if (entry.parentFoldId == null) entry.group else entry.group + " › " + parentFoldName(entry.parentFoldId)).uppercase(),
                        style = com.overclocked.launcher.controlcenter.mono(9.5f, 700, SettingsFaint, spacingEm = 0.02f),
                        modifier = Modifier.padding(start = 14.dp, top = 8.dp, end = 14.dp)
                    )
                    entryContent(entry, true)
                }
            }
        }
    }
    }
}

@Composable
internal fun SettingsGroupHead(text: String) {
    val skin = hostedSettingsSkin()
    val label = if (skin == HostedSettingsSkin.Cyber) "// ${text.uppercase()}" else text.uppercase()
    if (skin == HostedSettingsSkin.None) {
        val m = LocalSettingsMetrics.current
        Row(
            Modifier.fillMaxWidth().padding(top = m.px(26f), bottom = m.px(4f)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(m.px(14f)),
        ) {
            Text(text.uppercase(), style = settingsMono(13f, 600, LocalAccentColor.current))
            Box(Modifier.weight(1f).height(1.dp).background(SettingsLine))
        }
        return
    }
    Text(
        label,
        style = skin.groupHeadStyle(LocalAccentColor.current),
        modifier = Modifier.padding(start = 2.dp, top = 15.dp, bottom = 7.dp)
    )
}

@Composable
private fun CustomizationSubhead(text: String) {
    Text(
        text.uppercase(),
        style = com.overclocked.launcher.controlcenter.sans(9.5f, 800, SettingsFaint),
        modifier = Modifier.padding(start = 14.dp, top = 10.dp, end = 14.dp, bottom = 2.dp)
    )
}

@Composable
internal fun SettingsGroupCard(content: @Composable ColumnScope.() -> Unit) {
    val skin = hostedSettingsSkin()
    if (skin == HostedSettingsSkin.None) {
        Column(Modifier.fillMaxWidth(), content = content)
        return
    }
    val shape = skin.cardShape()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(skin.cardColor(), shape)
            .border(1.dp, skin.cardBorder(), shape),
        content = content
    )
}

@Composable
internal fun SettingsHairline() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(hostedSettingsSkin().hairline()))
}

private fun highlightedText(text: String, tokens: List<String>, accent: Color): AnnotatedString {
    val usable = tokens.filter { it.length >= 2 }
    if (usable.isEmpty() || text.isEmpty()) return AnnotatedString(text)
    val lower = text.lowercase()
    val ranges = mutableListOf<IntRange>()
    usable.forEach { token ->
        var from = 0
        while (true) {
            val idx = lower.indexOf(token, from)
            if (idx < 0) break
            ranges += idx until idx + token.length
            from = idx + token.length
        }
    }
    if (ranges.isEmpty()) return AnnotatedString(text)
    val merged = ranges.sortedBy { it.first }
    return buildAnnotatedString {
        var pos = 0
        merged.forEach { range ->
            if (range.first > pos) append(text.substring(pos, range.first))
            val start = maxOf(pos, range.first)
            if (range.last >= start) {
                withStyle(SpanStyle(background = accent.copy(alpha = 0.42f), color = Color.White)) {
                    append(text.substring(start, range.last + 1))
                }
                pos = range.last + 1
            }
        }
        if (pos < text.length) append(text.substring(pos))
    }
}

@Composable
private fun SettingsRowShell(
    entry: SettingEntry,
    selected: Boolean,
    flash: Boolean,
    child: Boolean = false,
    enabled: Boolean = true,
    onSelectEntry: (String) -> Unit,
    onRowPositioned: (String, Float) -> Unit,
    onClick: (() -> Unit)? = null,
    tokens: List<String> = LocalSearchTokens.current,
    trailing: @Composable RowScope.() -> Unit
) {
    val accent = LocalAccentColor.current
    val skin = hostedSettingsSkin()
    val redesign = skin == HostedSettingsSkin.None
    val m = LocalSettingsMetrics.current
    val entryFocusRequester = if (!child) LocalSettingsEntryFocusRequester.current else null
    val rowTakesFocus = enabled && onClick != null
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        redesign && (focused || flash) -> Color.White.copy(alpha = 0.035f)
        redesign -> Color.Transparent
        flash || selected || focused -> skin.selectedRowFill(accent)
        child -> skin.elevated().copy(alpha = 0.45f)
        else -> Color.Transparent
    }
    val titleColor = when {
        !enabled -> skin.textMuted()
        skin == HostedSettingsSkin.Y2k && (selected || focused) -> Color(0xFF04203A)
        else -> skin.textPrimary()
    }
    val descColor = if (skin == HostedSettingsSkin.Y2k && (selected || focused)) Color(0xFF04203A) else if (redesign) SettingsMuted else skin.textMuted()
    Column(Modifier.fillMaxWidth()) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = if (redesign) m.px(if (child) 80f else 90f) else if (child) 50.dp else 53.dp)
            .then(if (skin == HostedSettingsSkin.Y2k) Modifier.clip(skin.rowShape()) else if (redesign) Modifier.clip(RoundedCornerShape(m.px(12f))) else Modifier)
            .background(bg)
            .then(if (flash && !redesign) Modifier.border(1.5.dp, accent, if (skin == HostedSettingsSkin.Cyber) ChamferShape(0.dp) else skin.rowShape()) else Modifier)
            .then(if (skin == HostedSettingsSkin.Cyber && (selected || focused)) Modifier.border(1.dp, Color(0xFF00F0FF)) else Modifier)
            .onGloballyPositioned { onRowPositioned(entry.id, it.positionInRoot().y) }
            .onFocusChanged { focused = it.hasFocus; if (it.hasFocus) onSelectEntry(entry.id) }
            .then(
                if (rowTakesFocus) {
                    Modifier
                        .then(if (entryFocusRequester != null) Modifier.focusRequester(entryFocusRequester) else Modifier)
                        .focusOutline(if (redesign) m.px(12f) else skin.rowFocusRadius())
                        .clickable { onSelectEntry(entry.id); onClick!!() }
                } else Modifier
            )
            .padding(
                start = if (redesign) m.px(if (child) 30f else 0f) else if (child) 34.dp else 14.dp,
                top = if (redesign) m.px(12f) else 9.dp,
                end = if (redesign) m.px(0f) else 14.dp,
                bottom = if (redesign) m.px(12f) else 9.dp,
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!redesign && (selected || focused)) {
            Box(Modifier.width(3.dp).height(34.dp).background(if (skin == HostedSettingsSkin.Cyber) Color(0xFFFFE14A) else accent))
            Spacer(Modifier.width(11.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                highlightedText(settingsCopy(if (entry.id == "about_rift") "Rift ${com.overclocked.launcher.BuildConfig.VERSION_NAME}" else entry.name), tokens, accent),
                style = if (redesign) settingsTitle(if (child) 19f else 21f, 600, titleColor) else skin.bodyStyle(if (child) 12.5f else 13.5f, if (child) 600 else 700, titleColor)
            )
            val shownDescription = if (entry.id == "menu_bar" && com.overclocked.launcher.ui.components.usesRiftNavDock()) {
                "Size, position, auto-hide & labels"
            } else {
                entry.description
            }
            if (shownDescription.isNotEmpty()) {
                Text(
                    highlightedText(settingsCopy(shownDescription), tokens, accent),
                    style = if (redesign) settingsBody(15.5f, 500, descColor) else skin.bodyStyle(11.5f, 500, descColor),
                    modifier = if (redesign) Modifier.padding(top = m.px(5f)) else Modifier,
                )
            }
        }
        Spacer(Modifier.width(if (redesign) m.px(24f) else 14.dp))
        androidx.compose.runtime.CompositionLocalProvider(
            LocalSettingsEntryFocusRequester provides if (!rowTakesFocus) entryFocusRequester else null
        ) {
            trailing()
        }
    }
    if (redesign) Box(Modifier.fillMaxWidth().height(1.dp).background(SettingsLine))
    }
}

@Composable
private fun SettingsValueTrailing(value: String) {
    val skin = hostedSettingsSkin()
    val redesign = skin == HostedSettingsSkin.None
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            value,
            style = if (redesign) settingsBody(17f, 600, SettingsSec) else skin.bodyStyle(12.5f, 700, skin.textMuted()),
            maxLines = 1,
        )
        Spacer(Modifier.width(if (redesign) LocalSettingsMetrics.current.px(8f) else 4.dp))
        if (redesign) Text("›", style = settingsBody(26f, 500, SettingsMuted))
        else Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = skin.textMuted(), modifier = Modifier.size(15.dp))
    }
}

@Composable
internal fun SettingsToggle(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val accent = LocalAccentColor.current
    val skin = hostedSettingsSkin()
    val entryRequester = LocalSettingsEntryFocusRequester.current
    if (skin == HostedSettingsSkin.None) {
        val m = LocalSettingsMetrics.current
        val reduce = LocalSettingsReduceMotion.current
        val knobX by androidx.compose.animation.core.animateDpAsState(
            targetValue = if (checked) m.px(26f) else 0.dp,
            animationSpec = androidx.compose.animation.core.tween(if (reduce) 0 else 240),
            label = "toggleKnob",
        )
        Box(
            Modifier
                .width(m.px(58f))
                .height(m.px(32f))
                .clip(RoundedCornerShape(99.dp))
                .background(if (checked) accent else Color.White.copy(alpha = 0.14f))
                .then(if (entryRequester != null) Modifier.focusRequester(entryRequester) else Modifier)
                .focusOutline()
                .clickable { onCheckedChange(!checked) }
                .padding(m.px(4f)),
        ) {
            Box(
                Modifier
                    .offset(x = knobX)
                    .size(m.px(24f))
                    .background(Color.White, CircleShape),
            )
        }
        return
    }
    val shape = skin.controlShape()
    Box(
        Modifier
            .width(50.dp)
            .height(29.dp)
            .clip(shape)
            .background(skin.toggleTrack(checked, accent), shape)
            .then(if (skin == HostedSettingsSkin.Cyber) Modifier.border(1.dp, Color(0x6600F0FF), shape) else Modifier)
            .then(if (entryRequester != null) Modifier.focusRequester(entryRequester) else Modifier)
            .focusOutline()
            .clickable { onCheckedChange(!checked) }
            .padding(3.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(
            Modifier.size(23.dp).background(
                if (checked) Color.White else Color(0xFF8B8996),
                if (skin == HostedSettingsSkin.Cyber) ChamferShape(4.dp) else CircleShape,
            )
        )
    }
}

@Composable
internal fun SettingsSegmented(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    val accent = LocalAccentColor.current
    val skin = hostedSettingsSkin()
    if (skin == HostedSettingsSkin.None) {
        SettingsOpenSegmented(options, selected, onSelect)
        return
    }
    val shape = skin.controlShape()
    val entryRequester = LocalSettingsEntryFocusRequester.current
    Row(
        Modifier
            .clip(shape)
            .background(skin.pageBackground(), shape)
            .border(1.dp, skin.hairline(), shape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        options.forEachIndexed { index, option ->
            val on = option == selected
            val chip = if (skin == HostedSettingsSkin.Cyber) ChamferShape(4.dp) else RoundedCornerShape(999.dp)
            Text(
                option,
                style = skin.bodyStyle(11.5f, 700, if (on) Color.White else skin.textMuted()),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    // Same shrink guard as SegmentedPill: a future
                    // wide option set compresses instead of
                    // starving its row label (Dec 16 strip fix).
                    .weight(1f, fill = false)
                    .heightIn(min = 30.dp)
                    .clip(chip)
                    .background(if (on) (if (skin == HostedSettingsSkin.Y2k) Color(0xFF38E4FF) else accent) else Color.Transparent, chip)
                    .then(if (index == 0 && entryRequester != null) Modifier.focusRequester(entryRequester) else Modifier)
                    .focusOutline()
                    .clickable { onSelect(option) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun SettingsDropdown(value: String, options: List<String>, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val entryRequester = LocalSettingsEntryFocusRequester.current
    Box {
        Row(
            Modifier
                .then(if (entryRequester != null) Modifier.focusRequester(entryRequester) else Modifier)
                .focusOutline()
                .clickable { open = true }
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val skin = hostedSettingsSkin()
            Text(value, style = skin.bodyStyle(12.5f, 700, skin.textMuted()), maxLines = 1)
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = skin.textMuted(), modifier = Modifier.size(15.dp))
        }
        val skin = hostedSettingsSkin()
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.background(skin.cardColor()),
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option, style = skin.bodyStyle(13f, 700, skin.textPrimary())) },
                    onClick = { open = false; onSelect(option) },
                )
            }
        }
    }
}

/**
 * Rift Resume Tier 1 consent row. Turning the toggle on probes
 * for the device's root bridge (AYN/Retroid PServerBinder,
 * AYANEO xsu); only a found bridge reaches the consent dialog,
 * and only consent flips the stored pref that starts the
 * helper (MainActivity owns the helper lifecycle). Turning it
 * off stops the helper and Rift falls back to standard
 * (Tier 2) resume. Default OFF.
 */
@Composable
private fun EnhancedAccessTrailing(repository: LauncherRepository?, context: android.content.Context) {
    val scope = rememberCoroutineScope()
    val enabled by (repository?.enhancedAccessEnabled
        ?: kotlinx.coroutines.flow.flowOf(false)).collectAsState(initial = false)
    val helperState by EnhancedAccess.state.collectAsState()
    var probing by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var showConsent by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var showUnsupported by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var probedRoute by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf<EnhancedAccess.Route?>(null)
    }

    val status = when {
        !enabled -> "Off" to false
        helperState == EnhancedAccess.HelperState.RUNNING ->
            "Active (${if (EnhancedAccess.currentRoute() == EnhancedAccess.Route.XSU) "xsu" else "PServer"})" to false
        helperState == EnhancedAccess.HelperState.UNRESPONSIVE ->
            "Helper not responding (standard resume)" to true
        helperState == EnhancedAccess.HelperState.UNAVAILABLE -> "Unavailable" to true
        else -> "Starting…" to false
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        SettingsPill(status.first, warn = status.second, outlineOnly = !enabled)
        Spacer(Modifier.width(10.dp))
        SettingsToggle(enabled) { turningOn ->
            if (repository == null || probing) return@SettingsToggle
            if (!turningOn) {
                scope.launch { repository.setEnhancedAccessEnabled(false) }
            } else {
                probing = true
                scope.launch {
                    EnhancedAccess.init(context)
                    val route = EnhancedAccess.probe()
                    probing = false
                    if (route == null) {
                        showUnsupported = true
                    } else {
                        probedRoute = route
                        showConsent = true
                    }
                }
            }
        }
    }

    if (showConsent) {
        AlertDialog(
            onDismissRequest = { showConsent = false },
            title = { Text("Turn on enhanced device access?") },
            text = {
                Text(
                    "Rift will use this device's built-in service bridge " +
                        "(${if (probedRoute == EnhancedAccess.Route.XSU) "xsu" else "PServer"}) to run a small " +
                        "Rift helper with system-level access. The helper only reads the list of " +
                        "running tasks and brings your game's task back to the front, the same " +
                        "thing the Recents screen does, so Jump Back In lands you exactly where " +
                        "you left off, every time.\n\n" +
                        "It never reads game files, saves, or other apps' data, and it stops when " +
                        "you turn this off. If the bridge is unavailable, Rift quietly uses " +
                        "standard resume instead.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showConsent = false
                    scope.launch { repository?.setEnhancedAccessEnabled(true) }
                }) { Text("Turn on") }
            },
            dismissButton = {
                TextButton(onClick = { showConsent = false }) { Text("Not now") }
            },
        )
    }
    if (showUnsupported) {
        AlertDialog(
            onDismissRequest = { showUnsupported = false },
            title = { Text("Not supported on this device") },
            text = {
                Text(
                    "Rift couldn't find a service bridge it can use on this device, so " +
                        "enhanced resume can't turn on here. Standard resume still works, " +
                        "Jump Back In brings your game forward the regular way.",
                )
            },
            confirmButton = {
                TextButton(onClick = { showUnsupported = false }) { Text("OK") }
            },
        )
    }
}

/**
 * Rift Resume fix #3 diagnostics readout: the last Resume
 * events (session, leave snapshot, liveness reads + fold
 * decisions, bring-forward path + result, seal armed/played)
 * plus helper state and the tracked session, so an on-device
 * failure can be read off the screen instead of guessed at.
 * Same lines go to logcat under RiftResumeDiag.
 */
@Composable
private fun ResumeDiagnosticsTrailing(repository: LauncherRepository?) {
    val events by ResumeDiagnostics.events.collectAsState()
    val helperState by EnhancedAccess.state.collectAsState()
    val session by (repository?.activeSession
        ?: kotlinx.coroutines.flow.flowOf(null)).collectAsState(initial = null)
    var show by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

    Row(verticalAlignment = Alignment.CenterVertically) {
        SettingsPill("${events.size} events", outlineOnly = true)
        Spacer(Modifier.width(10.dp))
        Text(
            "View",
            style = com.overclocked.launcher.controlcenter.sans(12.5f, 700, OverclockedColors.TextMuted),
            maxLines = 1,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .focusOutline()
                .clickable { show = true }
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }

    if (show) {
        AlertDialog(
            onDismissRequest = { show = false },
            title = { Text("Resume diagnostics") },
            text = {
                Column(
                    Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        "Helper: $helperState (${EnhancedAccess.currentRoute() ?: "no route"})\n" +
                            ResumeDiagnostics.sessionSummary(session),
                        style = com.overclocked.launcher.controlcenter.mono(10f, 700, OverclockedColors.TextMuted),
                    )
                    Spacer(Modifier.height(10.dp))
                    if (events.isEmpty()) {
                        Text(
                            "No Resume events yet this run. Launch a game, come Home, " +
                                "then tap Jump Back In and check here.",
                            style = com.overclocked.launcher.controlcenter.sans(11.5f, 500, OverclockedColors.TextMuted),
                        )
                    } else {
                        events.takeLast(20).forEach { event ->
                            Text(
                                event.render(),
                                style = com.overclocked.launcher.controlcenter.mono(9.5f, 500, OverclockedColors.TextMuted),
                                modifier = Modifier.padding(vertical = 2.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { show = false }) { Text("Close") }
            },
        )
    }
}

/**
 * Rift Radio unlock-resume diagnostics readout (round 3):
 * the live radio snapshot plus the last lock/unlock events
 * (lock snapshot with pause reason + wasPlayingBeforeLock,
 * unlock triggers, focus results, player state before/after
 * each start attempt, final outcome), so a lock→unlock
 * failure can be read off one screenshot instead of guessed
 * at. Same lines go to logcat under RiftRadioDiag.
 */
@Composable
private fun RadioDiagnosticsTrailing() {
    val events by com.overclocked.launcher.data.RadioDiagnostics.events.collectAsState()
    val snapshot by com.overclocked.launcher.data.RadioDiagnostics.snapshot.collectAsState()
    var show by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

    Row(verticalAlignment = Alignment.CenterVertically) {
        SettingsPill("${events.size} events", outlineOnly = true)
        Spacer(Modifier.width(10.dp))
        Text(
            "View",
            style = com.overclocked.launcher.controlcenter.sans(12.5f, 700, OverclockedColors.TextMuted),
            maxLines = 1,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .focusOutline()
                .clickable { show = true }
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }

    if (show) {
        AlertDialog(
            onDismissRequest = { show = false },
            title = { Text("Radio diagnostics") },
            text = {
                Column(
                    Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        snapshot,
                        style = com.overclocked.launcher.controlcenter.mono(10f, 700, OverclockedColors.TextMuted),
                    )
                    Spacer(Modifier.height(10.dp))
                    if (events.isEmpty()) {
                        Text(
                            "No radio events yet this run. Play a track, lock the " +
                                "screen, unlock, then check here.",
                            style = com.overclocked.launcher.controlcenter.sans(11.5f, 500, OverclockedColors.TextMuted),
                        )
                    } else {
                        events.takeLast(24).forEach { event ->
                            Text(
                                event.render(),
                                style = com.overclocked.launcher.controlcenter.mono(9.5f, 500, OverclockedColors.TextMuted),
                                modifier = Modifier.padding(vertical = 2.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { show = false }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun SettingsPill(text: String, warn: Boolean = false, outlineOnly: Boolean = false) {
    if (hostedSettingsSkin() == HostedSettingsSkin.None) {
        Text(
            text,
            style = settingsBody(17f, 600, if (warn) SettingsWarn else SettingsSec),
            maxLines = 1,
        )
        return
    }
    val color = if (warn) OverclockedColors.Warn else OverclockedColors.Ok
    Text(
        text,
        style = if (outlineOnly) com.overclocked.launcher.controlcenter.mono(9.5f, 700, color) else com.overclocked.launcher.controlcenter.sans(11f, 800, color),
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (outlineOnly) Color.Transparent else color.copy(alpha = 0.12f), RoundedCornerShape(999.dp))
            .then(if (outlineOnly) Modifier.border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(999.dp)) else Modifier)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    )
}

@Composable
internal fun SettingsSlider(value: Float, min: Float, max: Float, step: Float, width: androidx.compose.ui.unit.Dp = 110.dp, readoutColor: Color = OverclockedColors.TextMuted, enabled: Boolean = true, readout: ((Float) -> String)? = null, onValueChange: (Float) -> Unit) {
    val accent = LocalAccentColor.current
    fun snap(v: Float): Float =
        (min + ((v - min) / step).roundToInt() * step).coerceIn(min, max)
    // Dec 15 fix: this slider previously had NO drag gesture —
    // only a tap detector that stepped +5% per tap regardless of
    // position, so dragging did nothing (Chris's report). Now:
    // horizontal drag + tap-to-seek map finger x to a snapped
    // value, the thumb tracks the finger via optimistic local
    // state while the persisted value catches up, and D-pad
    // left/right still adjusts when focused. Horizontal drags
    // are consumed here; vertical drags still scroll the pane.
    val dragState = remember { mutableStateOf<Float?>(null) }
    val draggingState = remember { mutableStateOf(false) }
    val currentValue = rememberUpdatedState(value)
    val currentOnValueChange = rememberUpdatedState(onValueChange)
    val shown = dragState.value ?: value
    val fraction = ((shown - min) / (max - min)).coerceIn(0f, 1f)
    val entryRequester = LocalSettingsEntryFocusRequester.current
    val focusRequester = entryRequester ?: remember { androidx.compose.ui.focus.FocusRequester() }
    fun setFromX(x: Float, widthPx: Int, thumbPx: Float) {
        val usable = (widthPx - thumbPx).coerceAtLeast(1f)
        val raw = min + ((x - thumbPx / 2f) / usable).coerceIn(0f, 1f) * (max - min)
        val snapped = snap(raw)
        if (snapped != (dragState.value ?: currentValue.value)) {
            dragState.value = snapped
            currentOnValueChange.value(snapped)
        }
    }
    val redesignSlider = hostedSettingsSkin() == HostedSettingsSkin.None
    val sliderMetrics = LocalSettingsMetrics.current
    val sliderWidth = if (redesignSlider) sliderMetrics.px(272f) else width
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.alpha(if (enabled) 1f else 0.4f)) {
        Box(
            Modifier
                .width(sliderWidth)
                .height(if (redesignSlider) sliderMetrics.px(40f) else 40.dp)
                .onPreviewKeyEvent { e ->
                    if (!enabled) return@onPreviewKeyEvent false
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (e.key) {
                        Key.DirectionLeft -> { currentOnValueChange.value(snap(shown - step)); true }
                        Key.DirectionRight -> { currentOnValueChange.value(snap(shown + step)); true }
                        Key.DirectionCenter, Key.Enter -> { currentOnValueChange.value(snap(shown + step)); true }
                        else -> false
                    }
                }
                .focusOutline()
                .focusRequester(focusRequester)
                .focusable(enabled = enabled)
                .pointerInput(min, max, step, enabled) {
                    if (!enabled) return@pointerInput
                    val thumbPx = 16.dp.toPx()
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            draggingState.value = true
                            runCatching { focusRequester.requestFocus() }
                            setFromX(offset.x, size.width, thumbPx)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            setFromX(change.position.x, size.width, thumbPx)
                        },
                        onDragEnd = { draggingState.value = false; dragState.value = null },
                        onDragCancel = { draggingState.value = false; dragState.value = null }
                    )
                }
                .pointerInput(min, max, step, enabled) {
                    if (!enabled) return@pointerInput
                    val thumbPx = 16.dp.toPx()
                    detectTapGestures(onPress = { offset ->
                        runCatching { focusRequester.requestFocus() }
                        setFromX(offset.x, size.width, thumbPx)
                        tryAwaitRelease()
                        if (!draggingState.value) dragState.value = null
                    })
                },
            contentAlignment = Alignment.CenterStart
        ) {
            val skin = hostedSettingsSkin()
            val track = if (skin == HostedSettingsSkin.Cyber) ChamferShape(2.dp) else RoundedCornerShape(99.dp)
            val trackH = if (redesignSlider) sliderMetrics.px(6f) else 6.dp
            Box(Modifier.fillMaxWidth().height(trackH).background(if (redesignSlider) Color.White.copy(alpha = 0.12f) else skin.elevated(), track))
            Box(Modifier.fillMaxWidth(fraction).height(trackH).background(if (skin == HostedSettingsSkin.Y2k) Color(0xFF38E4FF) else accent, track))
            Box(Modifier.fillMaxWidth(fraction.coerceIn(0.08f, 1f)), contentAlignment = Alignment.CenterEnd) {
                Box(Modifier.size(if (redesignSlider) sliderMetrics.px(22f) else 16.dp).background(Color.White, if (skin == HostedSettingsSkin.Cyber) ChamferShape(3.dp) else CircleShape))
            }
        }
        Spacer(Modifier.width(if (redesignSlider) sliderMetrics.px(16f) else 8.dp))
        Text(
            readout?.invoke(shown) ?: "${(shown * 100).toInt()}%",
            style = if (redesignSlider) settingsMono(16f, 600, SettingsSec) else com.overclocked.launcher.controlcenter.mono(11f, 700, readoutColor),
            modifier = Modifier.width(if (redesignSlider) sliderMetrics.px(78f) else 36.dp),
        )
    }
}

@Composable
private fun SettingsSwatches(accentArgb: Int, onAccentChanged: (Int) -> Unit, onCustomClick: () -> Unit) {
    val entryRequester = LocalSettingsEntryFocusRequester.current
    val redesign = hostedSettingsSkin() == HostedSettingsSkin.None
    val m = LocalSettingsMetrics.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(if (redesign) m.px(10f) else 7.dp),
        modifier = if (redesign) Modifier.horizontalScroll(rememberScrollState()) else Modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ACCENT_PRESETS.forEachIndexed { index, (name, argb) ->
            if (redesign) {
                Row(
                    Modifier
                        .then(if (index == 0 && entryRequester != null) Modifier.focusRequester(entryRequester) else Modifier)
                        .focusOutline()
                        .clickable { onAccentChanged(argb) }
                        .padding(vertical = m.px(6f)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(m.px(8f)),
                ) {
                    Box(
                        Modifier
                            .size(m.px(16f))
                            .clip(CircleShape)
                            .background(Color(argb), CircleShape)
                            .then(if (argb == accentArgb) Modifier.border(m.px(2f), Color.White, CircleShape) else Modifier),
                    )
                    Text(name, style = settingsBody(16f, 600, if (argb == accentArgb) SettingsText else SettingsMuted), maxLines = 1)
                }
            } else Box(
                Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(argb), RoundedCornerShape(8.dp))
                    .then(if (argb == accentArgb) Modifier.border(2.dp, Color.White, RoundedCornerShape(8.dp)) else Modifier)
                    .then(if (index == 0 && entryRequester != null) Modifier.focusRequester(entryRequester) else Modifier)
                    .focusOutline()
                    .clickable { onAccentChanged(argb) }
            )
        }
        Text(
            "+",
            style = if (redesign) settingsBody(20f, 600, SettingsMuted) else com.overclocked.launcher.controlcenter.sans(16f, 800, OverclockedColors.TextPrimary),
            modifier = Modifier
                .then(if (redesign) Modifier.padding(horizontal = m.px(8f), vertical = m.px(6f)) else Modifier.size(24.dp).clip(RoundedCornerShape(8.dp)).background(SettingsElevated2, RoundedCornerShape(8.dp)).padding(start = 7.dp, top = 1.dp))
                .focusOutline()
                .clickable { onCustomClick() }
        )
    }
}

@Composable
internal fun SettingsFoldTrailing(expanded: Boolean, value: String? = null) {
    val skin = hostedSettingsSkin()
    val redesign = skin == HostedSettingsSkin.None
    val m = LocalSettingsMetrics.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (value != null) {
            Text(
                value,
                style = if (redesign) settingsBody(17f, 600, SettingsSec) else skin.bodyStyle(12.5f, 700, skin.textMuted()),
                maxLines = 1,
            )
            Spacer(Modifier.width(if (redesign) m.px(8f) else 4.dp))
        }
        if (redesign) {
            Text("›", style = settingsBody(26f, 500, SettingsMuted))
        } else Icon(
            if (expanded) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = skin.textMuted(),
            modifier = Modifier.size(18.dp)
        )
    }
}

// ---- Rift Radio (0.6.0 track) ----

/** Fold + two-tap-confirm state for the radio rows (kept out of the entry-content parameter list). */
/** Fold, dialog, and unlink-confirm state for Retroshelf (kept out of the entry-content parameter list). */
private object RetroshelfSettingsUiState {
    var expanded by mutableStateOf(false)
    var linkDialogOpen by mutableStateOf(false)
    var unlinkArmed by mutableStateOf(false)
}

private object OchqSettingsUiState {
    var expanded by mutableStateOf(false)
    var linkDialogOpen by mutableStateOf(false)
    var signOutArmed by mutableStateOf(false)
}

private object RadioSettingsUiState {
    var tracksExpanded by mutableStateOf(false)
    var deleteArmedTrackId by mutableStateOf<String?>(null)
    var deleteAllArmed by mutableStateOf(false)
    /** Pack whose detail is open in the Packs section (null = browser). */
    var openPackId by mutableStateOf<String?>(null)
    /** True while the My Pack builder replaces the browser. */
    var showMyPack by mutableStateOf(false)
}


/**
 * Radio tab header card (approved mockup, copied 100%): artwork
 * tile with crack lines + equalizer, NOW PLAYING kicker, track
 * title, "Rios · Radio Pack v1", scrolling marquee pill, red
 * play/pause circle + next circle. Off/empty states dim the
 * card and swap the kicker (RADIO OFF / NO TRACKS).
 */
@Composable
private fun RadioNowPlayingCard() {
    val accent = LocalAccentColor.current
    val state by com.overclocked.launcher.data.RiftRadio.state.collectAsState()
    val ready = state as? com.overclocked.launcher.data.RiftRadio.State.Ready
    val playing = ready?.playing == true
    val current = ready?.current
    val off = state is com.overclocked.launcher.data.RiftRadio.State.Off
    val noTracks = ready != null && ready.downloadedIds.isEmpty()
    val kicker = when {
        off -> "RADIO OFF"
        noTracks -> "NO TRACKS"
        playing -> "NOW PLAYING"
        current != null -> "PAUSED"
        state is com.overclocked.launcher.data.RiftRadio.State.Downloading -> "DOWNLOADING"
        state is com.overclocked.launcher.data.RiftRadio.State.Failed -> "DOWNLOAD FAILED"
        else -> "NOW PLAYING"
    }
    val title = when {
        noTracks -> "Rift Radio"
        current != null -> com.overclocked.launcher.data.RadioDisplay.title(current)
        off -> "Rift Radio"
        else -> "Rift Radio"
    }
    val currentPackName = current?.let { track ->
        com.overclocked.launcher.data.radioPackById(track.packId)?.name
    }
    val subtitle = when {
        noTracks -> "Download a pack to bring the music back"
        current != null -> "${com.overclocked.launcher.data.RadioDisplay.artist(current)} · ${currentPackName ?: "Rift Radio"}"
        off -> "Rios · Rift Radio"
        else -> "Rios · Rift Radio"
    }
    val marquee = com.overclocked.launcher.data.RadioText.pillLine(state).ifEmpty { "Rift Radio · Off" }
    val cardContext = androidx.compose.ui.platform.LocalContext.current
    val cardScope = rememberCoroutineScope()
    val redesign = hostedSettingsSkin() == HostedSettingsSkin.None
    val m = LocalSettingsMetrics.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = if (redesign) m.px(18f) else 10.dp, bottom = if (redesign) m.px(8f) else 2.dp)
            .alpha(if (off) 0.45f else 1f)
            .then(
                if (redesign) Modifier.padding(horizontal = m.px(4f), vertical = m.px(8f))
                else Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(listOf(Color(0xFF211211), Color(0xFF161212))),
                        RoundedCornerShape(16.dp)
                    )
                    .border(1.dp, Color(0xFF3D2422), RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Artwork tile: crack lines behind the equalizer.
        Box(
            Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF120B0B), RoundedCornerShape(12.dp))
                .border(1.dp, Color(0xFF4A2622), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val crack = Color(0xFFC93E35).copy(alpha = 0.5f)
                drawLine(crack, androidx.compose.ui.geometry.Offset(size.width * 0.15f, size.height * 0.1f), androidx.compose.ui.geometry.Offset(size.width * 0.45f, size.height * 0.5f), strokeWidth = 2f)
                drawLine(crack, androidx.compose.ui.geometry.Offset(size.width * 0.45f, size.height * 0.5f), androidx.compose.ui.geometry.Offset(size.width * 0.35f, size.height * 0.9f), strokeWidth = 2f)
                drawLine(crack, androidx.compose.ui.geometry.Offset(size.width * 0.45f, size.height * 0.5f), androidx.compose.ui.geometry.Offset(size.width * 0.85f, size.height * 0.65f), strokeWidth = 2f)
                drawLine(crack, androidx.compose.ui.geometry.Offset(size.width * 0.7f, size.height * 0.08f), androidx.compose.ui.geometry.Offset(size.width * 0.45f, size.height * 0.5f), strokeWidth = 2f)
            }
            com.overclocked.launcher.ui.components.RadioEqualizerGlyph(playing = playing, color = Color(0xFFFF5A4E))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(kicker, style = if (redesign) settingsMono(12f, 600, SettingsOk) else com.overclocked.launcher.controlcenter.mono(9.5f, 600, Color(0xFF3FAE74), spacingEm = 0.06f))
            Text(
                title,
                style = if (redesign) settingsTitle(21f, 600) else com.overclocked.launcher.controlcenter.sans(19f, 700, OverclockedColors.TextPrimary),
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
            Text(subtitle, style = if (redesign) settingsBody(15f, 500, SettingsMuted) else com.overclocked.launcher.controlcenter.sans(11.5f, 500, Color(0xFFA39898)), maxLines = 1)
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .width(240.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xFF0F0C0C), RoundedCornerShape(999.dp))
                    .border(1.dp, Color(0xFF2C2121), RoundedCornerShape(999.dp))
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                com.overclocked.launcher.ui.components.RadioMarqueeText(
                    text = marquee,
                    style = com.overclocked.launcher.controlcenter.mono(10f, 600, Color(0xFFB9AEAE)),
                    scrolling = playing
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        // Play / pause (red circle, mockup)
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color(0xFFE5483F), CircleShape)
                .focusOutline()
                .clickable {
                    if (off) cardScope.launch { com.overclocked.launcher.data.RiftRadio.setEnabled(cardContext, true) }
                    else com.overclocked.launcher.data.RiftRadio.togglePlayPause()
                },
            contentAlignment = Alignment.Center
        ) {
            if (playing) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.width(4.dp).height(16.dp).background(Color.White, RoundedCornerShape(2.dp)))
                    Box(Modifier.width(4.dp).height(16.dp).background(Color.White, RoundedCornerShape(2.dp)))
                }
            } else {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Play", tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.width(8.dp))
        // Next track (dark circle, mockup)
        Box(
            Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(Color(0xFF1B1414), CircleShape)
                .border(1.dp, Color(0xFF3A2A2A), CircleShape)
                .focusOutline()
                .clickable { com.overclocked.launcher.data.RiftRadio.next() },
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Next track", tint = OverclockedColors.TextPrimary, modifier = Modifier.size(16.dp))
                Box(Modifier.width(3.dp).height(13.dp).background(OverclockedColors.TextPrimary, RoundedCornerShape(2.dp)))
            }
        }
    }
    if (redesign) Box(Modifier.fillMaxWidth().height(1.dp).background(SettingsLine))
}

@Composable
private fun RadioDimmed(enabled: Boolean, content: @Composable () -> Unit) {
    Box(Modifier.alpha(if (enabled) 1f else 0.4f)) {
        content()
        if (!enabled) {
            Box(Modifier.matchParentSize().clickable { })
        }
    }
}

@Composable
private fun RadioEnabledTrailing(context: android.content.Context) {
    val enabled by com.overclocked.launcher.data.RiftRadio.enabledFlow(context).collectAsState(initial = false)
    val scope = rememberCoroutineScope()
    SettingsToggle(enabled) { on -> scope.launch { com.overclocked.launcher.data.RiftRadio.setEnabled(context, on) } }
}

@Composable
private fun RadioMixTrailing(context: android.content.Context) {
    val mix by com.overclocked.launcher.data.RiftRadio.mixFlow(context)
        .collectAsState(initial = com.overclocked.launcher.data.RadioMix.BED)
    val scope = rememberCoroutineScope()
    SettingsSegmented(
        listOf("Radio bed", "Full track"),
        if (mix == com.overclocked.launcher.data.RadioMix.BED) "Radio bed" else "Full track"
    ) { label ->
        scope.launch {
            com.overclocked.launcher.data.RiftRadio.setMix(
                context,
                if (label == "Full track") com.overclocked.launcher.data.RadioMix.FULL
                else com.overclocked.launcher.data.RadioMix.BED
            )
        }
    }
}

@Composable
private fun RadioVolumeTrailing(context: android.content.Context) {
    val volume by com.overclocked.launcher.data.RiftRadio.volumeFlow(context)
        .collectAsState(initial = com.overclocked.launcher.data.RiftRadio.DEFAULT_VOLUME)
    val scope = rememberCoroutineScope()
    SettingsSlider(volume, 0f, 1f, 0.05f, width = 170.dp, readoutColor = Color(0xFF3FAE74)) { v ->
        scope.launch { com.overclocked.launcher.data.RiftRadio.setVolume(context, v) }
    }
}

@Composable
private fun RadioLoFiTrailing(context: android.content.Context) {
    val loFi by com.overclocked.launcher.data.RiftRadio.loFiFlow(context)
        .collectAsState(initial = com.overclocked.launcher.data.RiftRadio.DEFAULT_LOFI)
    val scope = rememberCoroutineScope()
    SettingsSlider(loFi, 0f, 1f, 0.05f, width = 170.dp, readoutColor = Color(0xFF3FAE74)) { v ->
        scope.launch { com.overclocked.launcher.data.RiftRadio.setLoFi(context, v) }
    }
}

@Composable
private fun RadioShuffleTrailing(context: android.content.Context) {
    val shuffle by com.overclocked.launcher.data.RiftRadio.shuffleFlow(context).collectAsState(initial = true)
    val scope = rememberCoroutineScope()
    SettingsToggle(shuffle) { on -> scope.launch { com.overclocked.launcher.data.RiftRadio.setShuffle(context, on) } }
}

@Composable
private fun ToastSoundEnabledTrailing(context: android.content.Context) {
    val enabled by com.overclocked.launcher.data.ToastSound.enabledFlow(context).collectAsState(initial = true)
    val scope = rememberCoroutineScope()
    SettingsToggle(enabled) { on -> scope.launch { com.overclocked.launcher.data.ToastSound.setEnabled(context, on) } }
}

@Composable
private fun ToastSoundVolumeTrailing(context: android.content.Context) {
    val volume by com.overclocked.launcher.data.ToastSound.volumeFlow(context)
        .collectAsState(initial = com.overclocked.launcher.data.ToastSoundLogic.DEFAULT_VOLUME)
    val scope = rememberCoroutineScope()
    SettingsSlider(volume, 0f, 1f, 0.05f, width = 170.dp, readoutColor = Color(0xFF3FAE74)) { v ->
        scope.launch { com.overclocked.launcher.data.ToastSound.setVolume(context, v) }
    }
}

/** Short pack summary for the Tracks fold header ("9 of 13 downloaded"). */
@Composable
private fun RadioPackSummary(): String {
    val state by com.overclocked.launcher.data.RiftRadio.state.collectAsState()
    val total = com.overclocked.launcher.data.RiftRadio.manifestTracks().size
    val downloaded = (state as? com.overclocked.launcher.data.RiftRadio.State.Ready)?.downloadedIds?.size ?: 0
    return if (total == 0) "Not downloaded" else "$downloaded of $total downloaded"
}

@Composable
private fun RadioPackTrailing(context: android.content.Context) {
    val state by com.overclocked.launcher.data.RiftRadio.state.collectAsState()
    val total = com.overclocked.launcher.data.RiftRadio.manifestTracks().size
    val ready = state as? com.overclocked.launcher.data.RiftRadio.State.Ready
    when (state) {
        is com.overclocked.launcher.data.RiftRadio.State.Downloading -> {
            val downloading = state as com.overclocked.launcher.data.RiftRadio.State.Downloading
            SettingsPill("Downloading… ${downloading.percent}%")
        }
        is com.overclocked.launcher.data.RiftRadio.State.Failed -> {
            SettingsValueTrailing("Retry")
        }
        else -> {
            val downloaded = ready?.downloadedIds?.size ?: 0
            SettingsValueTrailing(
                when {
                    total > 0 && downloaded >= total -> "Downloaded · $total tracks"
                    downloaded > 0 -> "$downloaded of $total · tap to finish"
                    else -> "Tap to download"
                }
            )
        }
    }
}

/**
 * Packs section body (approved mockup rift-radio-packs-mockup-v2):
 * Screen 1's source chips + pack cards, Screen 2's pack detail
 * and Screen 3's My Pack builder, swapped in place.
 */
@Composable
private fun RadioPacksContent(context: android.content.Context) {
    val state by com.overclocked.launcher.data.RiftRadio.state.collectAsState()
    val ready = state as? com.overclocked.launcher.data.RiftRadio.State.Ready
    val packStates by com.overclocked.launcher.data.RiftRadio.packStates.collectAsState()
    val source by com.overclocked.launcher.data.RiftRadio.sourceFlow(context)
        .collectAsState(initial = com.overclocked.launcher.data.RadioSource.ALL)
    val ratings by com.overclocked.launcher.data.RiftRadio.ratingsFlow(context)
        .collectAsState(initial = emptyMap())
    val useMyStars by com.overclocked.launcher.data.RiftRadio.useMyStarsFlow(context)
        .collectAsState(initial = true)
    val myPackIds by com.overclocked.launcher.data.RiftRadio.myPackFlow(context)
        .collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val downloadedIds = ready?.downloadedIds ?: emptySet()
    val currentTrackId = ready?.current?.id
    val isPlaying = ready?.playing == true

    fun deleteTap(trackId: String) {
        if (RadioSettingsUiState.deleteArmedTrackId == trackId) {
            com.overclocked.launcher.data.RiftRadio.deleteTrack(trackId)
            RadioSettingsUiState.deleteArmedTrackId = null
        } else {
            RadioSettingsUiState.deleteArmedTrackId = trackId
        }
    }

    Column(Modifier.fillMaxWidth()) {
        val openPack = RadioSettingsUiState.openPackId?.let {
            com.overclocked.launcher.data.radioPackById(it)
        }
        when {
            RadioSettingsUiState.showMyPack -> {
                RadioPacksBackRow("My Pack") { RadioSettingsUiState.showMyPack = false }
                Spacer(Modifier.height(8.dp))
                val myTracks = com.overclocked.launcher.data.RadioSourceLogic.pool(
                    com.overclocked.launcher.data.RadioSource.MY_PACK,
                    com.overclocked.launcher.data.RiftRadio.allTracks(),
                    myPackIds,
                )
                com.overclocked.launcher.ui.components.RadioMyPackBuilder(
                    tracks = myTracks,
                    downloadedIds = downloadedIds,
                    currentTrackId = currentTrackId,
                    isPlaying = isPlaying,
                    ratings = ratings,
                    useMyStars = useMyStars,
                    deleteArmedTrackId = RadioSettingsUiState.deleteArmedTrackId,
                    onPlayMyPack = { com.overclocked.launcher.data.RiftRadio.playMyPack() },
                    onPlayTrack = { com.overclocked.launcher.data.RiftRadio.playTrackById(it) },
                    onRate = { id, stars -> scope.launch { com.overclocked.launcher.data.RiftRadio.setRating(context, id, stars) } },
                    onToggleMyPack = { id -> scope.launch { com.overclocked.launcher.data.RiftRadio.toggleMyPack(context, id) } },
                    onDeleteTap = { deleteTap(it) },
                )
            }
            openPack != null -> {
                RadioPacksBackRow(openPack.name) { RadioSettingsUiState.openPackId = null }
                Spacer(Modifier.height(8.dp))
                com.overclocked.launcher.ui.components.RadioPackDetail(
                    pack = openPack,
                    tracks = com.overclocked.launcher.data.RiftRadio.packTracks(openPack.id),
                    downloadedIds = downloadedIds,
                    currentTrackId = currentTrackId,
                    isPlaying = isPlaying,
                    ratings = ratings,
                    useMyStars = useMyStars,
                    myPackIds = myPackIds,
                    deleteArmedTrackId = RadioSettingsUiState.deleteArmedTrackId,
                    onPlayPack = { com.overclocked.launcher.data.RiftRadio.playPack(openPack.id) },
                    onPlayTrack = { com.overclocked.launcher.data.RiftRadio.playTrackById(it) },
                    onRate = { id, stars -> scope.launch { com.overclocked.launcher.data.RiftRadio.setRating(context, id, stars) } },
                    onToggleMyPack = { id -> scope.launch { com.overclocked.launcher.data.RiftRadio.toggleMyPack(context, id) } },
                    onDeleteTap = { deleteTap(it) },
                )
            }
            else -> {
                if (hostedSettingsSkin() == HostedSettingsSkin.None) {
                    SettingsGroupHead("Now playing source")
                    SettingsOpenSegmented(
                        options = com.overclocked.launcher.data.RadioSource.entries.map { it.label },
                        selected = source.label,
                        onSelect = { label ->
                            val picked = com.overclocked.launcher.data.RadioSource.entries.first { it.label == label }
                            scope.launch { com.overclocked.launcher.data.RiftRadio.setSource(context, picked) }
                        },
                    )
                    SettingsGroupHead("Packs")
                } else {
                com.overclocked.launcher.ui.components.RadioSourceChips(
                    selected = source,
                    onSelect = { picked -> scope.launch { com.overclocked.launcher.data.RiftRadio.setSource(context, picked) } },
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    "PACKS",
                    style = com.overclocked.launcher.controlcenter.sans(10.5f, 800, LocalAccentColor.current),
                    modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
                )
                }
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    com.overclocked.launcher.data.RADIO_PACKS.forEach { pack ->
                        com.overclocked.launcher.ui.components.RadioPackCard(
                            pack = pack,
                            packState = packStates[pack.id]
                                ?: com.overclocked.launcher.data.RiftRadio.PackState(
                                    com.overclocked.launcher.data.RiftRadio.PackStatus.NOT_DOWNLOADED
                                ),
                            onOpen = { RadioSettingsUiState.openPackId = pack.id },
                            onDownload = { com.overclocked.launcher.data.RiftRadio.downloadPack(pack.id) },
                        )
                    }
                    com.overclocked.launcher.ui.components.RadioMyPackCard(
                        trackCount = myPackIds.size,
                        useMyStars = useMyStars,
                        onBuild = { RadioSettingsUiState.showMyPack = true },
                    )
                }
                Spacer(Modifier.height(9.dp))
                Text(
                    "Packs download track-by-track on first play, same as today, nothing bulk-downloads without asking. New packs appear here when they drop; a Blade toast announces them.",
                    style = com.overclocked.launcher.controlcenter.sans(11.5f, 500, Color(0xFFB9A5A1)),
                )
            }
        }
    }
}

/** Back row for the pack detail / My Pack sub-views. */
@Composable
private fun RadioPacksBackRow(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(999.dp))
                .focusOutline()
                .clickable { onBack() }
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Text("‹ Packs", style = com.overclocked.launcher.controlcenter.sans(12f, 700, OverclockedColors.TextPrimary), maxLines = 1)
        }
        Spacer(Modifier.width(10.dp))
        Text(title, style = com.overclocked.launcher.controlcenter.sans(13f, 700, OverclockedColors.TextPrimary), maxLines = 1)
    }
}

/** "Use my stars" switch (mockup Screen 4, ROTATION). */
@Composable
private fun RadioUseStarsTrailing(context: android.content.Context) {
    val useMyStars by com.overclocked.launcher.data.RiftRadio.useMyStarsFlow(context)
        .collectAsState(initial = true)
    val scope = rememberCoroutineScope()
    SettingsToggle(useMyStars) { on ->
        scope.launch { com.overclocked.launcher.data.RiftRadio.setUseMyStars(context, on) }
    }
}

/** Rated-tracks count + reset (mockup Screen 4, ROTATION). */
@Composable
private fun RadioRatedTrailing(context: android.content.Context) {
    val ratings by com.overclocked.launcher.data.RiftRadio.ratingsFlow(context)
        .collectAsState(initial = emptyMap())
    val total = com.overclocked.launcher.data.RiftRadio.allTracks().size
    val scope = rememberCoroutineScope()
    Row(verticalAlignment = Alignment.CenterVertically) {
        SettingsValueTrailing("${ratings.size} of $total tracks rated")
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(999.dp))
                .focusOutline()
                .clickable { scope.launch { com.overclocked.launcher.data.RiftRadio.resetRatings(context) } }
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Text("Reset my ratings", style = com.overclocked.launcher.controlcenter.sans(12f, 600, OverclockedColors.TextPrimary), maxLines = 1)
        }
    }
}

/**
 * Storage card (approved mockup): pack tile, live track count,
 * mono on-device status, Repair pack + Delete all tracks
 * (two-tap confirm), then the dashed folder note.
 */
@Composable
private fun RadioStorageContent(context: android.content.Context) {
    val state by com.overclocked.launcher.data.RiftRadio.state.collectAsState()
    val ready = state as? com.overclocked.launcher.data.RiftRadio.State.Ready
    val total = com.overclocked.launcher.data.RiftRadio.manifestTracks().size
    val downloaded = ready?.downloadedIds?.size ?: 0
    val downloading = state as? com.overclocked.launcher.data.RiftRadio.State.Downloading
    val label = when {
        total == 0 -> "Radio packs · not downloaded"
        downloaded >= total -> "Radio packs · $total tracks · downloaded"
        downloaded == 1 -> "Radio packs · 1 track · downloaded"
        downloaded > 0 -> "Radio packs · $downloaded of $total tracks · downloaded"
        else -> "Radio packs · not downloaded"
    }
    val status = when {
        downloading != null -> "DOWNLOADING · ${downloading.percent}%"
        state is com.overclocked.launcher.data.RiftRadio.State.Failed -> "DOWNLOAD FAILED · REPAIR RETRIES"
        total > 0 && downloaded >= total -> "ON DEVICE · RIFT LAUNCHER/RADIO"
        downloaded > 0 -> "${total - downloaded} MISSING · REPAIR RE-DOWNLOADS THEM"
        else -> "DOWNLOADS ON FIRST USE"
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(Color(0xFF0F0C0C), RoundedCornerShape(11.dp))
                    .border(1.dp, Color(0xFF2C2121), RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center
            ) {
                com.overclocked.launcher.ui.components.RadioEqualizerGlyph(playing = false, color = Color(0xFFE5483F))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(label, style = com.overclocked.launcher.controlcenter.sans(13f, 600, OverclockedColors.TextPrimary), maxLines = 1)
                Text(status, style = com.overclocked.launcher.controlcenter.mono(9f, 600, Color(0xFF3FAE74), spacingEm = 0.02f), modifier = Modifier.padding(top = 3.dp), maxLines = 1)
            }
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xFF1E1616), RoundedCornerShape(999.dp))
                    .border(1.dp, Color(0xFF3A2A2A), RoundedCornerShape(999.dp))
                    .focusOutline()
                    .clickable { com.overclocked.launcher.data.RiftRadio.downloadMissing() }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(if (downloading != null) "Checking packs…" else "Repair packs", style = com.overclocked.launcher.controlcenter.sans(12f, 600, Color(0xFFECE4E4)))
            }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (RadioSettingsUiState.deleteAllArmed) Color(0xFFC93E35) else Color.Transparent, RoundedCornerShape(999.dp))
                    .border(1.dp, Color(0xFF6E2B26), RoundedCornerShape(999.dp))
                    .alpha(if (downloaded == 0) 0.55f else 1f)
                    .focusOutline()
                    .clickable(enabled = downloaded > 0) {
                        if (RadioSettingsUiState.deleteAllArmed) {
                            com.overclocked.launcher.data.RiftRadio.deleteAllDownloads()
                            RadioSettingsUiState.deleteAllArmed = false
                        } else {
                            RadioSettingsUiState.deleteAllArmed = true
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    if (RadioSettingsUiState.deleteAllArmed) "Tap again to delete" else "Delete all tracks",
                    style = com.overclocked.launcher.controlcenter.sans(12f, 600, if (RadioSettingsUiState.deleteAllArmed) Color.White else Color(0xFFFF6A5E))
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        // Folder note (dashed border, approved mockup).
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF121010), RoundedCornerShape(14.dp))
                .drawBehind {
                    drawRoundRect(
                        color = Color(0xFF332626),
                        cornerRadius = CornerRadius(14.dp.toPx()),
                        style = Stroke(
                            width = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                        )
                    )
                }
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.List, contentDescription = null, tint = Color(0xFF8D8181), modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                "Tracks live in Rift Launcher/Radio, delete them anytime from your file manager too.",
                style = com.overclocked.launcher.controlcenter.sans(11.5f, 500, Color(0xFFA39898))
            )
        }
    }
}

@Composable
private fun RadioDeleteAllTrailing(context: android.content.Context) {
    val state by com.overclocked.launcher.data.RiftRadio.state.collectAsState()
    val downloaded = (state as? com.overclocked.launcher.data.RiftRadio.State.Ready)?.downloadedIds?.size ?: 0
    SettingsValueTrailing(
        when {
            downloaded == 0 -> "Nothing downloaded"
            RadioSettingsUiState.deleteAllArmed -> "Tap again to confirm"
            else -> "Delete"
        }
    )
}

@Composable
private fun SettingsPreviewPane(
    bottomClearance: Dp,
    page: SettingsPage,
    selectedEntry: SettingEntry,
    accent: Color,
    toastOverlayEnabled: Boolean,
    panelSide: com.overclocked.launcher.controlcenter.PanelSide,
    tileOpacity: Float,
    solidTiles: Boolean,
    uiScale: Float,
    accentArgb: Int,
    focusOutlineArgb: Int?,
    focusOutlineStyle: FocusOutlineStyle,
    focusOutlineThickness: Float,
    quickSettingsToggles: List<String>,
    lockScreenWidgets: List<HomeWidget>
) {
    Column(
        Modifier
            .width(252.dp)
            .fillMaxHeight()
            .padding(end = 10.dp, top = 2.dp, bottom = 10.dp + bottomClearance)
            .clip(RoundedCornerShape(18.dp))
            .background(OverclockedColors.Card.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            .border(1.dp, SettingsHairline, RoundedCornerShape(18.dp))
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("LIVE PREVIEW", style = com.overclocked.launcher.controlcenter.sans(10f, 800, SettingsFaint))
        SettingsPreviewStage(
            page, selectedEntry, accent, toastOverlayEnabled, panelSide,
            tileOpacity, solidTiles, uiScale, accentArgb, focusOutlineArgb,
            focusOutlineStyle, focusOutlineThickness, quickSettingsToggles, lockScreenWidgets
        )
        Text(selectedEntry.name, style = com.overclocked.launcher.controlcenter.sans(15f, 800, OverclockedColors.TextPrimary))
        Text(
            when (selectedEntry.id) {
                "quick_settings_toggles" -> "The home widget as it will look, brightness on top, then the ${quickSettingsToggles.size} toggles you picked."
                "focus_outline" -> "The focused tile with your ring, ${(focusOutlineArgb?.let { "#%06X".format(it and 0xFFFFFF) } ?: "follows accent").lowercase()} · ${focusOutlineStyle.label.lowercase()}, thickness ${focusOutlineThickness.roundToInt()}."
                "ui_size" -> "Tiles, labels, and dock at ${uiDisplayPercent(uiScale)}%, the preview scales as you move it."
                "lock_screen_widgets" -> "The lock screen as it will wake up, flip a switch and watch it change."
                else -> selectedEntry.description.ifEmpty { "Part of ${settingsPageTitle(page)}." }
            },
            style = com.overclocked.launcher.controlcenter.sans(12f, 500, OverclockedColors.TextMuted)
        )
        Text(
            "Tap another row to preview it. This pane shows on Appearance & Overlays only.",
            style = com.overclocked.launcher.controlcenter.sans(11f, 500, SettingsFaint)
        )
    }
}

@Composable
private fun SettingsPreviewStage(
    page: SettingsPage,
    entry: SettingEntry,
    accent: Color,
    toastOverlayEnabled: Boolean,
    panelSide: com.overclocked.launcher.controlcenter.PanelSide,
    tileOpacity: Float,
    solidTiles: Boolean,
    uiScale: Float,
    accentArgb: Int,
    focusOutlineArgb: Int?,
    focusOutlineStyle: FocusOutlineStyle,
    focusOutlineThickness: Float,
    quickSettingsToggles: List<String>,
    lockScreenWidgets: List<HomeWidget>
) {
    val stageKind = when {
        entry.id == "quick_settings_toggles" || entry.id == "focus_outline" ||
            entry.id == "ui_size" || entry.id == "lock_screen_widgets" -> "redo"
        page == SettingsPage.APPEARANCE -> "home"
        entry.id == "toasts_over_apps" || entry.id == "display_over_apps" -> "toast"
        entry.id == "lock_screen" || entry.id == "lock_screen_widgets" || entry.id == "fingerprint_unlock" || entry.id == "notification_access" -> "lock"
        else -> "panel"
    }
    val lockNow = remember { java.util.Calendar.getInstance() }
    val lockTime = java.text.SimpleDateFormat("h:mm", java.util.Locale.getDefault()).format(lockNow.time)
    val lockDay = java.text.SimpleDateFormat("EEEE", java.util.Locale.getDefault()).format(lockNow.time)
    Box(
        Modifier
            .fillMaxWidth()
            .height(158.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF2B2140), Color(0xFF17203A), Color(0xFF0E2A2C))))
    ) {
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-18).dp, y = 14.dp)
                .size(44.dp)
                .background(Brush.radialGradient(listOf(Color(0xFFF2C14E), Color(0xFFE05C5C))), CircleShape)
        )
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(34.dp).background(Color(0xFF101820)))
        when (stageKind) {
            "redo" -> RedoPreviewStageContent(
                entryId = entry.id,
                accent = accent,
                uiScale = uiScale,
                accentArgb = accentArgb,
                focusOutlineArgb = focusOutlineArgb,
                focusOutlineStyle = focusOutlineStyle,
                focusOutlineThickness = focusOutlineThickness,
                quickSettingsToggles = quickSettingsToggles,
                lockScreenWidgets = lockScreenWidgets
            )
            "toast" -> {
                if (toastOverlayEnabled) {
                    Row(
                        Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 14.dp)
                            .fillMaxWidth(0.86f)
                            .clip(RoundedCornerShape(13.dp))
                            .background(Color(0xF0121116), RoundedCornerShape(13.dp))
                            .border(1.5.dp, accent, RoundedCornerShape(13.dp))
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(30.dp).background(accent, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Star, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                        }
                        Spacer(Modifier.width(9.dp))
                        Column {
                            Text("MILESTONE", style = com.overclocked.launcher.controlcenter.mono(8.5f, 700, accent))
                            Text("First launch, over the game, not after it", style = com.overclocked.launcher.controlcenter.sans(11f, 700, OverclockedColors.TextPrimary))
                        }
                    }
                } else {
                    Text(
                        "Game keeps the screen, toast waits in Rift",
                        style = com.overclocked.launcher.controlcenter.sans(10.5f, 700, OverclockedColors.TextPrimary),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 14.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xF0121116), RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            "panel" -> {
                Column(
                    Modifier
                        .align(if (panelSide == com.overclocked.launcher.controlcenter.PanelSide.LEFT) Alignment.CenterStart else Alignment.CenterEnd)
                        .fillMaxWidth(0.46f)
                        .fillMaxHeight()
                        .background(Color(0xF518171E))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("FPS", "CPU", "GPU", "RAM").chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { label ->
                                Box(Modifier.size(44.dp).background(OverclockedColors.CardElevated, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                                    Text(label, style = com.overclocked.launcher.controlcenter.mono(8.5f, 700, OverclockedColors.TextMuted))
                                }
                            }
                        }
                    }
                    repeat(2) {
                        Box(Modifier.fillMaxWidth().height(7.dp).background(SettingsElevated2, RoundedCornerShape(99.dp))) {
                            Box(Modifier.fillMaxWidth(0.65f).height(7.dp).background(accent, RoundedCornerShape(99.dp)))
                        }
                    }
                }
            }
            "lock" -> {
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(lockTime, style = com.overclocked.launcher.controlcenter.sans(30f, 800, Color.White))
                    Text("$lockDay · lock screen widgets", style = com.overclocked.launcher.controlcenter.sans(11f, 600, OverclockedColors.TextMuted))
                }
            }
            else -> {
                Column(Modifier.align(Alignment.Center).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(2) { r ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            repeat(3) { c ->
                                Box(
                                    Modifier
                                        .size(58.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            com.overclocked.launcher.ui.theme.GlassTile.copy(
                                                alpha = if (solidTiles) 1f
                                                else com.overclocked.launcher.ui.theme.GlassTile.alpha * tileOpacity
                                            ),
                                            RoundedCornerShape(12.dp)
                                        )
                                        .then(if (r == 0 && c == 0) Modifier.border(2.dp, accent, RoundedCornerShape(12.dp)) else Modifier)
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(4) { i ->
                            Box(Modifier.size(18.dp).background(if (i == 0) accent else SettingsElevated2, CircleShape))
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun SettingsEntryContent(
    entry: SettingEntry,
    inSearch: Boolean,
    selectedEntryId: String,
    flashEntryId: String?,
    onSelectEntry: (String) -> Unit,
    onJump: (SettingEntry) -> Unit,
    onRowPositioned: (String, Float) -> Unit,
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
    onDockOpacityChanged: (Float) -> Unit,
    tileOpacity: Float,
    onTileOpacityChanged: (Float) -> Unit,
    solidTiles: Boolean,
    onSolidTilesChanged: (Boolean) -> Unit,
    reduceEffects: Boolean,
    onReduceEffectsChanged: (Boolean) -> Unit,
    quickSettingsToggles: List<String>,
    gamesWidgetStyle: com.overclocked.launcher.data.GamesWidgetStyle,
    onGamesWidgetStyleChanged: (com.overclocked.launcher.data.GamesWidgetStyle) -> Unit,
    backgroundValue: String,
    onProfileDialogOpenChange: (Boolean) -> Unit,
    onUiScaleChanged: (Float) -> Unit,
    uiSizeExpanded: Boolean,
    onUiSizeExpandedChange: (Boolean) -> Unit,
    onAccentCustomDialogOpenChange: (Boolean) -> Unit,
    onBackgroundDialogOpenChange: (Boolean) -> Unit,
    onFocusOutlineColorChanged: (Int?) -> Unit,
    onFocusOutlineStyleChanged: (FocusOutlineStyle) -> Unit,
    focusOutlineThickness: Float,
    onFocusOutlineThicknessChanged: (Float) -> Unit,
    focusOutlineExpanded: Boolean,
    onFocusOutlineExpandedChange: (Boolean) -> Unit,
    onQuickSettingsTogglesChanged: (List<String>) -> Unit,
    quickTogglesExpanded: Boolean,
    onQuickTogglesExpandedChange: (Boolean) -> Unit,
    menuBarExpanded: Boolean,
    onMenuBarExpandedChange: (Boolean) -> Unit,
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
    onOpenGamesApps: () -> Unit,
    gamesAppsRowFocus: FocusRequester,
    onSetAppGame: (String, Boolean?) -> Unit,
    platformsRowFocus: FocusRequester,
    onRestorePlatformsFocusChange: (Boolean) -> Unit,
    steamGridDbKey: String,
    keyValid: Boolean?,
    metadataCreds: MetadataCredentials,
    metadataScrapeStatus: String?,
    metadataScraping: Boolean,
    onScrapeAllMetadata: () -> Unit,
    onOpenArtwork: () -> Unit,
    onApiKeyDialogOpenChange: (Boolean) -> Unit,
    onMetadataDialogSourceChange: (String?) -> Unit,
    metadataSourcesExpanded: Boolean,
    onMetadataSourcesExpandedChange: (Boolean) -> Unit,
    repository: LauncherRepository?,
    updateAutoDownload: Boolean,
    onUpdateAutoDownloadConsumed: () -> Unit,
    onUpdateAvailable: (tag: String, versionCode: Int?) -> Unit,
    raScope: kotlinx.coroutines.CoroutineScope,
    context: android.content.Context,
    emulatorsExpanded: Boolean,
    onEmulatorsExpandedChange: (Boolean) -> Unit,
    driversExpanded: Boolean,
    onDriversExpandedChange: (Boolean) -> Unit,
    toastOverlayEnabled: Boolean,
    onToastOverlayChanged: (Boolean) -> Unit,
    lockScreenEnabled: Boolean,
    onLockScreenChanged: (Boolean) -> Unit,
    lockScreenWidgets: List<HomeWidget>,
    overlayGranted: Boolean,
    notificationAccessGranted: Boolean,
    onOpenOverlaySettings: () -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    onLockScreenWidgetsChanged: (List<HomeWidget>) -> Unit,
    lockWidgetsExpanded: Boolean,
    onLockWidgetsExpandedChange: (Boolean) -> Unit,
    fingerprintAccessGranted: Boolean,
    ccCfg: com.overclocked.launcher.controlcenter.CcConfig,
    ccPerms: CcPerms,
    ccActions: CcPanelActions,
    panelAppearanceExpanded: Boolean,
    onPanelAppearanceExpandedChange: (Boolean) -> Unit,
    steamId64: String,
    steamDisplayName: String,
    raUsername: String?,
    discordConnected: Boolean,
    discordResetArmed: Boolean,
    onDiscordResetArmedChange: (Boolean) -> Unit,
    onSteamSignInDialogOpenChange: (Boolean) -> Unit,
    onRaSignInDialogOpenChange: (Boolean) -> Unit,
    discordExpanded: Boolean,
    onDiscordExpandedChange: (Boolean) -> Unit,
    controllerType: ControllerType,
    onControllerTypeSelected: (ControllerType) -> Unit,
    showControllerHints: Boolean,
    onShowControllerHintsChanged: (Boolean) -> Unit,
    dataFolderUri: String?,
    onOpenSetup: () -> Unit,
    dataFolderPicker: androidx.activity.compose.ManagedActivityResultLauncher<android.net.Uri?, android.net.Uri?>,
    aboutExpanded: Boolean,
    onAboutExpandedChange: (Boolean) -> Unit,
    versionName: String,
    onSwitch2DefaultEmulatorSelected: (String) -> Unit = {},
    onSwitchBothDefaultEmulatorSelected: (String) -> Unit = {},
    onSwitchBothDefaultEmulatorCleared: () -> Unit = {},
) {
    val selected = selectedEntryId == entry.id
    val flash = flashEntryId == entry.id
    val child = entry.parentFoldId != null
    @Composable
    fun row(onClick: (() -> Unit)? = null, enabled: Boolean = true, entryOverride: SettingEntry = entry, trailing: @Composable RowScope.() -> Unit) {
        SettingsRowShell(
            entry = entryOverride,
            selected = selected,
            flash = flash,
            child = child,
            enabled = enabled,
            onSelectEntry = onSelectEntry,
            onRowPositioned = onRowPositioned,
            onClick = if (inSearch && onClick != null) ({ onJump(entry) }) else onClick,
            trailing = trailing
        )
    }
    val radioEnabledForRows by com.overclocked.launcher.data.RiftRadio.enabledFlow(context).collectAsState(initial = false)
    val toastSoundEnabledForRows by com.overclocked.launcher.data.ToastSound.enabledFlow(context).collectAsState(initial = true)
    when (entry.id) {
        "profile_name" -> row({ onProfileDialogOpenChange(true) }) { SettingsValueTrailing(userName.ifBlank { "Not set" }) }
        "home_background" -> row({ onBackgroundDialogOpenChange(true) }) { SettingsValueTrailing(backgroundValue) }
        "accent_color" -> row { SettingsSwatches(accentArgb, onAccentChanged) { onAccentCustomDialogOpenChange(true) } }
        "focus_outline" -> {
            if (hostedSettingsSkin() == HostedSettingsSkin.None && !inSearch) {
                row({ onFocusOutlineExpandedChange(!focusOutlineExpanded) }) {
                    SettingsSegmented(
                        listOf("Full outline", "Corners only", "Partial", "Underline"),
                        when (focusOutlineStyle) {
                            FocusOutlineStyle.CORNERS -> "Corners only"
                            FocusOutlineStyle.PARTIAL -> "Partial"
                            FocusOutlineStyle.UNDERLINE -> "Underline"
                            else -> "Full outline"
                        },
                    ) { label ->
                        onFocusOutlineStyleChanged(
                            when (label) {
                                "Corners only" -> FocusOutlineStyle.CORNERS
                                "Partial" -> FocusOutlineStyle.PARTIAL
                                "Underline" -> FocusOutlineStyle.UNDERLINE
                                else -> FocusOutlineStyle.FULL
                            },
                        )
                    }
                }
            } else {
                row({ if (inSearch) onJump(entry) else onFocusOutlineExpandedChange(!focusOutlineExpanded) }) { SettingsFoldTrailing(focusOutlineExpanded, (focusOutlineArgb?.let { "#%06X".format(it and 0xFFFFFF) } ?: "Follows accent") + " · ${focusOutlineStyle.label}") }
            }
            if (!inSearch && focusOutlineExpanded) {
                FocusOutlineFold(accentArgb, focusOutlineArgb, onFocusOutlineColorChanged, focusOutlineStyle, onFocusOutlineStyleChanged, focusOutlineThickness, onFocusOutlineThicknessChanged)
            }
        }
        "home_layout" -> row { SettingsSegmented(listOf("Pages", "Down", "Right"), when (homeLayoutMode) { HomeLayoutMode.PAGES -> "Pages"; HomeLayoutMode.SCROLL_DOWN -> "Down"; HomeLayoutMode.SCROLL_RIGHT -> "Right" }) { label -> onHomeLayoutModeSelected(when (label) { "Down" -> HomeLayoutMode.SCROLL_DOWN; "Right" -> HomeLayoutMode.SCROLL_RIGHT; else -> HomeLayoutMode.PAGES }) } }
        "ui_size" -> {
            if (hostedSettingsSkin() == HostedSettingsSkin.None && !inSearch) {
                row({ onUiSizeExpandedChange(!uiSizeExpanded) }) {
                    SettingsSlider(
                        uiDisplayPercent(uiScale).toFloat(),
                        com.overclocked.launcher.data.UI_SIZE_FINE_MIN_PERCENT.toFloat(),
                        com.overclocked.launcher.data.UI_SIZE_FINE_MAX_PERCENT.toFloat(),
                        1f,
                        readout = { "${it.roundToInt()}%" },
                    ) { percent -> onUiScaleChanged(com.overclocked.launcher.data.uiScaleForDisplayPercent(percent.roundToInt())) }
                }
            } else {
                row({ if (inSearch) onJump(entry) else onUiSizeExpandedChange(!uiSizeExpanded) }) { SettingsFoldTrailing(uiSizeExpanded, "${uiDisplayPercent(uiScale)}%") }
            }
            if (!inSearch && uiSizeExpanded) {
                UiSizeFold(uiScale, onUiScaleChanged)
            }
        }
        "tile_transparency" -> row { SettingsSlider(tileOpacity, 0f, 1f, 0.05f, enabled = !solidTiles, onValueChange = onTileOpacityChanged) }
        "solid_tiles" -> row { SettingsToggle(solidTiles, onSolidTilesChanged) }
        "reduce_effects" -> row { SettingsToggle(reduceEffects, onReduceEffectsChanged) }
        "quick_settings_toggles" -> {
            row({ if (inSearch) onJump(entry) else onQuickTogglesExpandedChange(!quickTogglesExpanded) }) { SettingsFoldTrailing(quickTogglesExpanded, "${quickSettingsToggles.size} of ${QuickSettingsToggleDefaults.ALL.size} shown") }
            if (!inSearch && quickTogglesExpanded) {
                QuickSettingsFold(quickSettingsToggles, onQuickSettingsTogglesChanged)
            }
        }
        "menu_bar" -> {
            row({ if (inSearch) onJump(entry) else onMenuBarExpandedChange(!menuBarExpanded) }) { SettingsFoldTrailing(menuBarExpanded) }
            if (!inSearch && menuBarExpanded) {
                SettingsFoldChildren(
                    if (com.overclocked.launcher.ui.components.usesRiftNavDock()) {
                        listOf("menu_bar_size", "menu_bar_position", "menu_bar_auto_hide", "menu_bar_labels")
                    } else {
                        listOf("menu_bar_size", "menu_bar_position", "menu_bar_auto_hide", "menu_bar_labels", "dock_transparency")
                    }
                ) { childId ->
                    SettingsEntryContent(
                        entry = settingEntry(childId), inSearch = false, selectedEntryId = selectedEntryId, flashEntryId = flashEntryId,
                        onSelectEntry = onSelectEntry, onJump = onJump, onRowPositioned = onRowPositioned,
                        userName = userName, uiScale = uiScale,
                        accentArgb = accentArgb, onAccentChanged = onAccentChanged, dockSize = dockSize, onDockSizeSelected = onDockSizeSelected,
                        dockPosition = dockPosition, onDockPositionSelected = onDockPositionSelected, homeLayoutMode = homeLayoutMode,
                        onHomeLayoutModeSelected = onHomeLayoutModeSelected, dockShowLabels = dockShowLabels, onDockShowLabelsChanged = onDockShowLabelsChanged,
                        batteryDisplay = batteryDisplay, onBatteryDisplaySelected = onBatteryDisplaySelected, dockAutoHide = dockAutoHide,
                        onDockAutoHideSelected = onDockAutoHideSelected, clock24Hour = clock24Hour, onClock24HourChanged = onClock24HourChanged,
                        gridColumns = gridColumns, onGridColumnsSelected = onGridColumnsSelected, consoleLabelPosition = consoleLabelPosition,
                        onConsoleLabelPositionSelected = onConsoleLabelPositionSelected, showGameCounts = showGameCounts, onShowGameCountsChanged = onShowGameCountsChanged,
                        focusOutlineArgb = focusOutlineArgb, focusOutlineStyle = focusOutlineStyle, dockOpacity = dockOpacity, onDockOpacityChanged = onDockOpacityChanged,
                        tileOpacity = tileOpacity, onTileOpacityChanged = onTileOpacityChanged, solidTiles = solidTiles, onSolidTilesChanged = onSolidTilesChanged, reduceEffects = reduceEffects, onReduceEffectsChanged = onReduceEffectsChanged,
                        quickSettingsToggles = quickSettingsToggles, gamesWidgetStyle = gamesWidgetStyle, onGamesWidgetStyleChanged = onGamesWidgetStyleChanged,
                        backgroundValue = backgroundValue, onProfileDialogOpenChange = onProfileDialogOpenChange, onUiScaleChanged = onUiScaleChanged, uiSizeExpanded = uiSizeExpanded, onUiSizeExpandedChange = onUiSizeExpandedChange,
                        onAccentCustomDialogOpenChange = onAccentCustomDialogOpenChange, onBackgroundDialogOpenChange = onBackgroundDialogOpenChange,
                        onFocusOutlineColorChanged = onFocusOutlineColorChanged, onFocusOutlineStyleChanged = onFocusOutlineStyleChanged, focusOutlineThickness = focusOutlineThickness, onFocusOutlineThicknessChanged = onFocusOutlineThicknessChanged, focusOutlineExpanded = focusOutlineExpanded, onFocusOutlineExpandedChange = onFocusOutlineExpandedChange, onQuickSettingsTogglesChanged = onQuickSettingsTogglesChanged, quickTogglesExpanded = quickTogglesExpanded, onQuickTogglesExpandedChange = onQuickTogglesExpandedChange,
                        menuBarExpanded = menuBarExpanded, onMenuBarExpandedChange = onMenuBarExpandedChange,
                        consoleDefaultEmulators = consoleDefaultEmulators, onConsoleDefaultEmulatorSelected = onConsoleDefaultEmulatorSelected, onSwitch2DefaultEmulatorSelected = onSwitch2DefaultEmulatorSelected, onSwitchBothDefaultEmulatorSelected = onSwitchBothDefaultEmulatorSelected, onSwitchBothDefaultEmulatorCleared = onSwitchBothDefaultEmulatorCleared,
                        consoleDriveModes = consoleDriveModes, onConsoleDriveModeSelected = onConsoleDriveModeSelected, consoleArtwork = consoleArtwork,
                        onChangeConsoleArtwork = onChangeConsoleArtwork, onScrapeConsoleArtwork = onScrapeConsoleArtwork, onRemoveConsoleArtwork = onRemoveConsoleArtwork,
                        installedApps = installedApps, appGameOverrides = appGameOverrides, onOpenPlatforms = onOpenPlatforms, romFolders = romFolders,
                        parentRomFolder = parentRomFolder, parentMatchedSystems = parentMatchedSystems, games = games, onPickFolder = onPickFolder,
                        onUnlinkFolder = onUnlinkFolder, onPickParentFolder = onPickParentFolder, onUnlinkParentFolder = onUnlinkParentFolder,
                        droidDeckFolder = droidDeckFolder, droidDeckGameCount = droidDeckGameCount, onPickDroidDeckFolder = onPickDroidDeckFolder,
                        onRescan = onRescan, scanning = scanning, accent = accent, showPerConsoleLinking = showPerConsoleLinking,
                        onShowPerConsoleLinkingChange = onShowPerConsoleLinkingChange, romFoldersExpanded = romFoldersExpanded,
                        onRomFoldersExpandedChange = onRomFoldersExpandedChange, perConsoleExpanded = perConsoleExpanded,
                        onPerConsoleExpandedChange = onPerConsoleExpandedChange, onOpenGamesApps = onOpenGamesApps, gamesAppsRowFocus = gamesAppsRowFocus, onSetAppGame = onSetAppGame,
                        platformsRowFocus = platformsRowFocus, onRestorePlatformsFocusChange = onRestorePlatformsFocusChange,
                        steamGridDbKey = steamGridDbKey, keyValid = keyValid, metadataCreds = metadataCreds, metadataScrapeStatus = metadataScrapeStatus,
                        metadataScraping = metadataScraping, onScrapeAllMetadata = onScrapeAllMetadata, onOpenArtwork = onOpenArtwork,
                        onApiKeyDialogOpenChange = onApiKeyDialogOpenChange, onMetadataDialogSourceChange = onMetadataDialogSourceChange,
                        metadataSourcesExpanded = metadataSourcesExpanded, onMetadataSourcesExpandedChange = onMetadataSourcesExpandedChange,
                        repository = repository, updateAutoDownload = updateAutoDownload, onUpdateAutoDownloadConsumed = onUpdateAutoDownloadConsumed,
                        onUpdateAvailable = onUpdateAvailable, raScope = raScope, context = context, emulatorsExpanded = emulatorsExpanded,
                        onEmulatorsExpandedChange = onEmulatorsExpandedChange, driversExpanded = driversExpanded, onDriversExpandedChange = onDriversExpandedChange,
                        toastOverlayEnabled = toastOverlayEnabled, onToastOverlayChanged = onToastOverlayChanged, lockScreenEnabled = lockScreenEnabled,
                        onLockScreenChanged = onLockScreenChanged, lockScreenWidgets = lockScreenWidgets, overlayGranted = overlayGranted,
                        notificationAccessGranted = notificationAccessGranted, onOpenOverlaySettings = onOpenOverlaySettings,
                        onOpenNotificationAccessSettings = onOpenNotificationAccessSettings, onLockScreenWidgetsChanged = onLockScreenWidgetsChanged, lockWidgetsExpanded = lockWidgetsExpanded, onLockWidgetsExpandedChange = onLockWidgetsExpandedChange,
                        fingerprintAccessGranted = fingerprintAccessGranted, ccCfg = ccCfg, ccPerms = ccPerms, ccActions = ccActions,
                        panelAppearanceExpanded = panelAppearanceExpanded, onPanelAppearanceExpandedChange = onPanelAppearanceExpandedChange,
                        steamId64 = steamId64, steamDisplayName = steamDisplayName, raUsername = raUsername, discordConnected = discordConnected,
                        discordResetArmed = discordResetArmed, onDiscordResetArmedChange = onDiscordResetArmedChange,
                        onSteamSignInDialogOpenChange = onSteamSignInDialogOpenChange, onRaSignInDialogOpenChange = onRaSignInDialogOpenChange,
                        discordExpanded = discordExpanded, onDiscordExpandedChange = onDiscordExpandedChange, controllerType = controllerType,
                        onControllerTypeSelected = onControllerTypeSelected, showControllerHints = showControllerHints,
                        onShowControllerHintsChanged = onShowControllerHintsChanged, dataFolderUri = dataFolderUri, onOpenSetup = onOpenSetup,
                        dataFolderPicker = dataFolderPicker, aboutExpanded = aboutExpanded, onAboutExpandedChange = onAboutExpandedChange, versionName = versionName
                    )
                }
            }
        }
        "menu_bar_size" -> row { SettingsSegmented(listOf("Small", "Standard", "Large"), when (dockSize) { DockSize.COMPACT -> "Small"; DockSize.STANDARD -> "Standard"; DockSize.LARGE -> "Large" }) { label -> onDockSizeSelected(when (label) { "Small" -> DockSize.COMPACT; "Large" -> DockSize.LARGE; else -> DockSize.STANDARD }) } }
        "menu_bar_position" -> row { SettingsSegmented(DockPosition.entries.map { it.label }, dockPosition.label) { label -> DockPosition.entries.firstOrNull { it.label == label }?.let(onDockPositionSelected) } }
        "menu_bar_auto_hide" -> row { SettingsDropdown(dockAutoHide.label, DockAutoHide.entries.map { it.label }) { label -> DockAutoHide.entries.firstOrNull { it.label == label }?.let(onDockAutoHideSelected) } }
        "menu_bar_labels" -> row { SettingsToggle(dockShowLabels, onDockShowLabelsChanged) }
        "dock_transparency" -> row { SettingsSlider(dockOpacity, 0.25f, 1f, 0.05f, onValueChange = onDockOpacityChanged) }
        "custom_icon_pack", "custom_icon_community", "custom_sound_pack", "custom_call_sound", "custom_fonts", "custom_colors", "custom_glyphs", "custom_animation" -> {
            val expanded = LocalCustomizationFoldExpanded.current(entry.id)
            val toggleFold = LocalCustomizationFoldToggle.current
            row({ if (inSearch) onJump(entry) else toggleFold(entry.id) }) { SettingsFoldTrailing(expanded) }
            if (!inSearch && expanded) CustomizationFold(entry.id)
        }
        "custom_library_view" -> {
            val repo = remember { com.overclocked.launcher.data.LauncherRepository(context.applicationContext) }
            val mode by repo.libraryViewMode.collectAsState(initial = com.overclocked.launcher.data.GamesViewMode.GRID)
            val scope = rememberCoroutineScope()
            val expanded = LocalCustomizationFoldExpanded.current(entry.id)
            val toggleFold = LocalCustomizationFoldToggle.current
            row({ if (inSearch) onJump(entry) else toggleFold(entry.id) }) {
                SettingsFoldTrailing(expanded, when (mode) {
                    com.overclocked.launcher.data.GamesViewMode.LIST -> "List"
                    com.overclocked.launcher.data.GamesViewMode.COVER_FLOW -> "Carousel"
                    else -> "Grid"
                })
            }
            if (!inSearch && expanded) LibraryViewChoices(mode) { next -> scope.launch { repo.setLibraryViewMode(next) } }
        }
        "games_grid" -> row { SettingsDropdown("$gridColumns across", (3..8).map { "$it across" }) { label -> label.removeSuffix(" across").toIntOrNull()?.let(onGridColumnsSelected) } }
        "game_counts" -> row { SettingsToggle(showGameCounts, onShowGameCountsChanged) }
        "console_tile_labels" -> row { SettingsSegmented(listOf("Below", "On tile"), if (consoleLabelPosition == ConsoleLabelPosition.UNDERNEATH) "Below" else "On tile") { label -> onConsoleLabelPositionSelected(if (label == "Below") ConsoleLabelPosition.UNDERNEATH else ConsoleLabelPosition.CORNER) } }
        "games_widget" -> row { SettingsDropdown(gamesWidgetStyle.label, com.overclocked.launcher.data.GamesWidgetStyle.entries.map { it.label }) { label -> com.overclocked.launcher.data.GamesWidgetStyle.entries.firstOrNull { it.label == label }?.let(onGamesWidgetStyleChanged) } }
        "clock_format" -> row { SettingsSegmented(listOf("12-hour", "24-hour"), if (clock24Hour) "24-hour" else "12-hour") { label -> onClock24HourChanged(label == "24-hour") } }
        "battery_display" -> row { SettingsSegmented(listOf("Percent", "Icon + %", "Icon", "Inside"), when (batteryDisplay) { BatteryDisplayMode.PERCENT_ONLY -> "Percent"; BatteryDisplayMode.ICON_AND_PERCENT -> "Icon + %"; BatteryDisplayMode.ICON_ONLY -> "Icon"; BatteryDisplayMode.INSIDE_PERCENT -> "Inside" }) { label -> onBatteryDisplaySelected(when (label) { "Percent" -> BatteryDisplayMode.PERCENT_ONLY; "Icon" -> BatteryDisplayMode.ICON_ONLY; "Inside" -> BatteryDisplayMode.INSIDE_PERCENT; else -> BatteryDisplayMode.ICON_AND_PERCENT }) } }
        "battery_level_colors" -> {
            val levelColors by com.overclocked.launcher.data.StatusBarChrome.levelColors.collectAsState()
            androidx.compose.runtime.LaunchedEffect(Unit) { com.overclocked.launcher.data.StatusBarChrome.init(context) }
            row { SettingsToggle(levelColors) { on -> com.overclocked.launcher.data.StatusBarChrome.setLevelColors(context, on) } }
        }
        "rom_folders" -> {
            row({ if (inSearch) onJump(entry) else onRomFoldersExpandedChange(!romFoldersExpanded) }) { SettingsFoldTrailing(romFoldersExpanded, if (parentRomFolder != null) "${parentMatchedSystems.size} systems detected" else if (romFolders.isEmpty()) "None linked" else "${romFolders.size} linked") }
            if (!inSearch && romFoldersExpanded) {
                Column(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.22f)).padding(start = 34.dp, end = 14.dp, top = 8.dp, bottom = 12.dp)) {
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

                }
            }
        }
        "droiddeck_folder" -> row(onPickDroidDeckFolder) { SettingsValueTrailing(if (droidDeckFolder == null) "Pick folder" else "$droidDeckGameCount games") }
        "platforms" -> Box(Modifier.focusRequester(platformsRowFocus)) { SettingsRowShell(entry, selected, flash, child, true, onSelectEntry, onRowPositioned, { if (inSearch) onJump(entry) else { onRestorePlatformsFocusChange(true); onOpenPlatforms() } }) { SettingsValueTrailing(if (romFolders.isEmpty()) "Manage platforms" else "${romFolders.size} linked") } }
        "per_console" -> {
            row({ if (inSearch) onJump(entry) else { onRestorePlatformsFocusChange(true); onOpenPlatforms() } }) { SettingsValueTrailing("${GameSystem.shelfSystems.size} consoles") }
            if (!inSearch && perConsoleExpanded) {
                Column(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.22f)).padding(start = 34.dp, end = 14.dp, top = 8.dp, bottom = 12.dp)) {
    if (perConsoleExpanded) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "Default emulator, drive mode, and artwork for each console's games. Tap a game to launch it with the default; a game's own remembered choices still win.",
            style = OverclockedTypography.bodyMedium,
            color = OverclockedColors.TextMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GameSystem.shelfSystems.forEach { system ->
                val installedChoices = com.overclocked.launcher.ui.components.rememberInstalledEmulatorChoices(system, installedApps)
                val currentEmulator = com.overclocked.launcher.data.DefaultEmulators.resolveSaved(
                    consoleDefaultEmulators[system.name],
                    installedChoices,
                    system.defaultEmulator,
                ) ?: system.defaultEmulator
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
                        val openDownloads = com.overclocked.launcher.ui.components.LocalOpenDownloadsForConsole.current
                        if (system == GameSystem.SWITCH) {
                            com.overclocked.launcher.ui.components.SwitchConsoleEmulatorSettings(
                                installedApps = installedApps,
                                consoleDefaults = consoleDefaultEmulators,
                                onSwitchDefault = { onConsoleDefaultEmulatorSelected(system, it) },
                                onSwitch2Default = onSwitch2DefaultEmulatorSelected,
                                onBothDefault = onSwitchBothDefaultEmulatorSelected,
                                onClearBoth = onSwitchBothDefaultEmulatorCleared,
                                onOpenDownloads = { openDownloads(system) },
                                settingsChrome = true,
                            )
                        } else {
                            Text(
                                if (system == GameSystem.PC || system == GameSystem.MAC) "Default front-end" else "Default emulator",
                                style = com.overclocked.launcher.controlcenter.sans(12f, 800, OverclockedColors.TextMuted)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            com.overclocked.launcher.ui.components.DefaultEmulatorChoiceList(
                                system = system,
                                choices = installedChoices,
                                selected = currentEmulator,
                                onSelect = { onConsoleDefaultEmulatorSelected(system, it) },
                                onOpenDownloads = { openDownloads(system) },
                                settingsChrome = true,
                            )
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
                                    .focusOutline()
                                    .clickable { onConsoleDriveModeSelected(system, null) },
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
                                        .focusOutline()
                                        .clickable { onConsoleDriveModeSelected(system, mode) },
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
            }
        }
        "games_apps" -> Box(Modifier.focusRequester(gamesAppsRowFocus)) { SettingsRowShell(entry, selected, flash, child, true, onSelectEntry, onRowPositioned, { if (inSearch) onJump(entry) else onOpenGamesApps() }) { SettingsValueTrailing("${installedApps.count { it.isGame(appGameOverrides) }} games") } }
        "artwork" -> row(onOpenArtwork) { SettingsValueTrailing("Open") }
        "scrape_all" -> row({ if (!metadataScraping) onScrapeAllMetadata() }) { SettingsValueTrailing(metadataScrapeStatus ?: if (metadataScraping) "Scraping…" else "Run") }
        "metadata_sources" -> {
            row({ if (inSearch) onJump(entry) else onMetadataSourcesExpandedChange(!metadataSourcesExpanded) }) { SettingsFoldTrailing(metadataSourcesExpanded) }
            if (!inSearch && metadataSourcesExpanded) {
                SettingsFoldChildren(listOf("screenscraper", "steamgriddb", "thegamesdb", "mobygames", "igdb", "emumovies")) { childId ->
                    SettingsEntryContent(settingEntry(childId), false, selectedEntryId, flashEntryId, onSelectEntry, onJump, onRowPositioned, userName, uiScale, accentArgb, onAccentChanged, dockSize, onDockSizeSelected, dockPosition, onDockPositionSelected, homeLayoutMode, onHomeLayoutModeSelected, dockShowLabels, onDockShowLabelsChanged, batteryDisplay, onBatteryDisplaySelected, dockAutoHide, onDockAutoHideSelected, clock24Hour, onClock24HourChanged, gridColumns, onGridColumnsSelected, consoleLabelPosition, onConsoleLabelPositionSelected, showGameCounts, onShowGameCountsChanged, focusOutlineArgb, focusOutlineStyle, dockOpacity, onDockOpacityChanged, tileOpacity, onTileOpacityChanged, solidTiles, onSolidTilesChanged, reduceEffects, onReduceEffectsChanged, quickSettingsToggles, gamesWidgetStyle, onGamesWidgetStyleChanged, backgroundValue, onProfileDialogOpenChange, onUiScaleChanged, uiSizeExpanded, onUiSizeExpandedChange, onAccentCustomDialogOpenChange, onBackgroundDialogOpenChange, onFocusOutlineColorChanged, onFocusOutlineStyleChanged, focusOutlineThickness, onFocusOutlineThicknessChanged, focusOutlineExpanded, onFocusOutlineExpandedChange, onQuickSettingsTogglesChanged, quickTogglesExpanded, onQuickTogglesExpandedChange, menuBarExpanded, onMenuBarExpandedChange, consoleDefaultEmulators, onConsoleDefaultEmulatorSelected, consoleDriveModes, onConsoleDriveModeSelected, consoleArtwork, onChangeConsoleArtwork, onScrapeConsoleArtwork, onRemoveConsoleArtwork, installedApps, appGameOverrides, onOpenPlatforms, romFolders, parentRomFolder, parentMatchedSystems, games, onPickFolder, onUnlinkFolder, onPickParentFolder, onUnlinkParentFolder, droidDeckFolder, droidDeckGameCount, onPickDroidDeckFolder, onRescan, scanning, accent, showPerConsoleLinking, onShowPerConsoleLinkingChange, romFoldersExpanded, onRomFoldersExpandedChange, perConsoleExpanded, onPerConsoleExpandedChange, onOpenGamesApps, gamesAppsRowFocus, onSetAppGame, platformsRowFocus, onRestorePlatformsFocusChange, steamGridDbKey, keyValid, metadataCreds, metadataScrapeStatus, metadataScraping, onScrapeAllMetadata, onOpenArtwork, onApiKeyDialogOpenChange, onMetadataDialogSourceChange, metadataSourcesExpanded, onMetadataSourcesExpandedChange, repository, updateAutoDownload, onUpdateAutoDownloadConsumed, onUpdateAvailable, raScope, context, emulatorsExpanded, onEmulatorsExpandedChange, driversExpanded, onDriversExpandedChange, toastOverlayEnabled, onToastOverlayChanged, lockScreenEnabled, onLockScreenChanged, lockScreenWidgets, overlayGranted, notificationAccessGranted, onOpenOverlaySettings, onOpenNotificationAccessSettings, onLockScreenWidgetsChanged, lockWidgetsExpanded, onLockWidgetsExpandedChange, fingerprintAccessGranted, ccCfg, ccPerms, ccActions, panelAppearanceExpanded, onPanelAppearanceExpandedChange, steamId64, steamDisplayName, raUsername, discordConnected, discordResetArmed, onDiscordResetArmedChange, onSteamSignInDialogOpenChange, onRaSignInDialogOpenChange, discordExpanded, onDiscordExpandedChange, controllerType, onControllerTypeSelected, showControllerHints, onShowControllerHintsChanged, dataFolderUri, onOpenSetup, dataFolderPicker, aboutExpanded, onAboutExpandedChange, versionName)
                }
            }
        }
        "screenscraper" -> row({ onMetadataDialogSourceChange("ss") }) { SettingsPill(when { metadataCreds.hasUserScreenScraper -> "Set (yours)"; metadataCreds.hasScreenScraper -> "Set (shared)"; else -> "Not set" }, warn = !metadataCreds.hasScreenScraper) }
        "steamgriddb" -> row({ onApiKeyDialogOpenChange(true) }) { SettingsPill(when { steamGridDbKey.isBlank() -> "Optional"; keyValid == true -> "✓ Verified"; keyValid == false -> "Key rejected"; else -> "Set" }, warn = steamGridDbKey.isBlank() || keyValid == false) }
        "thegamesdb" -> row({ onMetadataDialogSourceChange("tgdb") }) { SettingsPill(if (metadataCreds.hasTheGamesDb) "Set" else "Optional", warn = !metadataCreds.hasTheGamesDb) }
        "mobygames" -> row({ onMetadataDialogSourceChange("moby") }) { SettingsPill(if (metadataCreds.hasMobyGames) "Set" else "Optional", warn = !metadataCreds.hasMobyGames) }
        "igdb" -> row({ onMetadataDialogSourceChange("igdb") }) { SettingsPill(if (metadataCreds.hasIgdb) "Set" else "Optional", warn = !metadataCreds.hasIgdb) }
        "emumovies" -> row({ onMetadataDialogSourceChange("emu") }) { SettingsPill(if (metadataCreds.hasEmuMovies) "Set" else "Optional", warn = !metadataCreds.hasEmuMovies) }
        "rift_auto_update", "rift_check_now", "rift_test_update_screen" -> {
            if (repository != null) {
                com.overclocked.launcher.ui.components.UpdatesSettingsRows(
                    entryId = entry.id,
                    repository = repository,
                    autoDownload = updateAutoDownload,
                    onAutoDownloadConsumed = onUpdateAutoDownloadConsumed,
                    onUpdateAvailable = onUpdateAvailable,
                    selected = selected,
                    flash = flash,
                    onSelectEntry = onSelectEntry,
                    onRowPositioned = onRowPositioned,
                    inSearch = inSearch,
                    onJump = { onJump(entry) }
                )
            } else {
                row { SettingsValueTrailing("Unavailable") }
            }
        }
        "update_alerts", "daily_check_time", "emulators", "gpu_drivers" -> {
            DownloadsEntryContent(
                entry = entry, inSearch = inSearch, selected = selected, flash = flash,
                onSelectEntry = onSelectEntry, onJump = onJump, onRowPositioned = onRowPositioned,
                raScope = raScope, context = context,
                emulatorsExpanded = emulatorsExpanded, onEmulatorsExpandedChange = onEmulatorsExpandedChange,
                driversExpanded = driversExpanded, onDriversExpandedChange = onDriversExpandedChange
            )
        }
        "toasts_over_apps" -> row { SettingsToggle(toastOverlayEnabled, onToastOverlayChanged) }
        "toast_sound" -> row { ToastSoundEnabledTrailing(context) }
        "toast_volume" -> row(enabled = toastSoundEnabledForRows) { RadioDimmed(toastSoundEnabledForRows) { ToastSoundVolumeTrailing(context) } }
        "volume_overlay" -> {
            val volumeOverlayOn by com.overclocked.launcher.volume.VolumePrefs.enabledFlow(context).collectAsState()
            row {
                SettingsToggle(volumeOverlayOn) { on ->
                    com.overclocked.launcher.volume.VolumePrefs.setEnabled(context, on)
                    if (on && !com.overclocked.launcher.volume.VolumeAccessibilityService.isEnabled(context)) {
                        com.overclocked.launcher.volume.VolumePrefs.requestPrompt(context)
                    }
                }
            }
        }
        "toast_sound_preview" -> {
            row(
                onClick = { com.overclocked.launcher.data.ToastSound.preview(context) },
                enabled = toastSoundEnabledForRows
            ) { RadioDimmed(toastSoundEnabledForRows) { SettingsValueTrailing("Play") } }
            if (!inSearch) {
                // 0.5.8 diagnostics readout: sample load state +
                // last play() result, so a silent shink names its
                // cause here instead of being guessed at.
                val toastDiag by com.overclocked.launcher.data.ToastSound.diagnostics.collectAsState()
                Text(
                    toastDiag,
                    style = if (hostedSettingsSkin() == HostedSettingsSkin.None) settingsBody(14f, 500, SettingsMuted) else com.overclocked.launcher.controlcenter.mono(10f, 600, OverclockedColors.TextMuted),
                    modifier = Modifier.padding(start = if (hostedSettingsSkin() == HostedSettingsSkin.None) LocalSettingsMetrics.current.px(14f) else 34.dp, end = 14.dp, top = 2.dp, bottom = 8.dp)
                )
            }
        }
        "cc_in_games" -> { if (!inSearch) CcBetaNotice(ccActions); row { SettingsToggle(ccCfg.controllerShortcut && ccPerms.accessibility) { ccActions.controllerShortcut(it) } } }
        "cc_edge_handle" -> row { SettingsToggle(ccCfg.edgeHandle && ccPerms.overlay) { ccActions.edgeHandle(it) } }
        "panel_appearance" -> {
            row({ if (inSearch) onJump(entry) else onPanelAppearanceExpandedChange(!panelAppearanceExpanded) }) { SettingsFoldTrailing(panelAppearanceExpanded) }
            if (!inSearch && panelAppearanceExpanded) {
                SettingsFoldChildren(listOf("edge_handle_visibility", "panel_visibility", "panel_side", "panel_width") + if (ccPerms.isAyn) listOf("ayn_side_bar") else emptyList()) { childId ->
                    SettingsEntryContent(settingEntry(childId), false, selectedEntryId, flashEntryId, onSelectEntry, onJump, onRowPositioned, userName, uiScale, accentArgb, onAccentChanged, dockSize, onDockSizeSelected, dockPosition, onDockPositionSelected, homeLayoutMode, onHomeLayoutModeSelected, dockShowLabels, onDockShowLabelsChanged, batteryDisplay, onBatteryDisplaySelected, dockAutoHide, onDockAutoHideSelected, clock24Hour, onClock24HourChanged, gridColumns, onGridColumnsSelected, consoleLabelPosition, onConsoleLabelPositionSelected, showGameCounts, onShowGameCountsChanged, focusOutlineArgb, focusOutlineStyle, dockOpacity, onDockOpacityChanged, tileOpacity, onTileOpacityChanged, solidTiles, onSolidTilesChanged, reduceEffects, onReduceEffectsChanged, quickSettingsToggles, gamesWidgetStyle, onGamesWidgetStyleChanged, backgroundValue, onProfileDialogOpenChange, onUiScaleChanged, uiSizeExpanded, onUiSizeExpandedChange, onAccentCustomDialogOpenChange, onBackgroundDialogOpenChange, onFocusOutlineColorChanged, onFocusOutlineStyleChanged, focusOutlineThickness, onFocusOutlineThicknessChanged, focusOutlineExpanded, onFocusOutlineExpandedChange, onQuickSettingsTogglesChanged, quickTogglesExpanded, onQuickTogglesExpandedChange, menuBarExpanded, onMenuBarExpandedChange, consoleDefaultEmulators, onConsoleDefaultEmulatorSelected, consoleDriveModes, onConsoleDriveModeSelected, consoleArtwork, onChangeConsoleArtwork, onScrapeConsoleArtwork, onRemoveConsoleArtwork, installedApps, appGameOverrides, onOpenPlatforms, romFolders, parentRomFolder, parentMatchedSystems, games, onPickFolder, onUnlinkFolder, onPickParentFolder, onUnlinkParentFolder, droidDeckFolder, droidDeckGameCount, onPickDroidDeckFolder, onRescan, scanning, accent, showPerConsoleLinking, onShowPerConsoleLinkingChange, romFoldersExpanded, onRomFoldersExpandedChange, perConsoleExpanded, onPerConsoleExpandedChange, onOpenGamesApps, gamesAppsRowFocus, onSetAppGame, platformsRowFocus, onRestorePlatformsFocusChange, steamGridDbKey, keyValid, metadataCreds, metadataScrapeStatus, metadataScraping, onScrapeAllMetadata, onOpenArtwork, onApiKeyDialogOpenChange, onMetadataDialogSourceChange, metadataSourcesExpanded, onMetadataSourcesExpandedChange, repository, updateAutoDownload, onUpdateAutoDownloadConsumed, onUpdateAvailable, raScope, context, emulatorsExpanded, onEmulatorsExpandedChange, driversExpanded, onDriversExpandedChange, toastOverlayEnabled, onToastOverlayChanged, lockScreenEnabled, onLockScreenChanged, lockScreenWidgets, overlayGranted, notificationAccessGranted, onOpenOverlaySettings, onOpenNotificationAccessSettings, onLockScreenWidgetsChanged, lockWidgetsExpanded, onLockWidgetsExpandedChange, fingerprintAccessGranted, ccCfg, ccPerms, ccActions, panelAppearanceExpanded, onPanelAppearanceExpandedChange, steamId64, steamDisplayName, raUsername, discordConnected, discordResetArmed, onDiscordResetArmedChange, onSteamSignInDialogOpenChange, onRaSignInDialogOpenChange, discordExpanded, onDiscordExpandedChange, controllerType, onControllerTypeSelected, showControllerHints, onShowControllerHintsChanged, dataFolderUri, onOpenSetup, dataFolderPicker, aboutExpanded, onAboutExpandedChange, versionName)
                }
            }
        }
        "edge_handle_visibility" -> row { SettingsSlider(ccCfg.handleAlpha, 0f, 1f, 0.1f) { v -> ccActions.update { it.copy(handleAlpha = v) } } }
        "panel_visibility" -> row { SettingsSlider(ccCfg.glass, 0f, 1f, 0.1f) { v -> ccActions.update { it.copy(glass = v) } } }
        "panel_side" -> row { SettingsSegmented(listOf("Left", "Right"), if (ccCfg.panelSide == com.overclocked.launcher.controlcenter.PanelSide.LEFT) "Left" else "Right") { label -> ccActions.update { it.copy(side = if (label == "Left") com.overclocked.launcher.controlcenter.PanelSide.LEFT.name else com.overclocked.launcher.controlcenter.PanelSide.RIGHT.name) } } }
        "panel_width" -> row { SettingsSegmented(listOf("Slim", "Standard", "Wide"), when (ccCfg.panelWidth) { com.overclocked.launcher.controlcenter.PanelWidth.NARROW -> "Slim"; com.overclocked.launcher.controlcenter.PanelWidth.MEDIUM -> "Standard"; com.overclocked.launcher.controlcenter.PanelWidth.WIDE -> "Wide" }) { label -> ccActions.update { it.copy(width = when (label) { "Slim" -> com.overclocked.launcher.controlcenter.PanelWidth.NARROW.name; "Wide" -> com.overclocked.launcher.controlcenter.PanelWidth.WIDE.name; else -> com.overclocked.launcher.controlcenter.PanelWidth.MEDIUM.name }) } } }
        "ayn_side_bar" -> row { SettingsToggle(ccPerms.aynFloatingIcon != false) { ccActions.aynFloatingIcon(it) } }
        "lock_screen" -> row { SettingsToggle(lockScreenEnabled, onLockScreenChanged) }
        "lock_screen_privacy" -> {
            val privacyFlow = repository?.lockScreenPrivacy
            val privacyOn by (privacyFlow ?: kotlinx.coroutines.flow.flowOf(false)).collectAsState(initial = false)
            val privacyScope = rememberCoroutineScope()
            row({
                privacyScope.launch { repository?.setLockScreenPrivacy(!privacyOn) }
            }) { SettingsToggle(privacyOn) { enabled ->
                privacyScope.launch { repository?.setLockScreenPrivacy(enabled) }
            } }
        }
        "lock_screen_widgets" -> {
            row({ if (inSearch) onJump(entry) else onLockWidgetsExpandedChange(!lockWidgetsExpanded) }) { SettingsFoldTrailing(lockWidgetsExpanded, "${lockScreenWidgets.size + 1} shown") }
            if (!inSearch && lockWidgetsExpanded) {
                LockWidgetsFold(lockScreenWidgets, onLockScreenWidgetsChanged)
            }
        }
        "fingerprint_unlock" -> row({
            runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }) { SettingsPill(if (fingerprintAccessGranted) "Allowed" else "Allow", warn = !fingerprintAccessGranted) }
        "display_over_apps" -> row(onOpenOverlaySettings) { SettingsPill(if (overlayGranted) "Allowed" else "Allow", warn = !overlayGranted) }
        "notification_access" -> row(onOpenNotificationAccessSettings) { SettingsPill(if (notificationAccessGranted) "Allowed" else "Allow", warn = !notificationAccessGranted) }
        "modify_system_settings" -> row({ ccActions.openWriteSettings() }) { SettingsPill(if (ccPerms.writeSettings) "Allowed" else "Allow", warn = !ccPerms.writeSettings) }
        "retroachievements" -> row({ onRaSignInDialogOpenChange(true) }) { SettingsPill(raUsername?.let { "Signed in as $it" } ?: "Not signed in", warn = raUsername == null) }
        "steam_sign_in" -> row({ onSteamSignInDialogOpenChange(true) }) { SettingsPill(when { steamDisplayName.isNotBlank() -> steamDisplayName; steamId64.isNotBlank() -> "Signed in"; else -> "Not signed in" }, warn = steamId64.isBlank() && steamDisplayName.isBlank()) }
        "discord" -> {
            row({ if (inSearch) onJump(entry) else onDiscordExpandedChange(!discordExpanded) }) { SettingsFoldTrailing(discordExpanded, if (discordConnected) "Connected" else "Not connected") }
            if (!inSearch && discordExpanded) {
                SettingsFoldChildren(if (discordConnected) listOf("discord_reset") else listOf("discord_link", "discord_reset")) { childId ->
                    SettingsEntryContent(settingEntry(childId), false, selectedEntryId, flashEntryId, onSelectEntry, onJump, onRowPositioned, userName, uiScale, accentArgb, onAccentChanged, dockSize, onDockSizeSelected, dockPosition, onDockPositionSelected, homeLayoutMode, onHomeLayoutModeSelected, dockShowLabels, onDockShowLabelsChanged, batteryDisplay, onBatteryDisplaySelected, dockAutoHide, onDockAutoHideSelected, clock24Hour, onClock24HourChanged, gridColumns, onGridColumnsSelected, consoleLabelPosition, onConsoleLabelPositionSelected, showGameCounts, onShowGameCountsChanged, focusOutlineArgb, focusOutlineStyle, dockOpacity, onDockOpacityChanged, tileOpacity, onTileOpacityChanged, solidTiles, onSolidTilesChanged, reduceEffects, onReduceEffectsChanged, quickSettingsToggles, gamesWidgetStyle, onGamesWidgetStyleChanged, backgroundValue, onProfileDialogOpenChange, onUiScaleChanged, uiSizeExpanded, onUiSizeExpandedChange, onAccentCustomDialogOpenChange, onBackgroundDialogOpenChange, onFocusOutlineColorChanged, onFocusOutlineStyleChanged, focusOutlineThickness, onFocusOutlineThicknessChanged, focusOutlineExpanded, onFocusOutlineExpandedChange, onQuickSettingsTogglesChanged, quickTogglesExpanded, onQuickTogglesExpandedChange, menuBarExpanded, onMenuBarExpandedChange, consoleDefaultEmulators, onConsoleDefaultEmulatorSelected, consoleDriveModes, onConsoleDriveModeSelected, consoleArtwork, onChangeConsoleArtwork, onScrapeConsoleArtwork, onRemoveConsoleArtwork, installedApps, appGameOverrides, onOpenPlatforms, romFolders, parentRomFolder, parentMatchedSystems, games, onPickFolder, onUnlinkFolder, onPickParentFolder, onUnlinkParentFolder, droidDeckFolder, droidDeckGameCount, onPickDroidDeckFolder, onRescan, scanning, accent, showPerConsoleLinking, onShowPerConsoleLinkingChange, romFoldersExpanded, onRomFoldersExpandedChange, perConsoleExpanded, onPerConsoleExpandedChange, onOpenGamesApps, gamesAppsRowFocus, onSetAppGame, platformsRowFocus, onRestorePlatformsFocusChange, steamGridDbKey, keyValid, metadataCreds, metadataScrapeStatus, metadataScraping, onScrapeAllMetadata, onOpenArtwork, onApiKeyDialogOpenChange, onMetadataDialogSourceChange, metadataSourcesExpanded, onMetadataSourcesExpandedChange, repository, updateAutoDownload, onUpdateAutoDownloadConsumed, onUpdateAvailable, raScope, context, emulatorsExpanded, onEmulatorsExpandedChange, driversExpanded, onDriversExpandedChange, toastOverlayEnabled, onToastOverlayChanged, lockScreenEnabled, onLockScreenChanged, lockScreenWidgets, overlayGranted, notificationAccessGranted, onOpenOverlaySettings, onOpenNotificationAccessSettings, onLockScreenWidgetsChanged, lockWidgetsExpanded, onLockWidgetsExpandedChange, fingerprintAccessGranted, ccCfg, ccPerms, ccActions, panelAppearanceExpanded, onPanelAppearanceExpandedChange, steamId64, steamDisplayName, raUsername, discordConnected, discordResetArmed, onDiscordResetArmedChange, onSteamSignInDialogOpenChange, onRaSignInDialogOpenChange, discordExpanded, onDiscordExpandedChange, controllerType, onControllerTypeSelected, showControllerHints, onShowControllerHintsChanged, dataFolderUri, onOpenSetup, dataFolderPicker, aboutExpanded, onAboutExpandedChange, versionName)
                }
            }
        }
        "discord_link" -> row({ DiscordSocial.beginLink(context) }) { SettingsValueTrailing("Link") }
        "discord_reset" -> row({
            if (discordResetArmed) { DiscordSocial.resetDiscord(context); onDiscordResetArmedChange(false) } else onDiscordResetArmedChange(true)
        }) { SettingsValueTrailing(if (discordResetArmed) "Tap again to confirm" else "Reset") }
        "retroshelf" -> {
            val rs by Retroshelf.state.collectAsState()
            val retroshelfEntry = if (rs.needsRelink && !rs.linked) {
                entry.copy(description = "The saved link expired. Link this handheld again to keep syncing sessions")
            } else entry
            row({ if (inSearch) onJump(entry) else RetroshelfSettingsUiState.expanded = !RetroshelfSettingsUiState.expanded }, entryOverride = retroshelfEntry) {
                SettingsFoldTrailing(RetroshelfSettingsUiState.expanded, rs.linkedLabel())
            }
            if (!inSearch && RetroshelfSettingsUiState.expanded) {
                val children = if (rs.linked) {
                    buildList {
                        add("retroshelf_autosync")
                        add("retroshelf_last_sync")
                        if (rs.pendingCount > 0) add("retroshelf_pending")
                        add("retroshelf_sync_now")
                        add("retroshelf_unlink")
                    }
                } else {
                    listOf("retroshelf_link")
                }
                SettingsFoldChildren(children) { childId ->
                    SettingsEntryContent(settingEntry(childId), false, selectedEntryId, flashEntryId, onSelectEntry, onJump, onRowPositioned, userName, uiScale, accentArgb, onAccentChanged, dockSize, onDockSizeSelected, dockPosition, onDockPositionSelected, homeLayoutMode, onHomeLayoutModeSelected, dockShowLabels, onDockShowLabelsChanged, batteryDisplay, onBatteryDisplaySelected, dockAutoHide, onDockAutoHideSelected, clock24Hour, onClock24HourChanged, gridColumns, onGridColumnsSelected, consoleLabelPosition, onConsoleLabelPositionSelected, showGameCounts, onShowGameCountsChanged, focusOutlineArgb, focusOutlineStyle, dockOpacity, onDockOpacityChanged, tileOpacity, onTileOpacityChanged, solidTiles, onSolidTilesChanged, reduceEffects, onReduceEffectsChanged, quickSettingsToggles, gamesWidgetStyle, onGamesWidgetStyleChanged, backgroundValue, onProfileDialogOpenChange, onUiScaleChanged, uiSizeExpanded, onUiSizeExpandedChange, onAccentCustomDialogOpenChange, onBackgroundDialogOpenChange, onFocusOutlineColorChanged, onFocusOutlineStyleChanged, focusOutlineThickness, onFocusOutlineThicknessChanged, focusOutlineExpanded, onFocusOutlineExpandedChange, onQuickSettingsTogglesChanged, quickTogglesExpanded, onQuickTogglesExpandedChange, menuBarExpanded, onMenuBarExpandedChange, consoleDefaultEmulators, onConsoleDefaultEmulatorSelected, consoleDriveModes, onConsoleDriveModeSelected, consoleArtwork, onChangeConsoleArtwork, onScrapeConsoleArtwork, onRemoveConsoleArtwork, installedApps, appGameOverrides, onOpenPlatforms, romFolders, parentRomFolder, parentMatchedSystems, games, onPickFolder, onUnlinkFolder, onPickParentFolder, onUnlinkParentFolder, droidDeckFolder, droidDeckGameCount, onPickDroidDeckFolder, onRescan, scanning, accent, showPerConsoleLinking, onShowPerConsoleLinkingChange, romFoldersExpanded, onRomFoldersExpandedChange, perConsoleExpanded, onPerConsoleExpandedChange, onOpenGamesApps, gamesAppsRowFocus, onSetAppGame, platformsRowFocus, onRestorePlatformsFocusChange, steamGridDbKey, keyValid, metadataCreds, metadataScrapeStatus, metadataScraping, onScrapeAllMetadata, onOpenArtwork, onApiKeyDialogOpenChange, onMetadataDialogSourceChange, metadataSourcesExpanded, onMetadataSourcesExpandedChange, repository, updateAutoDownload, onUpdateAutoDownloadConsumed, onUpdateAvailable, raScope, context, emulatorsExpanded, onEmulatorsExpandedChange, driversExpanded, onDriversExpandedChange, toastOverlayEnabled, onToastOverlayChanged, lockScreenEnabled, onLockScreenChanged, lockScreenWidgets, overlayGranted, notificationAccessGranted, onOpenOverlaySettings, onOpenNotificationAccessSettings, onLockScreenWidgetsChanged, lockWidgetsExpanded, onLockWidgetsExpandedChange, fingerprintAccessGranted, ccCfg, ccPerms, ccActions, panelAppearanceExpanded, onPanelAppearanceExpandedChange, steamId64, steamDisplayName, raUsername, discordConnected, discordResetArmed, onDiscordResetArmedChange, onSteamSignInDialogOpenChange, onRaSignInDialogOpenChange, discordExpanded, onDiscordExpandedChange, controllerType, onControllerTypeSelected, showControllerHints, onShowControllerHintsChanged, dataFolderUri, onOpenSetup, dataFolderPicker, aboutExpanded, onAboutExpandedChange, versionName)
                }
            }
        }
        "retroshelf_link" -> row({ RetroshelfSettingsUiState.linkDialogOpen = true }) { SettingsValueTrailing("Link") }
        "retroshelf_autosync" -> {
            val rs by Retroshelf.state.collectAsState()
            row { SettingsToggle(rs.autoSync) { Retroshelf.setAutoSync(context, it) } }
        }
        "retroshelf_last_sync" -> {
            val rs by Retroshelf.state.collectAsState()
            row { SettingsPill(Retroshelf.lastSyncedLabel(rs.lastSyncMs), warn = rs.lastSyncMs <= 0L) }
        }
        "retroshelf_pending" -> {
            val rs by Retroshelf.state.collectAsState()
            row { SettingsPill("${rs.pendingCount} waiting", warn = rs.pendingCount > 0) }
        }
        "retroshelf_sync_now" -> {
            val rs by Retroshelf.state.collectAsState()
            row({ Retroshelf.requestSync(context) }) { SettingsValueTrailing(if (rs.syncing) "Syncing" else "Sync") }
        }
        "retroshelf_unlink" -> {
            val scope = rememberCoroutineScope()
            row({
                if (RetroshelfSettingsUiState.unlinkArmed) {
                    scope.launch { Retroshelf.unlink(context) }
                    RetroshelfSettingsUiState.unlinkArmed = false
                } else {
                    RetroshelfSettingsUiState.unlinkArmed = true
                }
            }) { SettingsValueTrailing(if (RetroshelfSettingsUiState.unlinkArmed) "Tap again to confirm" else "Unlink") }
        }
        "ochq" -> {
            val hq by Ochq.state.collectAsState()
            val ochqEntry = if (hq.needsRelink && !hq.linked) {
                entry.copy(description = "The saved sign-in expired. Sign in again to keep syncing your Gamer Card")
            } else entry
            row({ if (inSearch) onJump(entry) else OchqSettingsUiState.expanded = !OchqSettingsUiState.expanded }, entryOverride = ochqEntry) {
                SettingsFoldTrailing(OchqSettingsUiState.expanded, hq.linkedLabel())
            }
            if (!inSearch && OchqSettingsUiState.expanded) {
                val children = if (hq.linked) {
                    listOf("ochq_username", "ochq_device", "ochq_sync", "ochq_last_sync", "ochq_sync_now", "ochq_compat_prompts", "ochq_sign_out", "ochq_preview_invite")
                } else {
                    listOf("ochq_sign_in", "ochq_preview_invite")
                }
                SettingsFoldChildren(children) { childId ->
                    SettingsEntryContent(settingEntry(childId), false, selectedEntryId, flashEntryId, onSelectEntry, onJump, onRowPositioned, userName, uiScale, accentArgb, onAccentChanged, dockSize, onDockSizeSelected, dockPosition, onDockPositionSelected, homeLayoutMode, onHomeLayoutModeSelected, dockShowLabels, onDockShowLabelsChanged, batteryDisplay, onBatteryDisplaySelected, dockAutoHide, onDockAutoHideSelected, clock24Hour, onClock24HourChanged, gridColumns, onGridColumnsSelected, consoleLabelPosition, onConsoleLabelPositionSelected, showGameCounts, onShowGameCountsChanged, focusOutlineArgb, focusOutlineStyle, dockOpacity, onDockOpacityChanged, tileOpacity, onTileOpacityChanged, solidTiles, onSolidTilesChanged, reduceEffects, onReduceEffectsChanged, quickSettingsToggles, gamesWidgetStyle, onGamesWidgetStyleChanged, backgroundValue, onProfileDialogOpenChange, onUiScaleChanged, uiSizeExpanded, onUiSizeExpandedChange, onAccentCustomDialogOpenChange, onBackgroundDialogOpenChange, onFocusOutlineColorChanged, onFocusOutlineStyleChanged, focusOutlineThickness, onFocusOutlineThicknessChanged, focusOutlineExpanded, onFocusOutlineExpandedChange, onQuickSettingsTogglesChanged, quickTogglesExpanded, onQuickTogglesExpandedChange, menuBarExpanded, onMenuBarExpandedChange, consoleDefaultEmulators, onConsoleDefaultEmulatorSelected, consoleDriveModes, onConsoleDriveModeSelected, consoleArtwork, onChangeConsoleArtwork, onScrapeConsoleArtwork, onRemoveConsoleArtwork, installedApps, appGameOverrides, onOpenPlatforms, romFolders, parentRomFolder, parentMatchedSystems, games, onPickFolder, onUnlinkFolder, onPickParentFolder, onUnlinkParentFolder, droidDeckFolder, droidDeckGameCount, onPickDroidDeckFolder, onRescan, scanning, accent, showPerConsoleLinking, onShowPerConsoleLinkingChange, romFoldersExpanded, onRomFoldersExpandedChange, perConsoleExpanded, onPerConsoleExpandedChange, onOpenGamesApps, gamesAppsRowFocus, onSetAppGame, platformsRowFocus, onRestorePlatformsFocusChange, steamGridDbKey, keyValid, metadataCreds, metadataScrapeStatus, metadataScraping, onScrapeAllMetadata, onOpenArtwork, onApiKeyDialogOpenChange, onMetadataDialogSourceChange, metadataSourcesExpanded, onMetadataSourcesExpandedChange, repository, updateAutoDownload, onUpdateAutoDownloadConsumed, onUpdateAvailable, raScope, context, emulatorsExpanded, onEmulatorsExpandedChange, driversExpanded, onDriversExpandedChange, toastOverlayEnabled, onToastOverlayChanged, lockScreenEnabled, onLockScreenChanged, lockScreenWidgets, overlayGranted, notificationAccessGranted, onOpenOverlaySettings, onOpenNotificationAccessSettings, onLockScreenWidgetsChanged, lockWidgetsExpanded, onLockWidgetsExpandedChange, fingerprintAccessGranted, ccCfg, ccPerms, ccActions, panelAppearanceExpanded, onPanelAppearanceExpandedChange, steamId64, steamDisplayName, raUsername, discordConnected, discordResetArmed, onDiscordResetArmedChange, onSteamSignInDialogOpenChange, onRaSignInDialogOpenChange, discordExpanded, onDiscordExpandedChange, controllerType, onControllerTypeSelected, showControllerHints, onShowControllerHintsChanged, dataFolderUri, onOpenSetup, dataFolderPicker, aboutExpanded, onAboutExpandedChange, versionName)
                }
            }
        }
        "ochq_sign_in" -> row({ OchqSettingsUiState.linkDialogOpen = true }) { SettingsValueTrailing("Sign in") }
        "ochq_username" -> {
            val hq by Ochq.state.collectAsState()
            row { SettingsPill(hq.username?.takeIf { it.isNotBlank() } ?: "Signed in") }
        }
        "ochq_device" -> {
            val hq by Ochq.state.collectAsState()
            row { SettingsPill(hq.deviceName?.takeIf { it.isNotBlank() } ?: Ochq.deviceName(context)) }
        }
        "ochq_sync" -> {
            val hq by Ochq.state.collectAsState()
            row { SettingsToggle(hq.syncGamerCard) { Ochq.setSyncGamerCard(context, it) } }
        }
        "ochq_last_sync" -> {
            val hq by Ochq.state.collectAsState()
            row { SettingsPill(Ochq.lastSyncedLabel(hq.lastSyncMs), warn = hq.lastSyncMs <= 0L) }
        }
        "ochq_sync_now" -> {
            val hq by Ochq.state.collectAsState()
            row({ Ochq.requestSync(context) }) { SettingsValueTrailing(if (hq.syncing) "Syncing" else "Sync") }
        }
        "ochq_compat_prompts" -> {
            val on = com.overclocked.launcher.data.CompatReportStore.promptsEnabled(context) &&
                !com.overclocked.launcher.data.CompatReportStore.neverAsk(context)
            row {
                SettingsToggle(on) { enabled ->
                    com.overclocked.launcher.data.CompatReportStore.setPromptsEnabled(context, enabled)
                    if (enabled) com.overclocked.launcher.data.CompatReportStore.setNeverAsk(context, false)
                }
            }
        }
        "ochq_sign_out" -> {
            val scope = rememberCoroutineScope()
            row({
                if (OchqSettingsUiState.signOutArmed) {
                    scope.launch { Ochq.unlink(context) }
                    OchqSettingsUiState.signOutArmed = false
                } else {
                    OchqSettingsUiState.signOutArmed = true
                }
            }) { SettingsValueTrailing(if (OchqSettingsUiState.signOutArmed) "Tap again to confirm" else "Sign out") }
        }
        "ochq_preview_invite" -> row({
            com.overclocked.launcher.ui.components.NexusInvitePreview.requested = true
        }) { SettingsValueTrailing("Show") }
        "controller" -> row { SettingsSegmented(listOf("Xbox", "Nintendo", "PlayStation"), when (controllerType) { ControllerType.XBOX_360 -> "Xbox"; ControllerType.NINTENDO -> "Nintendo"; ControllerType.PLAYSTATION -> "PlayStation" }) { label -> onControllerTypeSelected(when (label) { "Nintendo" -> ControllerType.NINTENDO; "PlayStation" -> ControllerType.PLAYSTATION; else -> ControllerType.XBOX_360 }) } }
        "controller_hints" -> row { SettingsToggle(showControllerHints, onShowControllerHintsChanged) }
        "dual_screen" -> {
            val dualOn by com.overclocked.launcher.data.DualScreenPrefs.enabled.collectAsState()
            androidx.compose.runtime.LaunchedEffect(Unit) { com.overclocked.launcher.data.DualScreenPrefs.init(context) }
            row { SettingsToggle(dualOn) { on -> com.overclocked.launcher.data.DualScreenPrefs.set(context, on) } }
        }
        "dual_screen_status_bar" -> {
            val onBottom by com.overclocked.launcher.data.DualScreenPrefs.statusBarOnBottom.collectAsState()
            androidx.compose.runtime.LaunchedEffect(Unit) { com.overclocked.launcher.data.DualScreenPrefs.init(context) }
            row {
                SettingsSegmented(listOf("Status bar on top screen", "Status bar on bottom screen"), if (onBottom) "Status bar on bottom screen" else "Status bar on top screen") { label ->
                    com.overclocked.launcher.data.DualScreenPrefs.setStatusBarOnBottom(context, label == "Status bar on bottom screen")
                }
            }
        }
        "share_setup" -> ShareSetupRow()
        "backup_restore" -> BackupRestoreRow()
        "dual_screen_bottom" -> {
            val mode by com.overclocked.launcher.data.DualScreenPrefs.bottomMode.collectAsState()
            androidx.compose.runtime.LaunchedEffect(Unit) { com.overclocked.launcher.data.DualScreenPrefs.init(context) }
            row {
                SettingsSegmented(com.overclocked.launcher.data.DualBottomMode.entries.map { it.label }, mode.label) { label ->
                    com.overclocked.launcher.data.DualBottomMode.entries.firstOrNull { it.label == label }
                        ?.let { com.overclocked.launcher.data.DualScreenPrefs.setBottomMode(context, it) }
                }
            }
        }
        "dual_screen_director" -> {
            val dirOn by com.overclocked.launcher.data.DualScreenPrefs.director.collectAsState()
            androidx.compose.runtime.LaunchedEffect(Unit) { com.overclocked.launcher.data.DualScreenPrefs.init(context) }
            row { SettingsToggle(dirOn) { on -> com.overclocked.launcher.data.DualScreenPrefs.setDirector(context, on) } }
        }
        "dual_screen_swap" -> {
            val swapOn by com.overclocked.launcher.data.DualScreenPrefs.swapped.collectAsState()
            androidx.compose.runtime.LaunchedEffect(Unit) { com.overclocked.launcher.data.DualScreenPrefs.init(context) }
            row { SettingsToggle(swapOn) { on -> com.overclocked.launcher.data.DualScreenPrefs.setSwapped(context, on) } }
        }
        "dual_screen_preview" -> {
            val previewOn by com.overclocked.launcher.data.DualScreenPrefs.preview.collectAsState()
            androidx.compose.runtime.LaunchedEffect(Unit) { com.overclocked.launcher.data.DualScreenPrefs.init(context) }
            row { SettingsToggle(previewOn) { on -> com.overclocked.launcher.data.DualScreenPrefs.setPreview(context, on) } }
        }
        "enhanced_access" -> row { EnhancedAccessTrailing(repository, context) }
        "resume_diagnostics" -> row { ResumeDiagnosticsTrailing(repository) }
        "permissions_setup" -> row(onOpenSetup) { SettingsValueTrailing("Open") }
        "data_folder" -> row({ dataFolderPicker.launch(null) }) { SettingsValueTrailing(LauncherDataFolder.displayName(dataFolderUri) ?: "Internal storage") }
        "about_rift" -> {
            row({ if (inSearch) onJump(entry) else onAboutExpandedChange(!aboutExpanded) }) { SettingsFoldTrailing(aboutExpanded, "About") }
            if (!inSearch && aboutExpanded) {
                Column(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.22f)).padding(start = 34.dp, end = 14.dp, top = 8.dp, bottom = 12.dp)) {
                    com.overclocked.launcher.ui.components.AboutCard(
                        uiScale = uiScale,
                        focusOutlineLabel = focusOutlineStyle.label,
                        repository = repository,
                    )
                }
            }
        }
        "radio_enabled" -> row { RadioEnabledTrailing(context) }
        "radio_diagnostics" -> row { RadioDiagnosticsTrailing() }
        "radio_mix" -> {
            val mixForSub by com.overclocked.launcher.data.RiftRadio.mixFlow(context)
                .collectAsState(initial = com.overclocked.launcher.data.RadioMix.BED)
            row(
                enabled = radioEnabledForRows,
                entryOverride = entry.copy(
                    description = if (mixForSub == com.overclocked.launcher.data.RadioMix.BED)
                        "Quieter instrumental bed under the home screen"
                    else "Full songs, start to finish"
                )
            ) { RadioDimmed(radioEnabledForRows) { RadioMixTrailing(context) } }
        }
        "radio_volume" -> row(enabled = radioEnabledForRows) { RadioDimmed(radioEnabledForRows) { RadioVolumeTrailing(context) } }
        "radio_lofi" -> row(enabled = radioEnabledForRows) { RadioDimmed(radioEnabledForRows) { RadioLoFiTrailing(context) } }
        "radio_shuffle" -> row(enabled = radioEnabledForRows) { RadioDimmed(radioEnabledForRows) { RadioShuffleTrailing(context) } }
        "radio_pack" -> {
            if (inSearch) {
                row({ onJump(entry) }) { RadioPackTrailing(context) }
            } else {
                RadioStorageContent(context)
            }
        }
        "radio_packs" -> {
            // Radio tab: the packs browser is the section body,
            // always expanded (approved mockup). In search,
            // tapping jumps to the Radio tab like every fold row.
            row({ if (inSearch) onJump(entry) }) {
                SettingsValueTrailing(RadioPackSummary())
            }
            if (!inSearch) {
                Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 12.dp)) {
                    RadioPacksContent(context)
                }
            }
        }
        "radio_use_stars" -> row { RadioUseStarsTrailing(context) }
        "radio_rated" -> row { RadioRatedTrailing(context) }
        else -> row { SettingsValueTrailing("") }
    }
}

@Composable
private fun SettingsFoldChildren(childIds: List<String>, content: @Composable (String) -> Unit) {
    val skin = hostedSettingsSkin()
    Column(Modifier.fillMaxWidth().background(if (skin == HostedSettingsSkin.None) Color.Black.copy(alpha = 0.22f) else skin.elevated().copy(alpha = 0.35f))) {
        childIds.forEachIndexed { index, childId ->
            if (index > 0) SettingsHairline()
            content(childId)
        }
    }
}

@Composable
private fun DownloadsEntryContent(
    entry: SettingEntry,
    inSearch: Boolean,
    selected: Boolean,
    flash: Boolean,
    onSelectEntry: (String) -> Unit,
    onJump: (SettingEntry) -> Unit,
    onRowPositioned: (String, Float) -> Unit,
    raScope: kotlinx.coroutines.CoroutineScope,
    context: android.content.Context,
    emulatorsExpanded: Boolean,
    onEmulatorsExpandedChange: (Boolean) -> Unit,
    driversExpanded: Boolean,
    onDriversExpandedChange: (Boolean) -> Unit
) {
    val emuStates by DownloadsHub.emulatorStates(context)
        .collectAsState(initial = emptyMap())
    val catalog by DownloadsHub.emulatorCatalog(context)
        .collectAsState(initial = EmulatorCatalog.entries)
    // Dec 15: update-alert entries are the app's own "an update
    // is available" signal (key "emu:<id>", atMs = when the new
    // release was first seen). They drive the Downloads sort.
    val updateAlertEntries by UpdateAlerts.entries(context)
        .collectAsState(initial = emptyList())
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
    val customDriverFolderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            com.overclocked.launcher.data.DriverFolders.takeRead(context, uri)
            com.overclocked.launcher.data.DriverFolders.addLinked(context, uri.toString(), writable = false)
        }
    }
    // Concurrent downloads: DownloadManager owns the queue (3 at
    // once, extras wait); rows render their own task state and a
    // tap on an active row cancels just that download.
    val downloadTasks by DownloadManager.tasks.collectAsState()
    var driverDetail by remember { mutableStateOf<DriverEntry?>(null) }
    // B67: which catalogued emulators are already
    // installed (by package name) — drives the
    // green checkmark on their rows. Re-checked
    // on open and every time the app resumes, so
    // an emulator installed just now via the
    // auto-install flow shows up without a restart.
    var installedPkgs by remember { mutableStateOf<Set<String>>(emptySet()) }
    // Dec 15: installed version + last-update time per package,
    // so Downloads can tell "update available" from versions
    // instead of guessing. installedPkgs stays the existence set
    // the checkmarks already use.
    var installedVersions by remember {
        mutableStateOf<Map<String, com.overclocked.launcher.data.InstalledEmulatorVersion>>(emptyMap())
    }
    val installedScanScope = rememberCoroutineScope()
    fun refreshInstalled() {
        installedScanScope.launch {
            val found = withContext(Dispatchers.IO) {
                catalog.flatMap {
                    listOfNotNull(it.packageName, it.altPackageName)
                }.mapNotNull { pkg ->
                    runCatching {
                        val info = context.packageManager.getPackageInfo(
                            pkg, PackageManager.PackageInfoFlags.of(0)
                        )
                        pkg to com.overclocked.launcher.data.InstalledEmulatorVersion(
                            versionName = info.versionName,
                            versionCode = info.longVersionCode,
                            lastUpdateTime = info.lastUpdateTime
                        )
                    }.getOrNull()
                }.toMap()
            }
            installedVersions = found
            installedPkgs = found.keys
        }
    }
    // Opens the system installer for a finished emulator download,
    // with the same toasts the single-download flow showed. A
    // started install dismisses the task (the row returns to its
    // version tag; the installed checkmark lands on resume); the
    // permission/failure paths keep the DONE task so the row stays
    // on "Install" for the retry tap.
    fun installDownloaded(taskId: String, name: String, location: String) {
        when (DownloadsHub.installApk(context, location)) {
            AppUpdate.InstallResult.Started -> DownloadManager.dismiss(taskId)
            AppUpdate.InstallResult.NeedsUnknownSources ->
                Toast.makeText(context, "Allow Rift to install apps (system Settings), then tap $name again", Toast.LENGTH_LONG).show()
            AppUpdate.InstallResult.Failed ->
                Toast.makeText(context, "Couldn't open the installer for $name", Toast.LENGTH_LONG).show()
        }
    }

    // Per-download completion handling, Blade-first (Chris,
    // Dec 16): a finished emulator download NEVER auto-opens
    // the system installer. The Blade toast enqueued at commit
    // time is the prompt (A installs); the DONE row's "Install"
    // tap stays the fallback. Failures keep their one-time
    // toast here. Gated to the emulators entry instance — this
    // content composes once per Downloads entry, and only that
    // instance may handle finishes.
    LaunchedEffect(downloadTasks) {
        if (entry.id != "emulators") return@LaunchedEffect
        downloadTasks.values
            .filter { it.kind == DownloadManager.Kind.EMULATOR }
            .sortedBy { it.finishedAtMs }
            .forEach { task ->
                val finished = task.status == DownloadManager.Status.DONE ||
                    task.status == DownloadManager.Status.FAILED
                // Bug 14 (Dec 20): the process-wide completion
                // gate replaces the composition-local handled
                // map, which reset on every re-entry and
                // replayed toasts.
                if (finished && DownloadManager.consumeCompletionNotice(task.id, task.finishedAtMs)) {
                    if (task.status == DownloadManager.Status.FAILED) {
                        Toast.makeText(context, "Couldn't download ${task.label}, check the connection and try again", Toast.LENGTH_LONG).show()
                    }
                    // DONE: no installer hijack — the Blade (and
                    // this row's Install tap) own the prompt.
                }
            }
    }
    // Auto-fetch on open when stale + detect this
    // device's GPU once (drives the default chip).
    LaunchedEffect(catalog) {
        refreshInstalled()
    }
    LaunchedEffect(Unit) {
        detectedGpu = GpuDetect.detect()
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
    val alertByEmuId = updateAlertEntries
        .filter { it.kind == "emulator" }
        .groupBy { it.key.removePrefix("emu:") }
        .mapValues { (_, list) -> list.maxBy { it.atMs } }
    // Dec 15 (Chris): emulators with updates available sort to
    // the TOP, newest update first; the rest stay alphabetical.
    // "Update available" is version-based (installed version vs
    // latest comparable release version), with versionCode,
    // release-date, and alert fallbacks for stamp tags such as
    // Xendroid+. Never raw string inequality, and never on
    // error/blank states. The catalog order is untouched;
    // this is a display sort over the GPU-filtered list.
    fun emuHasUpdate(entry: EmulatorEntry): Boolean {
        val state = emuStates[entry.id] ?: return false
        if (!entry.hasDirectDownload || state.error || state.tag.isBlank()) return false
        val installed = listOfNotNull(entry.packageName, entry.altPackageName)
            .firstNotNullOfOrNull { installedVersions[it] } ?: return false
        return com.overclocked.launcher.data.emulatorHasUpdate(
            installed, state, alertByEmuId[entry.id]?.tag
        )
    }
    val visibleEmus = catalog
        .filter { DownloadsHub.emulatorVisibleForGpu(it, activeGen) }
    val (updatedEmus, otherEmus) = visibleEmus.partition { emuHasUpdate(it) }.let { (updates, rest) ->
        updates.sortedWith(
            compareByDescending<EmulatorEntry> { com.overclocked.launcher.data.emulatorPublishedAtMs(emuStates[it.id]) }
                .thenByDescending { alertByEmuId[it.id]?.atMs ?: 0L }
                .thenBy { it.name.lowercase() }
        ) to rest.sortedBy { it.name.lowercase() }
    }
    val hiddenPcCount = catalog.size - visibleEmus.size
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
            "GitHub rate limit reached, versions refresh at ${formatClockTime(githubBudget.resetAtMs)}. Showing cached versions."
        emuStates.isEmpty() && driversCache.drivers == null ->
            if (driversCache.error) "Couldn't reach GitHub or overclockedhq.com, check the connection, then tap Refresh."
            else "No versions fetched yet."
        else -> "Versions updated ${formatDownloadAgo(lastFetchAt)}" +
            (if (emuStates.values.any { it.error } || driversCache.error) " · some cached" else "") +
            (driversCache.checked?.let { " · site data checked $it" } ?: "")
    }
    val thisDeviceLabel = when {
        detectedGpu == null -> "This device"
        else -> "This device · ${detectedGpu?.label?.replace(" (TM)", "")}"
    }

    @Composable
    fun row(onClick: (() -> Unit)? = null, trailing: @Composable RowScope.() -> Unit) {
        SettingsRowShell(entry, selected, flash, entry.parentFoldId != null, true, onSelectEntry, onRowPositioned, if (inSearch && onClick != null) ({ onJump(entry) }) else onClick, trailing = trailing)
    }
    when (entry.id) {
        "update_alerts" -> row { SettingsToggle(updateAlertsOn) { on -> raScope.launch { UpdateAlerts.setEnabled(context, on) } } }
        "daily_check_time" -> {
            row { SettingsSegmented(listOf("Automatic", "Custom"), if (updateSchedule.mode == UpdateSchedule.Mode.CUSTOM) "Custom" else "Automatic") { label -> raScope.launch { UpdateSchedule.setSchedule(context, updateSchedule.copy(mode = if (label == "Custom") UpdateSchedule.Mode.CUSTOM else UpdateSchedule.Mode.AUTO)) } } }
            if (updateSchedule.mode == UpdateSchedule.Mode.CUSTOM) {
                Column(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.22f)).padding(start = 34.dp, end = 14.dp, top = 8.dp, bottom = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Around ${formatScheduleTime(updateSchedule.hour, updateSchedule.minute)}", style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextPrimary, modifier = Modifier.weight(1f))
                        TextButton(onClick = { raScope.launch { UpdateSchedule.setSchedule(context, updateSchedule.copy(hour = (updateSchedule.hour + 23) % 24)) } }) { Text("Hour −", style = OverclockedTypography.labelLarge, color = LocalAccentColor.current) }
                        TextButton(onClick = { raScope.launch { UpdateSchedule.setSchedule(context, updateSchedule.copy(hour = (updateSchedule.hour + 1) % 24)) } }) { Text("Hour +", style = OverclockedTypography.labelLarge, color = LocalAccentColor.current) }
                        TextButton(onClick = { raScope.launch { UpdateSchedule.setSchedule(context, updateSchedule.copy(minute = (updateSchedule.minute + 15) % 60)) } }) { Text("Min +15", style = OverclockedTypography.labelLarge, color = LocalAccentColor.current) }
                    }
                }
            }
        }
        "emulators" -> {
            row({ if (inSearch) onJump(entry) else onEmulatorsExpandedChange(!emulatorsExpanded) }) { SettingsFoldTrailing(emulatorsExpanded, "Browse") }
            if (!inSearch && emulatorsExpanded) {
                Column(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.22f)).padding(start = 34.dp, end = 14.dp, top = 8.dp, bottom = 12.dp)) {
                    Text("Tap an emulator to download its APK straight from GitHub, up to three download at once and extras queue. Tap a downloading row again to cancel it. The system installer opens when each download finishes. Play Store and official-site rows open in your browser instead.", style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextMuted, modifier = Modifier.padding(bottom = 12.dp))
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = {
            if (!refreshing) raScope.launch {
                refreshing = true
                // 0.5.7: one shared poll, refreshAll's forced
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

            // "Newest updates" group first (only when an update
            // exists), then the rest under "All emulators".
            val emuGroups: List<Pair<String?, List<EmulatorEntry>>> =
                if (updatedEmus.isEmpty()) listOf(null to otherEmus)
                else listOf("Newest updates" to updatedEmus, "All emulators" to otherEmus)
            emuGroups.forEach { (groupLabel, groupEntries) ->
            if (groupLabel != null) {
                Text(
                    groupLabel.uppercase(),
                    style = com.overclocked.launcher.controlcenter.mono(9.5f, 800, LocalAccentColor.current, spacingEm = 0.06f),
                    modifier = Modifier.padding(top = 10.dp, bottom = 6.dp)
                )
            }
            groupEntries.forEach { entry ->
                val state = emuStates[entry.id]
                val fallbackLabel = when {
                    entry.fallbackUrl.contains("play.google.com") -> "Play Store"
                    entry.fallbackUrl.contains("github.com") -> "GitHub"
                    else -> "Official site"
                }
                val task = downloadTasks[DownloadManager.emulatorTaskId(entry.id)]
                val trailing = when (task?.status) {
                    DownloadManager.Status.DOWNLOADING ->
                        if (task.progress >= 0f) "${(task.progress * 100).toInt()}%" else "…"
                    DownloadManager.Status.QUEUED -> "Queued"
                    DownloadManager.Status.DONE -> "Install"
                    DownloadManager.Status.FAILED -> "Retry"
                    else -> when {
                        state != null -> state.tag
                        entry.hasDirectDownload -> "Direct"
                        else -> fallbackLabel
                    }
                }
                DownloadRow(
                    title = entry.name,
                    description = entry.systems +
                        (if (entry.pcOnly) " · PC only" else "") +
                        (entry.warning?.let { " · $it" } ?: "") +
                        (entry.caveat?.let { " · $it" } ?: "") +
                        (if (entry.warning == null && entry.caveat == null) entry.note?.let { " · $it" } ?: "" else ""),
                    trailing = trailing,
                    icon = if (entry.hasDirectDownload) Icons.Filled.KeyboardArrowDown else Icons.Filled.ExitToApp,
                    logoRes = entry.logoRes,
                    emulatorId = entry.id,
                    logoUrl = entry.logoUrl,
                    installed = (entry.packageName != null && installedPkgs.contains(entry.packageName)) ||
                        (entry.altPackageName != null && installedPkgs.contains(entry.altPackageName)),
                    updateAvailable = emuHasUpdate(entry),
                    onClick = {
                        if (!entry.hasDirectDownload) {
                            com.overclocked.launcher.ui.components.openExternalUrl(context, entry.fallbackUrl)
                        } else when (task?.status) {
                            // Tap again cancels just this download.
                            DownloadManager.Status.QUEUED, DownloadManager.Status.DOWNLOADING ->
                                DownloadManager.cancel(task.id)
                            DownloadManager.Status.DONE ->
                                task.resultLocation?.let { installDownloaded(task.id, entry.name, it) }
                            else -> DownloadManager.enqueueEmulator(context, entry)
                        }
                    }
                )
            }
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
            }
        }
        "gpu_drivers" -> {
            row({ if (inSearch) onJump(entry) else onDriversExpandedChange(!driversExpanded) }) { SettingsFoldTrailing(driversExpanded, thisDeviceLabel) }
            if (!inSearch && driversExpanded) {
                Column(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.22f)).padding(start = 34.dp, end = 14.dp, top = 8.dp, bottom = 12.dp)) {
                    Text("Drivers open a versions list; zips save to Downloads/Rift for your emulator to import.", style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextMuted, modifier = Modifier.padding(bottom = 12.dp))
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = {
            if (!refreshing) raScope.launch {
                refreshing = true
                // 0.5.7: one shared poll, refreshAll's forced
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

            if (driversCache.drivers == null) {
                Text(
                    if (driversCache.error) "Couldn't load the driver list, check the connection, then tap Refresh."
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
                    "Tapping a driver shows its versions, pick the build for your GPU. Rift can't set another app's driver; import the zip in your emulator's driver manager.",
                    style = OverclockedTypography.bodySmall,
                    color = OverclockedColors.TextMuted,
                    modifier = Modifier.padding(top = 4.dp)
                )
                com.overclocked.launcher.ui.components.DriverFolderSettingsBlock()
            }
    if (driverDetail != null) {
        DriverVersionsDialog(
            driver = driverDetail!!,
            siteChecked = driversCache.checked,
            liveTags = driversCache.liveTags[driverDetail!!.id].orEmpty(),
            detectedGpu = detectedGpu,
            onClose = { driverDetail = null }
        )
    }
                }
            }
        }
    }
}

@Composable
private fun SettingsDialogs(
    userName: String,
    onUserNameChanged: (String) -> Unit,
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
    accent: Color,
    profileDialogOpen: Boolean,
    onProfileDialogOpenChange: (Boolean) -> Unit,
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
                // Glass redesign attaches its own first tile. The legacy
                // requester is only on the old dialog, so requesting it
                // here crashed every Glass open with "not initialized".
                if (!com.overclocked.launcher.ui.theme.isGlassTheme()) {
                    runCatching { firstWallpaperFocus.requestFocus() }
                }
            }
        }
        HouseDialog(
            onDismissRequest = { onBackgroundDialogOpenChange( false) },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            if (com.overclocked.launcher.ui.theme.isGlassTheme()) Box(Modifier.fillMaxSize()) { HomeBackgroundRedesign(
                homeBackground = homeBackground,
                lockBackground = lockBackground,
                wallpapers = stockWallpapers,
                previewWallpaper = previewWallpaper,
                onPreviewWallpaperChange = onPreviewWallpaperChange,
                applyTarget = applyTarget,
                onApplyTargetChange = onApplyTargetChange,
                downloaded = { wallpaper -> wallpaper.id in downloadedWallpapers },
                progress = wallpaperProgress,
                onDownload = { wallpaper ->
                    if (wallpaper.id !in wallpaperProgress) {
                        wallpaperProgress[wallpaper.id] = 0f
                        wallpaperScope.launch {
                            val ok = StockWallpapers.download(context.applicationContext, wallpaper) { p ->
                                wallpaperProgress[wallpaper.id] = p
                            }
                            wallpaperProgress.remove(wallpaper.id)
                            if (!ok) wallpaperDownloadFailed = wallpaper.label
                        }
                    }
                },
                onApply = {
                    previewWallpaper?.let { onStockBackgroundSelected(it.stockUri, applyTarget) }
                },
                onCancel = { onBackgroundDialogOpenChange(false) },
                onBuiltIn = onBuiltInBackgroundSelected,
                onPickImage = onPickBackgroundImage,
                onRemoveImage = onRemoveCustomBackground,
                onPickGif = onPickBackgroundGif,
                onRemoveGif = onRemoveBackgroundGif,
                onDelete = { wallpaperDeleteTarget = it },
            ) }
            if (!com.overclocked.launcher.ui.theme.isGlassTheme()) Box(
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
                                                .focusOutline()
                                                .clickable {
                                                    onBuiltInBackgroundSelected(bg)
                                                    onPreviewWallpaperChange( null)
                                                },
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


    // Lock-screen widget picker (v0.1.13): the user picks which of
    // the launcher's own widgets appear on the lock screen. The
    // default is none — the lock screen ships nearly empty (clock,
    // date, battery) and the user adds one or two if they want them.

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

    // B72 (Wave 2): metadata sources dialog, the six sources'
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
                        "Signed in as ${steamDisplayName.ifBlank { "Steam" }}. Your friends list in the L2 panel uses this sign-in, no API key needed.",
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
                            RetroAchievements.SignInResult.Invalid -> raError = "Couldn't sign in, check the username and API key."
                            RetroAchievements.SignInResult.NetworkError -> raError = "Couldn't reach retroachievements.org, check the connection and try again."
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

    if (RetroshelfSettingsUiState.linkDialogOpen) {
        AlertDialog(
            onDismissRequest = { RetroshelfSettingsUiState.linkDialogOpen = false },
            title = { Text("Link Retroshelf", color = OverclockedColors.TextPrimary, style = OverclockedTypography.headlineSmall) },
            text = {
                RetroshelfLinkFlow(
                    onLinked = { RetroshelfSettingsUiState.linkDialogOpen = false },
                )
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { RetroshelfSettingsUiState.linkDialogOpen = false }) {
                    Text("Close", color = OverclockedColors.TextMuted, style = OverclockedTypography.labelLarge)
                }
            },
            containerColor = com.overclocked.launcher.ui.components.SheetGlass,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
            tonalElevation = 0.dp
        )
    }

    if (OchqSettingsUiState.linkDialogOpen) {
        AlertDialog(
            onDismissRequest = { OchqSettingsUiState.linkDialogOpen = false },
            title = { Text("Sign in to Nexus", color = OverclockedColors.TextPrimary, style = OverclockedTypography.headlineSmall) },
            text = {
                OchqLinkFlow(
                    onLinked = { OchqSettingsUiState.linkDialogOpen = false },
                )
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { OchqSettingsUiState.linkDialogOpen = false }) {
                    Text("Close", color = OverclockedColors.TextMuted, style = OverclockedTypography.labelLarge)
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
 * Widgets the lock screen can show (v0.1.13), the launcher's own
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
    HomeWidget(id = "lock-battery", type = HomeWidgetType.BATTERY_FORECAST, label = "Battery forecast", target = "", position = 3) to "Battery forecast",
    HomeWidget(id = "lock-storage", type = HomeWidgetType.STAT, label = "Storage", target = "storage", position = 4) to "Storage",
    HomeWidget(id = "lock-games", type = HomeWidgetType.STAT, label = "Games in library", target = "games", position = 5) to "Games in library"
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
            .focusOutline()
            .clickable(onClick = onClick)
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
                settingsPageTitle(page),
                style = com.overclocked.launcher.controlcenter.sans(14f, 800, OverclockedColors.TextPrimary),
                maxLines = 1
            )
            Text(
                settingsPageSubtitle(page),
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
                    .focusOutline().clickable(onClick = onClick)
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
internal fun formatClockTime(epochMs: Long): String =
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
internal fun formatDownloadAgo(fetchedAtMs: Long): String {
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
 * [SettingCard], but the name is bigger (16sp/800, B64's were very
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
    emulatorId: String? = null,
    logoUrl: String? = null,
    installed: Boolean = false,
    updateAvailable: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 53.dp)
            .clip(RoundedCornerShape(12.dp))
            .focusOutline()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val accent = LocalAccentColor.current
        if (!emulatorId.isNullOrBlank() || logoRes != null || !logoUrl.isNullOrBlank()) {
            com.overclocked.launcher.ui.components.EmulatorLogoTile(
                name = title,
                id = emulatorId,
                logoUrl = logoUrl,
                logoRes = logoRes,
                size = 36.dp,
                corner = 10.dp,
                letter = title.take(1).uppercase(),
                maxDim = 128,
            )
        } else {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(accent.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                    .border(1.dp, accent.copy(alpha = 0.32f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = com.overclocked.launcher.controlcenter.sans(13.5f, 700, OverclockedColors.TextPrimary))
            if (description.isNotEmpty()) {
                Text(description, style = com.overclocked.launcher.controlcenter.sans(11.5f, 500, OverclockedColors.TextMuted))
            }
        }
        if (updateAvailable) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(accent, RoundedCornerShape(999.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text("UPDATE", style = com.overclocked.launcher.controlcenter.mono(9f, 800, Color.White, spacingEm = 0.04f))
            }
            Spacer(modifier = Modifier.width(8.dp))
        }
        if (installed) {
            Icon(Icons.Filled.CheckCircle, contentDescription = "Installed", tint = OverclockedColors.Ok, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(trailing, style = com.overclocked.launcher.controlcenter.sans(12.5f, 700, OverclockedColors.TextMuted), maxLines = 1)
    }
}

// ---- GPU driver versions popup (Dec 15 refresh: Concept A + device strip) ----
// Mockup rift-gpu-driver-popup-mockups, Concept A version cards with
// Concept B's device strip, copied 100%: measurements scale with
// u = screenWidthDp / 100 (the mockup's cqw units), borders stay 1dp.
// Reds are the mockup's fixed reds, not the user accent.

private val DriverPopupBg = Color(0xFF1A161C)
private val DriverPopupBorder = Color(0xFF322A36)
private val DriverPopupText = Color(0xFFF4F1F4)
private val DriverPopupMuted = Color(0xFFA89FA9)
private val DriverPopupFaint = Color(0xFF766D78)
private val DriverPopupMetaBold = Color(0xFFD8D0D9)
private val DriverPopupRed = Color(0xFFE8503F)
private val DriverPopupRedSoft = Color(0xFF3A1D1C)
private val DriverPopupRedText = Color(0xFFFF7A6B)
private val DriverPopupGreen = Color(0xFF5CC98D)
private val DriverCardBg = Color(0xFF16121A)
private val DriverCardBorder = Color(0xFF2E2733)
private val DriverRecCardBg = Color(0xFF1D1518)
private val DriverRecCardBorder = Color(0xFF5C2B26)
private val DriverFileName = Color(0xFFE6DFE7)
private val DriverFileNameDim = Color(0xFF6D646F)
private val DriverHintsBorder = Color(0xFF29222D)
private val DriverGlyphBorder = Color(0xFF453B4A)
private val DriverStripAmberBg = Color(0xFF1F1A10)
private val DriverStripAmberBorder = Color(0xFF4A3A1C)
private val DriverStripAmberText = Color(0xFFE8D5A8)
private val DriverStripAmberIcon = Color(0xFFE8B44A)
private val DriverStripGreenBg = Color(0xFF14231A)
private val DriverStripGreenBorder = Color(0xFF1E3A28)
private val DriverStripGreenText = Color(0xFFBFE6CF)

/** "2026-12-06" -> "Dec 6, 2026"; anything unparsable stays as-is. */
private fun formatDriverDate(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return trimmed
    return runCatching {
        val parsed = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).parse(trimmed)
        java.text.SimpleDateFormat("MMM d, yyyy", java.util.Locale.US).format(parsed!!)
    }.getOrDefault(trimmed)
}

/**
 * Whether this device's GPU is in the driver's supported list:
 * exact model match against [DriverEntry.gpus] (Adreno 830 does
 * NOT match a 710/720/722/810 driver), falling back to the GPU
 * tokens in the driver name when the catalog omits gpus, then to
 * the generation filter. Null = GPU unknown, support unconfirmed.
 */
private fun driverSupportsDevice(driver: DriverEntry, gpu: DetectedGpu?): Boolean? {
    val label = gpu?.label?.trim().orEmpty()
    if (gpu == null || label.isBlank() || label.equals("Unknown", ignoreCase = true)) return null
    val lower = label.lowercase()
    val deviceNorm = lower.replace("(tm)", "").replace(Regex("[^a-z0-9]"), "")
    val adrenoModel = Regex("adreno\\s*(\\d{3})").find(lower)?.groupValues?.get(1)
    val maliModel = Regex("mali[- ]?g(\\d{3})").find(lower)?.groupValues?.get(1)
    val candidates = driver.gpus.ifEmpty {
        val fromName = mutableListOf<String>()
        Regex("Adreno\\s*(\\d{3})").findAll(driver.name).forEach { fromName += "Adreno ${it.groupValues[1]}" }
        Regex("Mali[- ]?G(\\d{3})").findAll(driver.name).forEach { fromName += "Mali-G${it.groupValues[1]}" }
        fromName
    }
    if (candidates.isEmpty()) return DownloadsHub.driverMatchesGpu(driver, gpu.gen)
    return candidates.any { candidate ->
        val candLower = candidate.lowercase()
        val candNorm = candLower.replace(Regex("[^a-z0-9]"), "")
        candNorm == deviceNorm ||
            (adrenoModel != null && Regex("\\b$adrenoModel\\b").containsMatchIn(candLower)) ||
            (maliModel != null && Regex("g$maliModel\\b").containsMatchIn(candLower))
    }
}

/**
 * Mockup filename rule: dim the prefix every zip shares ("…722-")
 * and keep the distinguishing ending bright; never cut mid-name.
 */
private fun driverFileDisplayName(name: String, sharedPrefix: String): AnnotatedString {
    val bright = if (sharedPrefix.length >= 8) name.removePrefix(sharedPrefix) else ""
    if (bright.isBlank() || bright == name) return AnnotatedString(name)
    // Dim shows the prefix's last token plus its separator ("…722-").
    val trimmedPrefix = sharedPrefix.trimEnd('-', '_', '.', ' ')
    val lastToken = trimmedPrefix.takeLastWhile { it.isLetterOrDigit() }
    val separator = sharedPrefix.drop(trimmedPrefix.length)
    val dim = if (lastToken.isNotBlank()) "…" + lastToken + separator
        else "…" + sharedPrefix.takeLast(5)
    return buildAnnotatedString {
        withStyle(SpanStyle(color = DriverFileNameDim)) { append(dim) }
        append(bright)
    }
}

@Composable
internal fun DriverVersionsDialog(
    driver: DriverEntry,
    siteChecked: String?,
    liveTags: Set<String> = emptySet(),
    detectedGpu: DetectedGpu? = null,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    // Concurrent downloads: each file row carries its own
    // DownloadManager task (3 at once, extras queue); closing the
    // popup no longer cancels a download in flight.
    val downloadTasks by DownloadManager.tasks.collectAsState()
    var downloadedNames by remember(driver.id) { mutableStateOf<Set<String>>(emptySet()) }
    var downloadedLoaded by remember(driver.id) { mutableStateOf(false) }
    var gpu by remember(driver.id) { mutableStateOf(detectedGpu) }
    val expandedTags = remember(driver.id) { mutableStateMapOf<String, Boolean>() }
    val firstDownloadFocus = remember(driver.id) { FocusRequester() }
    val closeFocus = remember(driver.id) { FocusRequester() }

    val versions = driver.releases.ifEmpty { driver.latest }
    val recommendedTag = driver.latest.firstOrNull()?.tag
    val sharedPrefix = remember(driver.id) {
        val names = versions.flatMap { it.zips }.map { it.name }.filter { it.isNotBlank() }
        if (names.size < 2) "" else names.reduce { a, b -> a.commonPrefixWith(b) }
    }
    val firstDownloadUrl = versions.firstNotNullOfOrNull { release ->
        release.zips.firstOrNull { it.name !in downloadedNames }?.url
    }

    LaunchedEffect(driver.id) {
        if (gpu == null) gpu = GpuDetect.detect()
    }
    LaunchedEffect(driver.id) {
        downloadedNames = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            versions.flatMap { it.zips }.map { it.name }
                .filter { DownloadsHub.isDriverAssetDownloaded(context, it) }
                .toSet()
        }
        downloadedLoaded = true
    }
    // Per-download completion: each finished driver download
    // toasts once, in finish order, and flips its row to
    // Installed, however many files are fetching at once.
    LaunchedEffect(downloadTasks) {
        downloadTasks.values
            .filter { it.kind == DownloadManager.Kind.DRIVER }
            .sortedBy { it.finishedAtMs }
            .forEach { task ->
                val finished = task.status == DownloadManager.Status.DONE ||
                    task.status == DownloadManager.Status.FAILED
                // Bug 14 (Dec 20): process-wide completion gate
                // — fires once per run, never replays on
                // re-entry (the old handled map was
                // composition-local and reset on close).
                if (finished && DownloadManager.consumeCompletionNotice(task.id, task.finishedAtMs)) {
                    if (task.status == DownloadManager.Status.DONE) {
                        downloadedNames = downloadedNames + task.label
                    }
                    Toast.makeText(
                        context,
                        if (task.status == DownloadManager.Status.DONE) "Saved ${task.label} to Downloads/Rift, import it in your emulator's driver manager"
                        else "Download failed, check the connection and try again",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
    }
    // Focus lands only after the downloaded-state load, so the
    // requester is attached to a pill that stays composed.
    LaunchedEffect(driver.id, downloadedLoaded) {
        if (!downloadedLoaded) return@LaunchedEffect
        kotlinx.coroutines.delay(80)
        runCatching {
            if (firstDownloadUrl != null) firstDownloadFocus.requestFocus() else closeFocus.requestFocus()
        }
    }

    fun toggleDownload(asset: DriverAsset) {
        // Tap again cancels just this download.
        val task = DownloadManager.task(DownloadManager.driverTaskId(asset.url))
        if (task?.isActive == true) DownloadManager.cancel(task.id)
        else DownloadManager.enqueueDriver(context, asset)
    }

    HouseDialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(Color(0x8C050407))
                .focusProperties { canFocus = false }
                .foundationClickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null
                ) { onClose() },
            contentAlignment = Alignment.Center
        ) {
            val u = maxWidth.value / 100f
            val popupShape = RoundedCornerShape((2f * u).dp)
            val popupWidth = maxOf(maxWidth * 0.58f, minOf(340.dp, maxWidth - 32.dp))
            Column(
                Modifier
                    .width(popupWidth)
                    .heightIn(max = maxHeight * 0.92f)
                    .shadow((2.5f * u).dp, popupShape)
                    .clip(popupShape)
                    .background(DriverPopupBg, popupShape)
                    .border(1.dp, DriverPopupBorder, popupShape)
                    .focusProperties { canFocus = false }
                    .foundationClickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null
                    ) { }
                    .padding(
                        start = (2.4f * u).dp, end = (2.4f * u).dp,
                        top = (2.2f * u).dp, bottom = (1.6f * u).dp
                    )
            ) {
                Text(
                    "GPU DRIVER",
                    style = com.overclocked.launcher.controlcenter.sans(0.85f * u, 800, DriverPopupRedText)
                        .copy(letterSpacing = 0.16.em),
                    maxLines = 1
                )
                Text(
                    driver.name,
                    style = com.overclocked.launcher.controlcenter.sans(2.05f * u, 800, DriverPopupText, lineHeight = 1.15f)
                        .copy(letterSpacing = (-0.015f).em),
                    modifier = Modifier.padding(top = (0.55f * u).dp)
                )
                Text(
                    buildAnnotatedString {
                        append(driver.type)
                        if (driver.maintainer.isNotBlank()) {
                            append(" · ")
                            withStyle(SpanStyle(color = DriverPopupMetaBold)) { append(driver.maintainer) }
                        }
                        if (siteChecked != null) append(" · Site data checked ${formatDriverDate(siteChecked)}")
                    },
                    style = com.overclocked.launcher.controlcenter.sans(1.15f * u, 600, DriverPopupMuted),
                    modifier = Modifier.padding(top = (0.6f * u).dp)
                )
                DriverDeviceStrip(driver = driver, gpu = gpu, u = u)
                if (versions.isEmpty()) {
                    Text(
                        "No versions listed for this driver yet.",
                        style = com.overclocked.launcher.controlcenter.sans(1.15f * u, 600, DriverPopupMuted),
                        modifier = Modifier.padding(top = (1.4f * u).dp)
                    )
                } else {
                    LazyColumn(Modifier.weight(1f, fill = false)) {
                        items(versions, key = { it.tag }) { release ->
                            DriverVersionCard(
                                release = release,
                                recommended = release.tag == recommendedTag,
                                isLive = release.tag in liveTags,
                                sharedPrefix = sharedPrefix,
                                downloadedNames = downloadedNames,
                                downloadTasks = downloadTasks,
                                expanded = expandedTags[release.tag] == true,
                                firstDownloadUrl = firstDownloadUrl,
                                firstDownloadFocus = firstDownloadFocus,
                                onToggleExpanded = {
                                    expandedTags[release.tag] = expandedTags[release.tag] != true
                                },
                                onDownload = { toggleDownload(it) },
                                u = u
                            )
                        }
                    }
                }
                Spacer(Modifier.height((1.3f * u).dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(DriverHintsBorder))
                Row(
                    Modifier.fillMaxWidth().padding(top = (1.1f * u).dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy((1.6f * u).dp)
                ) {
                    DriverHintGlyph(letter = "A", label = "Download", u = u)
                    DriverCloseHint(focusRequester = closeFocus, onClose = onClose, u = u)
                    Spacer(Modifier.weight(1f))
                    Text(
                        "Up to three at once · tap again to cancel · saves to Downloads/Rift",
                        style = com.overclocked.launcher.controlcenter.sans(1f * u, 700, DriverPopupFaint),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** Concept B's device strip: amber warning / green confirmation. */
@Composable
private fun DriverDeviceStrip(driver: DriverEntry, gpu: DetectedGpu?, u: Float) {
    val supported = driverSupportsDevice(driver, gpu)
    val deviceLabel = gpu?.label?.replace(" (TM)", "")?.takeIf { it.isNotBlank() } ?: "Unknown"
    val bg = when (supported) {
        true -> DriverStripGreenBg
        false -> DriverStripAmberBg
        null -> DriverCardBg
    }
    val border = when (supported) {
        true -> DriverStripGreenBorder
        false -> DriverStripAmberBorder
        null -> DriverCardBorder
    }
    val textColor = when (supported) {
        true -> DriverStripGreenText
        false -> DriverStripAmberText
        null -> DriverPopupMuted
    }
    val iconColor = when (supported) {
        true -> DriverPopupGreen
        false -> DriverStripAmberIcon
        null -> DriverPopupMuted
    }
    val suffix = when (supported) {
        true -> ", supported by this driver"
        false -> ", not in this driver's list"
        null -> ", support not confirmed"
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = (1.3f * u).dp)
            .clip(RoundedCornerShape((1f * u).dp))
            .background(bg, RoundedCornerShape((1f * u).dp))
            .border(1.dp, border, RoundedCornerShape((1f * u).dp))
            .padding(horizontal = (1.2f * u).dp, vertical = (0.95f * u).dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((0.9f * u).dp)
    ) {
        Icon(CcIcons.Chip, contentDescription = null, tint = iconColor, modifier = Modifier.size((1.4f * u).dp))
        Text(
            buildAnnotatedString {
                append("Your device: ")
                withStyle(SpanStyle(color = Color.White)) { append(deviceLabel) }
                append(suffix)
            },
            style = com.overclocked.launcher.controlcenter.sans(1.1f * u, 700, textColor)
        )
    }
}

/** Concept A version card: header + file rows + fold. */
@Composable
private fun DriverVersionCard(
    release: DriverRelease,
    recommended: Boolean,
    isLive: Boolean,
    sharedPrefix: String,
    downloadedNames: Set<String>,
    downloadTasks: Map<String, DownloadManager.TaskState>,
    expanded: Boolean,
    firstDownloadUrl: String?,
    firstDownloadFocus: FocusRequester,
    onToggleExpanded: () -> Unit,
    onDownload: (DriverAsset) -> Unit,
    u: Float
) {
    val shape = RoundedCornerShape((1.4f * u).dp)
    val sizes = release.zips.mapNotNull { it.size }.filter { it > 0 }
    val summary = when {
        release.zips.size == 1 ->
            "1 file" + (sizes.firstOrNull()?.let { " · ${formatDriverSize(it)}" } ?: "")
        sizes.size == release.zips.size && sizes.distinct().size == 1 ->
            "${release.zips.size} files · ${formatDriverSize(sizes.first())} each"
        else -> "${release.zips.size} files"
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = (1.4f * u).dp)
            .clip(shape)
            .background(if (recommended) DriverRecCardBg else DriverCardBg, shape)
            .border(1.dp, if (recommended) DriverRecCardBorder else DriverCardBorder, shape)
            .padding(horizontal = (1.5f * u).dp, vertical = (1.3f * u).dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy((1f * u).dp)
        ) {
            Text(
                release.tag,
                style = com.overclocked.launcher.controlcenter.sans(1.85f * u, 800, DriverPopupText)
                    .copy(letterSpacing = (-0.02f).em),
                maxLines = 1
            )
            if (isLive || recommended) {
                val solidPill = recommended && !isLive
                Box(
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (solidPill) DriverPopupRed else DriverPopupRedSoft, RoundedCornerShape(999.dp))
                        .padding(horizontal = (0.8f * u).dp, vertical = (0.38f * u).dp)
                ) {
                    Text(
                        if (isLive) "NEW ON GITHUB" else "RECOMMENDED",
                        style = com.overclocked.launcher.controlcenter.sans(
                            0.8f * u, 800, if (solidPill) Color.White else DriverPopupRedText
                        ).copy(letterSpacing = 0.10.em),
                        maxLines = 1
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                if (release.date.isNotBlank()) {
                    Text(
                        formatDriverDate(release.date),
                        style = com.overclocked.launcher.controlcenter.sans(1.1f * u, 700, DriverPopupMetaBold),
                        maxLines = 1
                    )
                }
                Text(
                    summary,
                    style = com.overclocked.launcher.controlcenter.sans(0.95f * u, 700, DriverPopupFaint),
                    modifier = Modifier.padding(top = (0.15f * u).dp),
                    maxLines = 1
                )
            }
        }
        val visibleZips = if (expanded || release.zips.size <= 3) release.zips else release.zips.take(3)
        visibleZips.forEachIndexed { index, asset ->
            DriverFileRow(
                asset = asset,
                sharedPrefix = sharedPrefix,
                solid = recommended && index == 0,
                installed = asset.name in downloadedNames,
                task = downloadTasks[DownloadManager.driverTaskId(asset.url)],
                focusRequester = if (asset.url == firstDownloadUrl) firstDownloadFocus else null,
                onDownload = { onDownload(asset) },
                u = u
            )
        }
        if (release.zips.size > 3) {
            DriverFoldRow(
                expanded = expanded,
                hiddenCount = release.zips.size - 3,
                onToggle = onToggleExpanded,
                u = u
            )
        }
    }
}

@Composable
private fun DriverFileRow(
    asset: DriverAsset,
    sharedPrefix: String,
    solid: Boolean,
    installed: Boolean,
    task: DownloadManager.TaskState?,
    focusRequester: FocusRequester?,
    onDownload: () -> Unit,
    u: Float
) {
    val ring = (0.22f * u).dp
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = (0.85f * u).dp)
            .then(
                if (!installed) Modifier.pointerInput(asset.url) {
                    detectTapGestures { onDownload() }
                } else Modifier
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((1.2f * u).dp)
    ) {
        Text(
            driverFileDisplayName(asset.name, sharedPrefix),
            style = com.overclocked.launcher.controlcenter.mono(1.18f * u, 500, DriverFileName),
            modifier = Modifier.weight(1f),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        val sizeText = asset.size?.let { formatDriverSize(it) }.orEmpty()
        if (sizeText.isNotBlank()) {
            Text(
                sizeText,
                style = com.overclocked.launcher.controlcenter.sans(1.05f * u, 700, DriverPopupFaint),
                maxLines = 1
            )
        }
        if (installed) {
            Box(Modifier.padding(ring)) {
                Row(
                    Modifier.padding(horizontal = (0.4f * u).dp, vertical = (0.62f * u).dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy((0.5f * u).dp)
                ) {
                    Icon(CcIcons.CheckBold, contentDescription = null, tint = DriverPopupGreen, modifier = Modifier.size((1.15f * u).dp))
                    Text(
                        "Saved",
                        style = com.overclocked.launcher.controlcenter.sans(1.1f * u, 800, DriverPopupGreen),
                        maxLines = 1
                    )
                }
            }
        } else {
            DriverDownloadPill(
                label = when (task?.status) {
                    DownloadManager.Status.DOWNLOADING ->
                        if (task.progress >= 0f) "${(task.progress * 100).toInt()}%" else "…"
                    DownloadManager.Status.QUEUED -> "Queued"
                    DownloadManager.Status.DONE -> "Saved"
                    DownloadManager.Status.FAILED -> "Retry"
                    else -> "Download"
                },
                solid = solid && task?.isActive != true,
                enabled = true,
                focusRequester = focusRequester,
                onClick = onDownload,
                u = u
            )
        }
    }
}

/** Mockup download pill: solid red on the recommended version's first file, soft elsewhere; white focus ring. */
@Composable
private fun DriverDownloadPill(
    label: String,
    solid: Boolean,
    enabled: Boolean,
    focusRequester: FocusRequester?,
    onClick: () -> Unit,
    u: Float
) {
    var focused by remember { mutableStateOf(false) }
    val ring = (0.22f * u).dp
    Box(
        Modifier
            .then(if (focused) Modifier.focusOutline(cornerRadius = 999.dp, focused = true) else Modifier)
            .padding(ring)
    ) {
        Row(
            Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(if (solid) DriverPopupRed else DriverPopupRedSoft, RoundedCornerShape(999.dp))
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .onFocusChanged { focused = it.isFocused }
                .foundationClickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = (1.25f * u).dp, vertical = (0.62f * u).dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy((0.5f * u).dp)
        ) {
            Icon(
                CcIcons.Download,
                contentDescription = null,
                tint = if (solid) Color.White else DriverPopupRedText,
                modifier = Modifier.size((1.1f * u).dp)
            )
            Text(
                label,
                style = com.overclocked.launcher.controlcenter.sans(
                    1.1f * u, 800, if (solid) Color.White else DriverPopupRedText
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DriverFoldRow(expanded: Boolean, hiddenCount: Int, onToggle: () -> Unit, u: Float) {
    var focused by remember { mutableStateOf(false) }
    val ring = (0.22f * u).dp
    Box(
        Modifier.fillMaxWidth().padding(top = (1f * u).dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .then(if (focused) Modifier.focusOutline(cornerRadius = 999.dp, focused = true) else Modifier)
                .padding(ring)
        ) {
            Text(
                if (expanded) "Show fewer files" else "Show $hiddenCount more files",
                style = com.overclocked.launcher.controlcenter.sans(1.05f * u, 700, DriverPopupMuted),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .onFocusChanged { focused = it.isFocused }
                    .foundationClickable(onClick = onToggle)
                    .padding(horizontal = (1f * u).dp, vertical = (0.3f * u).dp),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DriverHintGlyph(letter: String, label: String, u: Float) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((0.5f * u).dp)
    ) {
        Box(
            Modifier
                .size((1.7f * u).dp)
                .border(1.dp, DriverGlyphBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                letter,
                style = com.overclocked.launcher.controlcenter.sans(0.9f * u, 800, DriverPopupMetaBold),
                maxLines = 1
            )
        }
        Text(
            label,
            style = com.overclocked.launcher.controlcenter.sans(1f * u, 700, DriverPopupFaint),
            maxLines = 1
        )
    }
}

/** The B Close hint doubles as the touch/gamepad Close button. */
@Composable
private fun DriverCloseHint(focusRequester: FocusRequester, onClose: () -> Unit, u: Float) {
    var focused by remember { mutableStateOf(false) }
    val ring = (0.22f * u).dp
    Box(
        Modifier
            .then(if (focused) Modifier.focusOutline(cornerRadius = 999.dp, focused = true) else Modifier)
            .padding(ring)
    ) {
        Row(
            Modifier
                .clip(RoundedCornerShape(999.dp))
                .focusRequester(focusRequester)
                .onFocusChanged { focused = it.isFocused }
                .foundationClickable(onClick = onClose)
                .padding(horizontal = (0.4f * u).dp, vertical = (0.2f * u).dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy((0.5f * u).dp)
        ) {
            Box(
                Modifier
                    .size((1.7f * u).dp)
                    .border(1.dp, DriverGlyphBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "B",
                    style = com.overclocked.launcher.controlcenter.sans(0.9f * u, 800, DriverPopupMetaBold),
                    maxLines = 1
                )
            }
            Text(
                "Close",
                style = com.overclocked.launcher.controlcenter.sans(1f * u, 700, DriverPopupFaint),
                maxLines = 1
            )
        }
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
internal fun SegmentedPill(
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
                    // Shrinkable (Dec 16 label-strip fix): options
                    // share the pill's width instead of forcing
                    // intrinsic width, so a wide pill compresses
                    // instead of starving its row label.
                    .weight(1f, fill = false)
                    .then(if (isSelected) Modifier.glow(accent.copy(alpha = 0.45f), 12.dp, RoundedCornerShape(999.dp)) else Modifier)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (isSelected) accent else Color.Transparent)
                    .focusOutline()
                    .clickable { onSelect(option) }
                    .padding(horizontal = 13.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    option,
                    style = OverclockedTypography.bodyMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    ),
                    color = if (isSelected) accent.readableOn() else OverclockedColors.TextMuted,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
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
        HomeBackgroundLayer(background = background, modifier = Modifier.fillMaxSize(), showMissingPrompt = true)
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
 * swipe-up hint, mirroring LockScreenBody's lower-half content. */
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
                .focusOutline()
                .clickable { expanded = true }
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
internal fun AccentSwatchRow(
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
                    .focusOutline()
                    .clickable { onSelect(argb) },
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
                    .focusOutline()
                    .clickable { onCustomClick() },
                contentAlignment = Alignment.Center
            ) {
                Text("+", color = OverclockedColors.TextMuted, style = OverclockedTypography.titleMedium)
            }
        }
    }
}

/** One RGB channel slider for the custom accent picker. */
@Composable
internal fun ColorSlider(label: String, value: Float, onValueChange: (Float) -> Unit) {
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
                        "Uses Rift's shared developer credentials, nothing to enter. Add your own below only to use your own account instead. The user login is optional and lifts the daily quota."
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

@Composable
private fun ShareSetupRow() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var preview by remember { mutableStateOf<com.overclocked.launcher.data.RiftSetupPreview?>(null) }
    var pendingUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = com.overclocked.launcher.data.RiftSetupShare.export(context, uri)
            status = if (ok) "Setup exported." else "Could not export that setup."
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        pendingUri = uri
        preview = com.overclocked.launcher.data.RiftSetupShare.preview(context, uri)
        if (preview == null) status = "That file is not a Rift setup."
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text("Export setup", modifier = Modifier.clickable {
                exportLauncher.launch("rift-setup.riftsetup")
            }.padding(vertical = 6.dp), color = LocalAccentColor.current, style = OverclockedTypography.labelLarge)
            Text("Import setup", modifier = Modifier.clickable {
                importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
            }.padding(vertical = 6.dp), color = LocalAccentColor.current, style = OverclockedTypography.labelLarge)
            status?.let { Text(it, style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextMuted) }
            preview?.let { p ->
                Text(
                    "Replace the current look with ${p.themeName}, ${p.widgetCount} widgets, ${p.overlayTiles} overlay tiles, layout ${p.homeLayoutMode}? Playlists, library, and logins stay as they are.",
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted,
                )
                Text("Confirm import", modifier = Modifier.clickable {
                    val uri = pendingUri ?: return@clickable
                    scope.launch {
                        val ok = com.overclocked.launcher.data.RiftSetupShare.importConfirmed(context, uri)
                        status = if (ok) "Setup imported." else "Could not import that setup."
                        preview = null
                        pendingUri = null
                    }
                }.padding(vertical = 6.dp), color = LocalAccentColor.current, style = OverclockedTypography.labelLarge)
                Text("Cancel", modifier = Modifier.clickable { preview = null; pendingUri = null }.padding(vertical = 6.dp), color = OverclockedColors.TextMuted, style = OverclockedTypography.labelLarge)
            }
    }
}

@Composable
private fun BackupRestoreRow() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var peek by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = com.overclocked.launcher.data.RiftBackup.export(context, uri)
            status = if (ok) "Backup saved. Discord and Steam logins were left out." else "Could not save that backup."
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        pendingUri = uri
        peek = com.overclocked.launcher.data.RiftBackup.peek(context, uri)
        if (peek == null) status = "That file is not a Rift backup."
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text("Save backup", modifier = Modifier.clickable {
                exportLauncher.launch("rift-backup.riftbackup")
            }.padding(vertical = 6.dp), color = LocalAccentColor.current, style = OverclockedTypography.labelLarge)
            Text("Restore backup", modifier = Modifier.clickable {
                importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
            }.padding(vertical = 6.dp), color = LocalAccentColor.current, style = OverclockedTypography.labelLarge)
            status?.let { Text(it, style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextMuted) }
            peek?.let { label ->
                Text(
                    "$label. Restore replaces current settings, layouts, playlists, milestones, themes, and per-game profiles. You will need to sign in to Discord and Steam again.",
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted,
                )
                Text("Confirm restore", modifier = Modifier.clickable {
                    val uri = pendingUri ?: return@clickable
                    scope.launch {
                        val ok = com.overclocked.launcher.data.RiftBackup.restore(context, uri)
                        status = if (ok) "Backup restored. Sign in to Discord and Steam again." else "Could not restore that backup."
                        peek = null
                        pendingUri = null
                    }
                }.padding(vertical = 6.dp), color = LocalAccentColor.current, style = OverclockedTypography.labelLarge)
                Text("Cancel", modifier = Modifier.clickable { peek = null; pendingUri = null }.padding(vertical = 6.dp), color = OverclockedColors.TextMuted, style = OverclockedTypography.labelLarge)
            }
    }
}
