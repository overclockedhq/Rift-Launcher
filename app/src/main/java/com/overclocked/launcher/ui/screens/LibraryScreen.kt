package com.overclocked.launcher.ui.screens

import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.overclocked.launcher.ui.components.glass
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable as foundationClickable
import androidx.compose.foundation.combinedClickable as foundationCombinedClickable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.positionInParent
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Star
import com.overclocked.launcher.controlcenter.glow
import com.overclocked.launcher.ui.components.glassPanel
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.overclocked.launcher.ui.components.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.focus.focusRequester
import com.overclocked.launcher.ui.components.dashedBorder
import androidx.compose.ui.focus.focusProperties
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.util.lerp
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.compose.runtime.collectAsState
import com.overclocked.launcher.data.DetectedGpu
import com.overclocked.launcher.data.DownloadManager
import com.overclocked.launcher.data.DownloadsHub
import com.overclocked.launcher.data.DriversCache
import com.overclocked.launcher.data.GpuDetect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.clustertune.ClusterTune
import com.overclocked.launcher.data.ConsoleGridArtSize
import com.overclocked.launcher.data.ConsoleLabelPosition
import com.overclocked.launcher.data.GameEntry
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.runtime.derivedStateOf
import com.overclocked.launcher.data.GamesViewMode
import com.overclocked.launcher.data.GameMetadata
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.InstalledApp
import com.overclocked.launcher.data.offeredOrNull
import com.overclocked.launcher.data.DefaultEmulators
import com.overclocked.launcher.data.isSwitch2Game
import com.overclocked.launcher.data.EmulatorCatalog
import com.overclocked.launcher.ui.components.rememberInstalledEmulatorChoices
import com.overclocked.launcher.ui.components.DefaultEmulatorChoiceList
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.data.RomScanner
import com.overclocked.launcher.ui.components.GameRowCard
import androidx.compose.ui.focus.onFocusChanged
import com.overclocked.launcher.ui.components.registerResumeTile
import com.overclocked.launcher.ui.components.PlaylistCollection
import com.overclocked.launcher.ui.components.ConsoleShelfDetail
import com.overclocked.launcher.ui.components.ConsoleShelfPicker
import com.overclocked.launcher.ui.components.LocalControllerType
import com.overclocked.launcher.ui.components.controllerKeyName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt
import com.overclocked.launcher.ui.components.Kicker
import com.overclocked.launcher.ui.components.gameMenuOptions
import com.overclocked.launcher.ui.components.OptionsMenuSheet
import com.overclocked.launcher.ui.components.ConsoleGameOptionsPanel
import com.overclocked.launcher.ui.components.rememberArtworkBitmap
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalRiftTheme
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.isGlassTheme
import com.overclocked.launcher.ui.theme.cyberGlitchSafe
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.tileCardColor
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.readableOn

/**
 * Game library, populated by real ROM scans — no placeholder games.
 *
 * v0.1.2: the tab is a grid of compact SQUARE console tiles (columns
 * configurable in Settings, 3–8, default 7), and a console only appears
 * once a ROM folder has been linked for it — unlinked systems stay
 * hidden. PC is not a ROM system (PC games launch through DroidDeck),
 * so it does not appear here. Per-console linking lives in Settings;
 * the parent-folder row below links one big ROM folder whose subfolders
 * are matched to systems automatically.
 *
 * v0.1.4:
 * - Tapping a console tile opens a pop-up OVERLAY (same floating-panel
 *   style as the app drawer) with that console's games — the old
 *   inline section below the grid, which had to be scrolled to, is
 *   gone. Tap outside the panel, the X, or Back to close it.
 * - Long-pressing a console tile opens "Settings for all [console]
 *   games": its default emulator, its ClusterTune drive mode, and its
 *   ROM folder — the same stored values the Settings per-console
 *   section edits (single source of truth in DataStore).
 * - Tapping a game launches it immediately with its resolved emulator
 *   (one-tap launch): the per-game remembered override, else the
 *   console default, else the console's built-in default. The old
 *   tap → picker sheet → Launch flow is gone from the main path; the
 *   per-game override now lives in the long-press menu's
 *   "Change emulator", which opens the emulator picker sheet.
 *
 * v0.1.5:
 * - Only consoles whose folders actually contain game files are shown
 *   (item 13) — a linked folder with no games in it stays hidden.
 * - A "Steam / PC" tile (item 12) links into DroidDeck's Steam
 *   front-end: tapping it opens DroidDeck itself (DroidDeck exposes
 *   no launchable per-game entry, so the tile opens its library view
 *   and the limitation is stated on the tile).
 * - Console tiles show their custom / scraped artwork when set, and
 *   long-pressing a game or a console offers artwork change / scrape
 *   (item 19).
 */
/**
 * v0.4.5 (wave 1): the two pages inside the All Games tab — the
 * games grid, and the Milestones tab. Switched from the top bar or
 * by swiping left/right; the tab never leaves the Games tab.
 * B62: a third page, Achievements (RetroAchievements sets).
 * B63: all three tabs sit together in ONE pill, centered in the
 * middle of the header row, with the playlist filters to the
 * right of the pill — the two-row B62 header is gone, so the
 * consoles below start higher.
 */
enum class LibrarySubTab(val label: String) {
    GAMES("Games"),
    REFORGE("ReFORGE"),
    MILESTONES("Milestones"),
    ACHIEVEMENTS("Achievements")
}

/**
 * 0.5.9 system PR (Notes 1/2/4/9): focus-owner diagnostics
 * for the library focus audit — entry targets, Y routing,
 * back-restore landings, claim results; never renders UI.
 * Bug 17 retest (Dec 20): ON so Chris's release-build Odin
 * run produces RiftLibFocus lines. Re-gate (false) once
 * the focus verdicts pass.
 */
private const val LIBRARY_FOCUS_DEBUG = true

private fun libFocusLog(message: String) {
    if (LIBRARY_FOCUS_DEBUG) android.util.Log.d("RiftLibFocus", message)
}

/**
 * Bug 17 claim discipline (Dec 20): the Shelf Shift
 * retrying pattern for library landings. Requests focus
 * on a short schedule until [verify] observes the landing
 * (the target's own focus-gain report), then logs the
 * result — a single-shot request after a guessed delay
 * used to fail silently and leave focus nowhere.
 */
private suspend fun requestFocusRetrying(
    requester: androidx.compose.ui.focus.FocusRequester?,
    label: String,
    verify: () -> Boolean
) {
    if (requester == null) {
        libFocusLog("claim $label FAILED (no requester attached)")
        return
    }
    // R3 hotfix (Dec 20): 20 attempts (~1.6s) so a
    // claim survives the entry-seed window instead of
    // expiring before the screen settles (see the
    // picker claim in ConsoleShelf.kt).
    repeat(20) { attempt ->
        runCatching { requester.requestFocus() }
        kotlinx.coroutines.delay(80)
        if (verify()) {
            libFocusLog("claim $label ok attempt=${attempt + 1}")
            return
        }
    }
    libFocusLog("claim $label FAILED after 20 attempts")
}

/**
 * Bug 14 (Dec 20): download-completion lifecycle logging,
 * debug builds only, tag "RiftDl" — Chris's retest greps
 * logcat for armed / consumed / seeded lines to confirm a
 * completion notice fires exactly once and console entry
 * never re-emits it.
 */
private fun dlLog(message: String) {
    if (com.overclocked.launcher.BuildConfig.DEBUG) android.util.Log.d("RiftDl", message)
}

/** Variant A toolbar sort for the opened-console games grid. */
internal enum class LibrarySortMode(val label: String) {
    RECENT("Recent"),
    NEWEST("Newest"),
    AZ("A–Z")
}

/**
 * Bug 16 (Dec 20): the Variant A Tile selector is gone —
 * tile ratio derives from Art. Box keeps the former
 * Box-ratio tile; Hero and Logo (hero + logo) take the
 * former Wide tile; Auto picks per game (box ratio when
 * box art exists, hero ratio otherwise). The grid stays
 * 4 columns; only the tile aspect follows the art.
 */
private const val BOX_TILE_RATIO = 3f / 3.55f
private const val HERO_TILE_RATIO = 16f / 9.5f

/** NEW badge window for recently added games (Variant A). */
private const val NEW_GAME_WINDOW_MS = 7L * 86_400_000L

/** "Last played today/yesterday/Nd ago" or "Never played" for one game. */
private fun gameLastPlayedText(entry: PlaytimeEntry?): String {
    val ms = entry?.lastPlayedEpochMs ?: 0L
    if (ms <= 0L || (entry?.sessions ?: 0) <= 0) return "Never played"
    val days = ((System.currentTimeMillis() - ms) / 86_400_000L).toInt()
    return when {
        days <= 0 -> "Last played today"
        days == 1 -> "Last played yesterday"
        else -> "Last played ${days}d ago"
    }
}

/** Whether [firstSeenMs] falls inside the Variant A NEW window. */
private fun isNewGame(firstSeenMs: Long): Boolean =
    firstSeenMs > 0L && System.currentTimeMillis() - firstSeenMs <= NEW_GAME_WINDOW_MS

/**
 * Variant A tile/row meta (mockup): a just-added unplayed game
 * reads "Just added · never played"; a played game pairs its
 * hours with the short last-played ("12h · today"); anything
 * else falls back to the plain last-played wording.
 */
private fun gameMetaText(entry: PlaytimeEntry?, firstSeenMs: Long): String {
    val playedMinutes = entry?.totalMinutes ?: 0
    val sessions = entry?.sessions ?: 0
    if (isNewGame(firstSeenMs) && sessions <= 0) return "Just added · never played"
    if (playedMinutes > 0) {
        val ms = entry?.lastPlayedEpochMs ?: 0L
        val days = if (ms > 0L) ((System.currentTimeMillis() - ms) / 86_400_000L).toInt() else -1
        val short = when {
            days < 0 -> null
            days <= 0 -> "today"
            days == 1 -> "yesterday"
            else -> "${days}d ago"
        }
        val hours = com.overclocked.launcher.ui.components.formatPlaytime(playedMinutes)
        return if (short != null) "$hours · $short" else "$hours played"
    }
    return gameLastPlayedText(entry)
}

@OptIn(ExperimentalFoundationApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun LibraryScreen(
    games: List<GameEntry>,
    romFolders: Map<String, List<String>>,
    parentRomFolder: String?,
    // Saved ROM folder exists but its storage is not readable yet
    // (SD card still mounting after a reboot); a retry is pending.
    romStorageWaiting: Boolean = false,
    parentMatchedSystems: Set<String> = emptySet(),
    emulatorChoices: Map<String, String>,
    consoleDefaultEmulators: Map<String, String> = emptyMap(),
    consoleDriveModes: Map<String, ClusterTune.DriveMode> = emptyMap(),
    gridColumns: Int,
    playtime: Map<String, PlaytimeEntry>,
    hiddenGames: List<GameEntry>,
    onPickFolder: (GameSystem) -> Unit,
    onUnlinkFolder: (GameSystem, String) -> Unit,
    onPickParentFolder: () -> Unit,
    onUnlinkParentFolder: () -> Unit,
    onLaunchGame: (GameEntry) -> Unit,
    // Home refresh: an external request (the home hero's Game
    // details action) to open this game's detail on arrival.
    externalDetailGame: GameEntry? = null,
    onExternalDetailConsumed: () -> Unit = {},
    externalConsole: GameSystem? = null,
    onExternalConsoleConsumed: () -> Unit = {},
    onChangeEmulator: (GameEntry) -> Unit,
    onConsoleDefaultEmulatorSelected: (GameSystem, String) -> Unit = { _, _ -> },
    onSwitch2DefaultEmulatorSelected: (String) -> Unit = {},
    onSwitchBothDefaultEmulatorSelected: (String) -> Unit = {},
    onSwitchBothDefaultEmulatorCleared: () -> Unit = {},
    onConsoleDriveModeSelected: (GameSystem, ClusterTune.DriveMode?) -> Unit = { _, _ -> },
    onPinGame: (GameEntry) -> Unit,
    onHideGame: (GameEntry) -> Unit,
    onUnhideGame: (GameEntry) -> Unit,
    onOpenEmulatorInfo: (GameEntry) -> Unit,
    onOpenFileLocation: (GameEntry) -> Unit,
    onReportCompat: (GameEntry) -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenDownloadsForConsole: (GameSystem) -> Unit = {},
    onOpenAccounts: () -> Unit = {},
    gameArtwork: Map<String, String> = emptyMap(),
    gameHeroArtwork: Map<String, String> = emptyMap(),
    gameLogoArtwork: Map<String, String> = emptyMap(),
    /** B76: spines picked in Browse artwork, for Cover Flow. */
    gameSpineArtwork: Map<String, String> = emptyMap(),
    consoleArtwork: Map<String, String> = emptyMap(),
    droidDeckPackage: String? = null,
    onOpenDroidDeck: () -> Unit = {},
    // v0.3.4: add a PC game by hand to the Steam / PC folder.
    onAddPcGame: () -> Unit = {},
    onOpenMachlator: () -> Unit = {},
    droidDeckFolderLinked: Boolean = false,
    onPickDroidDeckFolder: () -> Unit = {},
    onRemovePcGame: (GameEntry) -> Unit = {},
    onChangeGameArtwork: (GameEntry) -> Unit = {},
    onScrapeGameArtwork: (GameEntry) -> Unit = {},
    // Browse SteamGridDB and pick an image directly (v0.1.8, item 7).
    onBrowseGameArtwork: (GameEntry) -> Unit = {},
    // Per-tile artwork fit editor (v0.1.8, item 12b).
    onOpenGameArtworkFit: (GameEntry) -> Unit = {},
    onSaveGameArtworkFit: (GameEntry, com.overclocked.launcher.data.ArtworkFit) -> Unit = { _, _ -> },
    onChangeConsoleArtwork: (GameSystem) -> Unit = {},
    onScrapeConsoleArtwork: (GameSystem) -> Unit = {},
    onBrowseConsoleArtwork: (GameSystem) -> Unit = {},
    onOpenConsoleArtworkFit: (GameSystem) -> Unit = {},
    onRemoveConsoleArtwork: (GameSystem) -> Unit = {},
    // Per-tile artwork fit (v0.1.8, item 12b).
    gameArtworkFit: Map<String, com.overclocked.launcher.data.ArtworkFit> = emptyMap(),
    consoleArtworkFit: Map<String, com.overclocked.launcher.data.ArtworkFit> = emptyMap(),
    // Console tile label position (v0.1.9, item 5): underneath the
    // box (default) or in a corner of the box — one setting for all
    // console tiles.
    labelPosition: ConsoleLabelPosition = ConsoleLabelPosition.UNDERNEATH,
    // Game counts on console tiles (v0.1.10, item 7A): ONE global
    // switch — shown on every console tile or hidden on every one.
    // (The v0.1.9 per-system toggles are gone.) Set in Settings →
    // Customization.
    showGameCounts: Boolean = true,
    // Per-console tile width (v0.1.9, item 2): system name → grid
    // columns spanned (1–3). Absent = 1 (the grid floor).
    consoleTileSpans: Map<String, Int> = emptyMap(),
    onConsoleTileSpanSelected: (GameSystem, Int) -> Unit = { _, _ -> },
    // Console games menu view (v0.1.9, item 7): Grid / List inside
    // the menu that grows out of the tapped tile, remembered.
    // B72: Cover Flow joins as a third mode.
    consoleGamesLayout: GamesViewMode = GamesViewMode.GRID,
    onConsoleGamesLayoutSelected: (GamesViewMode) -> Unit = {},
    // Box-art size in the menu's Grid view (v0.1.10, item 2):
    // Small / Medium / Large — Large is the current size.
    consoleGamesArtSize: ConsoleGridArtSize = ConsoleGridArtSize.LARGE,
    onConsoleGamesArtSizeSelected: (ConsoleGridArtSize) -> Unit = {},
    // v0.4.5 (wave 1): Y game-detail menu + Milestones tab + playlists.
    gameMetadata: Map<String, GameMetadata> = emptyMap(),
    // B63: the Favorites auto-collection is a unified view — favorited
    // games AND favorited apps — so the library needs the installed
    // apps to resolve favorited packages into launchable entries.
    installedApps: List<InstalledApp> = emptyList(),
    // B63: favorite toggle for the Y detail menu's star — the caller
    // dispatches to the game or the app favorite store by id prefix.
    onToggleFavorite: (GameEntry) -> Unit = {},
    gameDriveModes: Map<String, ClusterTune.DriveMode> = emptyMap(),
    gameFanModes: Map<String, com.overclocked.launcher.data.GameFanMode> = emptyMap(),
    beatenGameIds: Set<String> = emptySet(),
    playlists: List<com.overclocked.launcher.data.Playlist> = emptyList(),
    gameFirstSeen: Map<String, Long> = emptyMap(),
    /** Playlist V3: subscriber name for the magazine cover label. */
    userName: String = "",
    // 0.6.0 milestones expansion: the shared evaluation from
    // MainActivity (header points + Milestones tab agree).
    milestoneStates: List<com.overclocked.launcher.data.Milestones.State>? = null,
    milestoneCapturesCount: Int? = null,
    milestoneComebackGames: Set<String> = emptySet(),
    milestoneTrackingStartMs: Long = 0L,
    onRequestCapturesAccess: () -> Unit = {},
    onGameDriveModeSelected: (GameEntry, ClusterTune.DriveMode?) -> Unit = { _, _ -> },
    onGameFanModeSelected: (GameEntry, com.overclocked.launcher.data.GameFanMode?) -> Unit = { _, _ -> },
    onToggleGameBeaten: (GameEntry) -> Unit = {},
    onCreatePlaylist: (String) -> Unit = {},
    onCreatePlaylistWithGame: (String, GameEntry) -> Unit = { name, _ -> onCreatePlaylist(name) },
    onRenamePlaylist: (com.overclocked.launcher.data.Playlist, String) -> Unit = { _, _ -> },
    onDeletePlaylist: (com.overclocked.launcher.data.Playlist) -> Unit = {},
    onAddGameToPlaylist: (String, GameEntry) -> Unit = { _, _ -> },
    onRemoveGameFromPlaylist: (String, GameEntry) -> Unit = { _, _ -> },
    onFetchGameMetadata: (GameEntry) -> Unit = {},
    // B72 (Wave 2): hand edits from the full detail screen save
    // back to the stored metadata (flagged user-edited).
    onSaveGameMetadata: (GameEntry, GameMetadata) -> Unit = { _, _ -> },
    // 0.5.0: the Games tab's view, Console (the console tiles, GRID)
    // or Cover Flow (the whole library as a flip carousel). Persisted.
    libraryViewMode: GamesViewMode = GamesViewMode.GRID,
    onLibraryViewModeSelected: (GamesViewMode) -> Unit = {},
    bottomClearance: Dp = 0.dp,
    /**
     * Dec 19: bottom margin for the Cover Flow detail's hints
     * row (MainActivity sizes it against the dock position so
     * the hints clear the dock while the scroll viewport takes
     * the reclaimed strip). Defaults to the dock clearance.
     */
    detailBottomClearance: Dp = bottomClearance,
    /** Dec 19: reports the Cover Flow detail takeover so the top bar title can hide. */
    onCoverDetailOpenChanged: (Boolean) -> Unit = {},
    /** True while a game details page covers the library, so the live wallpaper view can leave the window. */
    onGameDetailOpenChanged: (Boolean) -> Unit = {},
    // 0.5.6: the next-unlock widget opens this screen on the
    // Achievements page, on one game's detail. The request is
    // applied when it arrives; the focus id clears itself once
    // the tab has opened that game.
    requestedSubTab: LibrarySubTab? = null,
    onRequestedSubTabConsumed: () -> Unit = {},
    /** 0.5.6 library polish: reports the active sub-tab so the top bar title can swap (Game Library / Milestones / Achievements). */
    onSubTabChanged: (LibrarySubTab) -> Unit = {},
    /** 0.5.6 library polish: reports the Playlists view so the top bar subtitle can follow (Cover Flow reads "A to Z"). */
    onPlaylistsViewChanged: (Boolean) -> Unit = {},
    achievementsFocusGameId: String? = null,
    onAchievementsFocusConsumed: () -> Unit = {},
    /**
     * Bug 19: activity-level Y-press counter, forwarded to
     * CoverFlowLibrary so its detail Y works even when
     * focus has been stolen from the detail subtree.
     */
    yPressRequests: Int = 0,
    /**
     * Bug 19: reports whether a library modal layer owns
     * focus (Shelf Shift detail, Cover Flow detail, binder,
     * console options, full detail) so MainActivity's dock
     * interceptors can stand down instead of stealing focus
     * past a detail's exit trap.
     */
    onModalFocusChanged: (Boolean) -> Unit = {},
    onRegisterEntryClaim: ((() -> Boolean)?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    var overlaySystem by remember { mutableStateOf<GameSystem?>(null) }
    var lastOpenedSystem by remember { mutableStateOf<GameSystem?>(null) }
    val consoleFocusRequesters = remember { mutableMapOf<String, androidx.compose.ui.focus.FocusRequester>() }
    // R3 hotfix (Dec 20): header pill requesters for the
    // explicit console-view focus routes (tab pills ↔
    // console list). Geometric search from the pills
    // dropped focus straight to the dock, skipping the
    // list; these make Down/Up deterministic.
    val gamesPillFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    val consolePillFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    // Variant A landing state: toolbar sort/art choices
    // (Bug 16: no tile choice — ratio derives from Art),
    // the last game that held focus (back-restore target),
    // and session counters that re-land focus / reset the
    // hidden section when layers close. All session-scoped
    // remember state; nothing here persists.
    var sortMode by remember { mutableStateOf(LibrarySortMode.RECENT) }
    var lastFocusedGameId by remember { mutableStateOf<String?>(null) }
    var focusRestoreKey by remember { mutableStateOf(0) }
    // Bug 17: the console (picker row or legacy tile) that
    // last reported a focus gain — the verification signal
    // for the picker-restore and grid-entry claims.
    var focusedConsoleName by remember { mutableStateOf<String?>(null) }
    var pickerSession by remember { mutableStateOf(0) }
    LaunchedEffect(overlaySystem) {
        if (overlaySystem == null && lastOpenedSystem != null) {
            // Note 2: back from an opened console restores
            // focus to that console; Note 3: the picker's
            // hidden section resets on re-entry. Bug 17: the
            // claim retries until the console reports focus
            // gain (was single-shot, silent).
            pickerSession++
            kotlinx.coroutines.delay(50)
            focusedConsoleName = null
            requestFocusRetrying(
                consoleFocusRequesters[lastOpenedSystem?.name],
                "picker restore -> ${lastOpenedSystem?.name}"
            ) { focusedConsoleName == lastOpenedSystem?.name }
        }
    }
    var artMode by remember { mutableStateOf(LibraryArtMode.AUTO) }
    // v0.4.5 (wave 1): the All Games tab has two pages inside it —
    // Games and Milestones — switched by the top bar or a swipe.
    var subTab by remember { mutableStateOf(LibrarySubTab.GAMES) }
    val gamesSection = when (subTab) {
        LibrarySubTab.REFORGE -> 1
        LibrarySubTab.MILESTONES -> 2
        LibrarySubTab.ACHIEVEMENTS -> 3
        else -> 0
    }
    // ReFORGE Grid/Cover Flow, switched from the top bar like Games views.
    var reforgeView by remember { mutableStateOf("Grid") }
    // 0.5.6 library polish (option B): Playlists is a third Games
    // view next to Console / Cover Flow. It is a local view flag,
    // not a persisted GamesViewMode — Console/Cover Flow keep
    // their stored mode underneath.
    var playlistsView by remember { mutableStateOf(false) }
    val gamesView = when {
        playlistsView -> 3
        libraryViewMode == GamesViewMode.LIST -> 1
        libraryViewMode == GamesViewMode.COVER_FLOW -> 2
        else -> 0
    }
    LaunchedEffect(subTab) { onSubTabChanged(subTab) }
    LaunchedEffect(playlistsView) { onPlaylistsViewChanged(playlistsView) }
    // 0.5.6: honor a widget's request to land on a sub-tab,
    // then consume it so a later visit starts on Games again.
    LaunchedEffect(requestedSubTab) {
        requestedSubTab?.let {
            subTab = it
            onRequestedSubTabConsumed()
        }
    }
    // v0.4.5 (wave 1): the game the Y detail menu is open over.
    var detailGame by remember { mutableStateOf<GameEntry?>(null) }
    // 0.5.9 Shelf Shift: console-view and playlist-view Y
    // opens the Shelf Shift detail (the grid collapses to a
    // spine, the panel takes the right three quarters).
    // Bug 18 (Dec 20): Cover Flow browsing Y no longer opens
    // the legacy GameDetailSheet — Y while browsing does
    // nothing, A opens Cover Flow's own detail, and Y inside
    // that detail opens its manage layer. Every detailGame
    // route is Shelf Shift now; [detailContextLabel] is the
    // spine label ("SWITCH · EDEN" / "PLAYLIST · RPG NIGHT").
    LaunchedEffect(externalConsole) {
        if (externalConsole != null) {
            overlaySystem = externalConsole
            lastOpenedSystem = externalConsole
            onExternalConsoleConsumed()
        }
    }
    var detailContextLabel by remember { mutableStateOf("") }
    val shelfProgress = remember { Animatable(0f) }
    val libraryScope = rememberCoroutineScope()
    val shelfOpen = detailGame != null
    val libraryFocusManager = LocalFocusManager.current
    LaunchedEffect(shelfOpen) {
        if (shelfOpen) {
            // R3 hotfix (Dec 20): opening the detail
            // drops whatever focus the games body held.
            // A canFocus flip alone does not revoke
            // focus a tile already holds, and a tile
            // keeping focus behind the detail consumed
            // Y (re-opening the same detail as a no-op)
            // while the detail's own claim raced it.
            // The detail claims its Play next; until it
            // lands, Y falls through to the counter
            // fallback instead of dying on the tile.
            libraryFocusManager.clearFocus()
            libFocusLog("shelf open: body focus cleared for detail claim")
            shelfProgress.animateTo(1f, tween(600, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)))
            // The enter must finish fully opaque. A cancelled
            // tween used to leave the page ghosted over the wallpaper.
            if (detailGame != null) shelfProgress.snapTo(1f)
        }
    }
    // B / third Y / backdrop tap: reverse the shift, then clear.
    fun closeShelfDetail() {
        libraryScope.launch {
            shelfProgress.animateTo(0f, tween(380, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)))
            detailGame = null
        }
    }
    // Actions that hand off to another surface (Play, pickers,
    // full details) clear immediately, like the old sheet did,
    // and reset the shift so the next open animates from 0.
    fun clearShelfNow() {
        detailGame = null
        libraryScope.launch { shelfProgress.snapTo(0f) }
    }
    // B72 (Wave 2): the game the FULL detail screen is open over —
    // the Cover Flow selection target and the long-press "Game
    // details" target. Grid tap-to-launch is untouched.
    var fullDetailGame by remember { mutableStateOf<GameEntry?>(null) }
    // v0.4.6: the playlist / auto-collection open in the console-style
    // games menu (Continue Playing, Most Played, Favorites and
    // user playlists). Rendered at this level, outside the Games tab
    // grid, so its scrolling list is never nested inside the grid.
    var openCollection by remember { mutableStateOf<PlaylistCollection?>(null) }
    // Playlist V3: the ordered collections PlaylistsSection
    // reports up, so the binder rail can flip between them
    // (and always shows fresh game lists after a remove).
    var playlistCollections by remember { mutableStateOf<List<PlaylistCollection>>(emptyList()) }
    var playlistHeader by remember {
        mutableStateOf(
            com.overclocked.launcher.ui.components.GamesPlaylistHeader(0, 0, "Never", "001", true, true, false),
        )
    }
    // Where each console tile sits on screen (v0.1.9, item 7): the
    // games menu grows out of the tapped tile, so it needs the tile's
    // bounds in root coordinates at tap time.
    var tileBounds by remember { mutableStateOf<Map<String, Rect>>(emptyMap()) }
    // Console Shelf: Y on a picker row opens the console detail
    // straight in its Options state; the library state's session
    // Cover Flow flag is hoisted so the detail's A hint can read
    // Launch vs Details.
    var consoleOptionsInitially by remember { mutableStateOf(false) }
    // Bug 19: ConsoleShelfDetail reports its OPTIONS state
    // up so the modal-focus derivation below can include it.
    var consoleOptionsOpen by remember { mutableStateOf(false) }
    var consoleLibraryCoverFlow by remember { mutableStateOf(false) }
    var menuGame by remember { mutableStateOf<GameEntry?>(null) }
    // Home Game details opens the same Game Options panel as
    // Y on the Games tab: box art on the left, Game / Emulator
    // / Artwork on the right.
    LaunchedEffect(externalDetailGame) {
        if (externalDetailGame != null) {
            menuGame = externalDetailGame
            onExternalDetailConsumed()
        }
    }
    var showHidden by remember { mutableStateOf(false) }
    var hiddenToggled by remember { mutableStateOf(false) }
    var unhideFocusPending by remember { mutableStateOf(false) }
    val showHiddenFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    val firstHiddenFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    // Note 3: leaving the games page (tab/view/console
    // change) resets the legacy grid's hidden section.
    LaunchedEffect(subTab, playlistsView, libraryViewMode, overlaySystem) {
        showHidden = false
        hiddenToggled = false
    }
    LaunchedEffect(showHidden) {
        if (!hiddenToggled) return@LaunchedEffect
        kotlinx.coroutines.delay(60)
        runCatching {
            if (showHidden) firstHiddenFocus.requestFocus() else showHiddenFocus.requestFocus()
        }
        libFocusLog("grid hidden ${if (showHidden) "shown -> first hidden game" else "hidden -> Show control"}")
    }
    // Notes 2/9: when the topmost layer (Shelf Shift detail,
    // full detail, game menu) closes, focus returns to the
    // game that invoked it — the body re-lands it via
    // focusRestoreKey. (Bug 18 removed the Cover Flow
    // browsing-Y sheet, so no Cover Flow restore signal is
    // needed here: Cover Flow's own detail close already
    // re-requests carouselFocus.)
    var layerWasOpen by remember { mutableStateOf(false) }
    LaunchedEffect(detailGame, fullDetailGame, menuGame) {
        val layerOpen = detailGame != null || fullDetailGame != null || menuGame != null
        if (layerWasOpen && !layerOpen) {
            focusRestoreKey++
            libFocusLog("layer closed -> restore game focus $lastFocusedGameId")
        }
        layerWasOpen = layerOpen
    }

    var lastLibraryY by remember { mutableStateOf(yPressRequests) }
    LaunchedEffect(yPressRequests) {
        if (yPressRequests == lastLibraryY) return@LaunchedEffect
        lastLibraryY = yPressRequests
        if (menuGame != null || fullDetailGame != null || detailGame != null) return@LaunchedEffect
        if (subTab != LibrarySubTab.GAMES) return@LaunchedEffect
        val id = lastFocusedGameId ?: return@LaunchedEffect
        val game = games.firstOrNull { it.id == id } ?: return@LaunchedEffect
        menuGame = game
    }

    /** The emulator a game launches with: per-game override, else console default, else built-in. */
    fun emulatorLabelFor(game: GameEntry): String =
        // B63: favorited apps surface in the library as synthetic
        // "app:<package>" entries (Favorites collection) — they are
        // Android apps, not ROMs, so there is no emulator to name.
        if (game.id.startsWith("app:")) "Android app" else
        // v0.4.0: non-Steam DroidDeck imports always launch through DroidDeck.
        if (game.launchSpec?.startsWith("droiddeck:") == true) "DroidDeck" else
        run {
            val installed = installedApps.map { it.packageName }.toSet()
            val choices = DefaultEmulators.installedChoices(
                game.system,
                EmulatorCatalog.entries,
                installed,
            )
            DefaultEmulators.resolveForGame(
                game = game,
                savedGame = emulatorChoices[game.id],
                consoleDefaults = consoleDefaultEmulators,
                installedSwitch = choices,
                installedSwitch2 = if (game.system == GameSystem.SWITCH) {
                    DefaultEmulators.installedSwitch2Choices(EmulatorCatalog.entries, installed)
                } else emptyList(),
                metadata = gameMetadata[game.id],
            )
        }

    // Only systems with a linked folder appear — unlinked ones stay hidden.
    val linkedSystems = GameSystem.romSystems.filter { romFolders[it.name].orEmpty().isNotEmpty() }
    // v0.1.5 (item 13): and only the ones whose folders actually
    // contain game files — a linked folder with no games in it stays hidden.
    val systemsWithGames = linkedSystems.filter { system ->
        games.any { it.system == system }
    }
    // Note 2/3: unhiding removes the focused row — land focus
    // on the next hidden row, or back on a console when the
    // section empties, instead of losing it.
    LaunchedEffect(hiddenGames.size) {
        if (!unhideFocusPending) return@LaunchedEffect
        unhideFocusPending = false
        kotlinx.coroutines.delay(60)
        runCatching {
            if (showHidden && hiddenGames.isNotEmpty()) {
                firstHiddenFocus.requestFocus()
            } else {
                val target = lastOpenedSystem?.takeIf { it in systemsWithGames }
                    ?: systemsWithGames.firstOrNull()
                consoleFocusRequesters[target?.name]?.requestFocus()
            }
        }
        libFocusLog("grid unhide -> focus landed (hidden left: ${hiddenGames.size})")
    }

    // Back inside an open console is stepped by ConsoleShelfDetail
    // (options -> landing -> picker), so no tab-level handler here.
    // Back closes an open collection menu first, too.
    BackHandler(enabled = openCollection != null) { openCollection = null }
    // Top-left of this screen in root coordinates (v0.1.9, item 7):
    // tile bounds arrive in root coordinates, and the menu is placed
    // inside this Box — subtracting the origin lines the two up.
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    // 0.5.0: Cover Flow replaces the console tiles on the Games page.
    // 0.5.6 library polish (mockup B): the header points pill on
    // Milestones/Achievements shows the combined Rift points
    // total (milestone points from play data + RA points).
    val headerContext = LocalContext.current
    LaunchedEffect(Unit) { com.overclocked.launcher.data.RiftPoints.init(headerContext) }
    val headerRaPoints by com.overclocked.launcher.data.RiftPoints.raPoints.collectAsState()
    val headerMilestonePoints = remember(playtime, games, beatenGameIds, milestoneStates) {
        com.overclocked.launcher.data.Milestones.totalPoints(
            milestoneStates
                ?: com.overclocked.launcher.data.Milestones.evaluate(playtime, games, beatenGameIds)
        )
    }
    val headerTotalPoints = headerMilestonePoints + headerRaPoints

    val coverFlowActive = subTab == LibrarySubTab.GAMES && !playlistsView && libraryViewMode == GamesViewMode.COVER_FLOW && games.isNotEmpty()
    val listActive = subTab == LibrarySubTab.GAMES && !playlistsView && libraryViewMode == GamesViewMode.LIST && games.isNotEmpty()
    // Console Shelf picker replaces the console tile grid whenever
    // consoles have games; every other state keeps the grid.
    val pickerActive = subTab == LibrarySubTab.GAMES && !playlistsView &&
        libraryViewMode == GamesViewMode.GRID && systemsWithGames.isNotEmpty()
    val allGamesActive = false && isGlassTheme(LocalRiftTheme.current) && subTab == LibrarySubTab.GAMES &&
        !playlistsView && libraryViewMode == GamesViewMode.GRID && games.isNotEmpty()
    // Playlist V3: the rack gets the full height like Cover
    // Flow (hoisted out of the grid); the SegPill header is
    // an overlay sibling and survives untouched.
    val playlistsActive = subTab == LibrarySubTab.GAMES && playlistsView && games.isNotEmpty()
    var subViewEntryClaim by remember { mutableStateOf<(() -> Boolean)?>(null) }
    val emptyCardFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    val libraryGridState = rememberLazyGridState()
    val glassLibraryNow = isGlassTheme(LocalRiftTheme.current)
    val claimEntry: () -> Boolean = {
        if (overlaySystem != null || detailGame != null || fullDetailGame != null || menuGame != null) {
            false
        } else if (openCollection != null && !glassLibraryNow) {
            false
        } else if (coverFlowActive || pickerActive || playlistsActive || listActive || allGamesActive) {
            subViewEntryClaim?.invoke() == true
        } else if (libraryGridState.firstVisibleItemIndex > 0 || libraryGridState.firstVisibleItemScrollOffset > 0) {
            libraryScope.launch { runCatching { libraryGridState.scrollToItem(0) } }
            false
        } else {
            when {
                subTab == LibrarySubTab.REFORGE || subTab == LibrarySubTab.MILESTONES || subTab == LibrarySubTab.ACHIEVEMENTS ->
                    subViewEntryClaim?.invoke() == true || runCatching { gamesPillFocus.requestFocus(); true }.getOrDefault(false)
                linkedSystems.isEmpty() || systemsWithGames.isEmpty() ->
                    runCatching { emptyCardFocus.requestFocus(); true }.getOrDefault(false)
                else -> {
                    val target = lastOpenedSystem?.takeIf { it in systemsWithGames } ?: systemsWithGames.firstOrNull()
                    runCatching { consoleFocusRequesters[target?.name]?.requestFocus(); true }.getOrDefault(false)
                        || runCatching { gamesPillFocus.requestFocus(); true }.getOrDefault(false)
                }
            }
        }
    }
    val currentClaimEntry by androidx.compose.runtime.rememberUpdatedState(claimEntry)
    androidx.compose.runtime.DisposableEffect(Unit) {
        onRegisterEntryClaim { currentClaimEntry() }
        onDispose { onRegisterEntryClaim(null) }
    }

    // Note 1: the legacy console-tile grid (shown when the
    // shelf picker is inactive) also lands entry focus on
    // the restored/first console instead of nowhere.
    LaunchedEffect(pickerActive, coverFlowActive, playlistsView, subTab, overlaySystem, systemsWithGames.size) {
        if (!pickerActive && !coverFlowActive && !playlistsView &&
            subTab == LibrarySubTab.GAMES && overlaySystem == null && systemsWithGames.isNotEmpty()
        ) {
            kotlinx.coroutines.delay(100)
            val target = lastOpenedSystem?.takeIf { it in systemsWithGames } ?: systemsWithGames.firstOrNull()
            // Bug 17: retrying claim, verified by the tile's
            // focus-gain report (was single-shot, silent).
            focusedConsoleName = null
            requestFocusRetrying(consoleFocusRequesters[target?.name], "grid entry -> ${target?.name}") {
                focusedConsoleName == target?.name
            }
        }
    }

    val coverFlowGames = remember(games) { games.sortedBy { it.title.lowercase() } }
    // Dec 12 takeover: while a Cover Flow game's detail is open the
    // header hides and Cover Flow gets the full height (see below).
    var coverDetailOpen by remember { mutableStateOf(false) }
    var coverDetailMotion by remember { mutableFloatStateOf(0f) }
    var coverDetailClosing by remember { mutableStateOf(false) }
    var reforgeDetailOpen by remember { mutableStateOf(false) }
    // Dec 19: the top bar's "Game Library" title hides while
    // the detail owns the screen (status pill and dock stay);
    // report the takeover up, and reset it if Cover Flow
    // unmounts mid-detail (view-mode switch) so the title can
    // never get stuck hidden.
    // 0.5.9: the Shelf Shift takeover hides the title too.
    LaunchedEffect(coverDetailOpen, shelfOpen, overlaySystem) {
        onCoverDetailOpenChanged(coverDetailOpen || shelfOpen || overlaySystem != null)
    }
    LaunchedEffect(coverDetailOpen, shelfOpen, fullDetailGame) {
        onGameDetailOpenChanged(coverDetailOpen || shelfOpen || fullDetailGame != null)
    }
    // Bug 19: a modal layer owns focus while the Shelf Shift
    // detail, the Cover Flow detail, the playlist binder,
    // the console options layer, or the full detail screen
    // is open. MainActivity stands its dock interceptors
    // down on this signal — their requestFocus rescue
    // bypasses a detail's exit=Cancel trap and steals focus
    // to the dock, after which the detail's Y handler never
    // sees the key.
    val modalFocusOwned = shelfOpen || coverDetailOpen || openCollection != null ||
        overlaySystem != null || fullDetailGame != null || menuGame != null
    LaunchedEffect(modalFocusOwned) {
        libFocusLog("modal focus owned=$modalFocusOwned (shelf=$shelfOpen coverDetail=$coverDetailOpen binder=${openCollection != null} consoleOptions=$consoleOptionsOpen fullDetail=${fullDetailGame != null})")
        onModalFocusChanged(modalFocusOwned)
    }
    LaunchedEffect(coverFlowActive) { if (!coverFlowActive) coverDetailOpen = false }
    val favGameIds = com.overclocked.launcher.ui.components.LocalFavoriteGameIds.current
    val favAppPkgs = com.overclocked.launcher.ui.components.LocalFavoriteAppPackages.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            // 0.5.9 Shelf Shift: while the detail is open the
            // whole library (grid, header, console/collection
            // menu) slides left, scales to .96 and dims to
            // .14 under the spine + panel (mockup transform,
            // same 0.6s progress that drives the overlay).
            .graphicsLayer {
                val p = shelfProgress.value
                translationX = -0.34f * size.width * p
                scaleX = 1f - 0.04f * p
                scaleY = 1f - 0.04f * p
                alpha = 1f - 0.86f * p
            }
            .onGloballyPositioned { rootOrigin = it.boundsInRoot().topLeft }
            .onPreviewKeyEvent { event ->
                if (!glassLibraryNow) return@onPreviewKeyEvent false
                if (event.type != androidx.compose.ui.input.key.KeyEventType.KeyDown || event.nativeKeyEvent.repeatCount != 0) {
                    return@onPreviewKeyEvent false
                }
                val key = event.key
                when (key) {
                    androidx.compose.ui.input.key.Key.ButtonL2 -> {
                        val next = (gamesSection - 1).coerceAtLeast(0)
                        subTab = when (next) {
                            1 -> LibrarySubTab.REFORGE
                            2 -> LibrarySubTab.MILESTONES
                            3 -> LibrarySubTab.ACHIEVEMENTS
                            else -> LibrarySubTab.GAMES
                        }
                        true
                    }
                    androidx.compose.ui.input.key.Key.ButtonR2 -> {
                        val next = (gamesSection + 1).coerceAtMost(3)
                        subTab = when (next) {
                            1 -> LibrarySubTab.REFORGE
                            2 -> LibrarySubTab.MILESTONES
                            3 -> LibrarySubTab.ACHIEVEMENTS
                            else -> LibrarySubTab.GAMES
                        }
                        true
                    }
                    androidx.compose.ui.input.key.Key.ButtonL1, androidx.compose.ui.input.key.Key.ButtonR1 -> {
                        if (overlaySystem != null || subTab != LibrarySubTab.GAMES) return@onPreviewKeyEvent false
                        val step = if (key == androidx.compose.ui.input.key.Key.ButtonR1) 1 else -1
                        val next = (gamesView + step).coerceIn(0, 3)
                        when (next) {
                            1 -> { playlistsView = false; onLibraryViewModeSelected(GamesViewMode.LIST) }
                            2 -> { playlistsView = false; onLibraryViewModeSelected(GamesViewMode.COVER_FLOW) }
                            3 -> playlistsView = true
                            else -> { playlistsView = false; onLibraryViewModeSelected(GamesViewMode.GRID) }
                        }
                        true
                    }
                    else -> false
                }
            }
            // v0.4.5 (wave 1): swipe left/right switches the pages
            // inside this tab (Games ↔ Milestones ↔ Achievements).
            // The grid only scrolls vertically, so horizontal drags
            // reach this detector; the segmented control above is the
            // always-reliable switch.
            .pointerInput(subTab, coverFlowActive, overlaySystem, openCollection) {
                // 0.5.0: Cover Flow owns horizontal drags; an open
                // console/collection owns its surface too — a drag
                // there must not switch tabs underneath it.
                if (coverFlowActive || overlaySystem != null || openCollection != null) return@pointerInput
                var totalDx = 0f
                detectHorizontalDragGestures(
                    onDragStart = { totalDx = 0f },
                    onHorizontalDrag = { _, delta -> totalDx += delta },
                    onDragEnd = {
                        // B62: three pages now, in order — a swipe
                        // steps one page at a time, same direction
                        // as before (right = forward).
                        val order = LibrarySubTab.entries
                        val idx = order.indexOf(subTab)
                        if (totalDx > 120f && idx < order.lastIndex) {
                            subTab = order[idx + 1]
                        } else if (totalDx < -120f && idx > 0) {
                            subTab = order[idx - 1]
                        }
                        totalDx = 0f
                    }
                )
            }
    ) {
        val canvasScale = com.overclocked.launcher.ui.components.rememberFit()
        CompositionLocalProvider(com.overclocked.launcher.ui.components.LocalCanvasScale provides canvasScale) {
        // Note 9: the topmost layer owns focus. While a
        // console, collection, game detail or menu sits
        // above, the library beneath (tabs, picker, grids)
        // cannot take focus; closing the layer restores it.
        val libraryUnderlayBlocked = overlaySystem != null ||
            (openCollection != null && !com.overclocked.launcher.ui.theme.isGlassTheme(com.overclocked.launcher.ui.theme.LocalRiftTheme.current)) ||
            detailGame != null || fullDetailGame != null || menuGame != null
        Box(
            modifier = Modifier
                .fillMaxSize()
                .focusProperties {
                    enter = {
                        if (libraryUnderlayBlocked) androidx.compose.ui.focus.FocusRequester.Cancel
                        else androidx.compose.ui.focus.FocusRequester.Default
                    }
                }
                .focusGroup()
        ) {
        val glassLibrary = isGlassTheme(LocalRiftTheme.current)
        val paneKey = when {
            subTab == LibrarySubTab.REFORGE -> "reforge-$reforgeView"
            subTab == LibrarySubTab.MILESTONES -> "milestones"
            subTab == LibrarySubTab.ACHIEVEMENTS -> "achievements"
            playlistsView -> "playlists"
            libraryViewMode == GamesViewMode.LIST -> "list"
            libraryViewMode == GamesViewMode.COVER_FLOW -> "cover"
            else -> "consoles"
        }
        val paneOrder = listOf("consoles", "list", "cover", "playlists", "reforge-Grid", "reforge-Cover Flow", "console", "milestones", "achievements")
        var lastPaneOrder by remember { mutableIntStateOf(0) }
        var paneDirection by remember { mutableIntStateOf(1) }
        val paneIndex = paneOrder.indexOf(paneKey).coerceAtLeast(0)
        if (paneIndex != lastPaneOrder) {
            paneDirection = if (paneIndex > lastPaneOrder) 1 else -1
            lastPaneOrder = paneIndex
        }
        val gamesContentMotion = Modifier
        val hazeOn = glassLibrary && !shelfOpen && fullDetailGame == null && (
            allGamesActive || listActive || playlistsActive || coverFlowActive || pickerActive || overlaySystem != null ||
                subTab == LibrarySubTab.REFORGE || subTab == LibrarySubTab.MILESTONES || subTab == LibrarySubTab.ACHIEVEMENTS
            )
        if (hazeOn) {
            // Cover Flow uses the same List haze as every other Games view.
            val haze = listOf(Color(0xD6121116), Color(0xE8121116), Color(0xF2121116))
            Box(
                Modifier
                    .fillMaxSize()
                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(haze))
            )
        }
        com.overclocked.launcher.ui.components.GamesTabCrossfade(
            key = paneKey,
            direction = paneDirection,
            reduce = com.overclocked.launcher.ui.theme.LocalReduceEffects.current,
        ) { shownPane ->
        val coverFlowActive = shownPane == "cover" && games.isNotEmpty()
        val listActive = shownPane == "list" && games.isNotEmpty()
        val playlistsActive = shownPane == "playlists" && games.isNotEmpty()
        val paneSubTab = when (shownPane) {
            "reforge-Grid", "reforge-Cover Flow" -> LibrarySubTab.REFORGE
            "milestones" -> LibrarySubTab.MILESTONES
            "achievements" -> LibrarySubTab.ACHIEVEMENTS
            else -> LibrarySubTab.GAMES
        }
        val paneReforgeView = if (shownPane == "reforge-Cover Flow") "Cover Flow" else "Grid"
        val pickerActive = shownPane == "consoles" && games.isNotEmpty()
        if (coverFlowActive) {
            com.overclocked.launcher.ui.components.CoverFlowLibrary(
                games = coverFlowGames,
                gameArtwork = gameArtwork,
                gameHeroArtwork = gameHeroArtwork,
                gameMetadata = gameMetadata,
                gameSpineArtwork = gameSpineArtwork,
                emulatorLabelFor = ::emulatorLabelFor,
                playtime = playtime,
                isFavorite = { g ->
                    g.id in favGameIds || (g.id.startsWith("app:") && g.id.removePrefix("app:") in favAppPkgs)
                },
                onLaunchGame = onLaunchGame,
                onToggleFavorite = onToggleFavorite,
                onFetchMetadata = onFetchGameMetadata,
                onOpenGameMenu = { game -> menuGame = game },
                gameMenuOpen = menuGame != null,
                onFocusedGame = { lastFocusedGameId = it.id },
                beatenGameIds = beatenGameIds,
                playlists = playlists,
                gameDriveModes = gameDriveModes,
                gameFanModes = gameFanModes,
                onToggleBeaten = onToggleGameBeaten,
                onAddToPlaylist = onAddGameToPlaylist,
                onCreatePlaylist = onCreatePlaylistWithGame,
                onDriveModeSelected = onGameDriveModeSelected,
                onFanModeSelected = onGameFanModeSelected,
                onChangeEmulator = onChangeEmulator,
                onPinGame = onPinGame,
                onHideGame = onHideGame,
                onChangeArtwork = onChangeGameArtwork,
                onScrapeArtwork = onScrapeGameArtwork,
                onBrowseArtwork = onBrowseGameArtwork,
                onDetailOpenChanged = { coverDetailOpen = it },
                onDetailMotion = { progress, closing ->
                    coverDetailMotion = progress
                    coverDetailClosing = closing
                },
                // Bug 19: focus-independent Y for the Cover
                // Flow detail (activity-level counter).
                yPressRequests = yPressRequests,
                detailBottomClearance = detailBottomClearance,
                onRegisterEntryClaim = { subViewEntryClaim = it },
                // B77: Cover Flow reaches down to just above the dock. bottomClearance
                // carries a 24dp scroll gap meant for lists; the caption only needs a
                // few dp, so the covers get that space.
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        // R3 hotfix: 96dp restored — the
                        // view switcher sits below the
                        // status bar again (two header
                        // rows), so content clears both.
                        top = if (coverDetailOpen && !glassLibrary) 56.dp else com.overclocked.launcher.ui.components.canvasPx(if (glassLibrary) 269f else 168f),
                        bottom = if (coverDetailOpen && !glassLibrary) 12.dp else 8.dp
                    )
                    .then(if (glassLibrary) gamesContentMotion else Modifier)
            )
        } else if (listActive && isGlassTheme(LocalRiftTheme.current)) {
            val listGames = remember(games) { games.sortedBy { it.title.lowercase() } }
            val listFocus = remember { androidx.compose.ui.focus.FocusRequester() }
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = com.overclocked.launcher.ui.components.canvasPx(64f), end = com.overclocked.launcher.ui.components.canvasPx(64f), top = com.overclocked.launcher.ui.components.canvasPx(269f))
                    .then(gamesContentMotion),
                horizontalArrangement = Arrangement.spacedBy(com.overclocked.launcher.ui.components.canvasPx(56f)),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                items(listGames.size) { index ->
                    val game = listGames[index]
                    val played = playtime["game:${game.id}"]?.totalMinutes ?: 0
                    var focused by remember { mutableStateOf(false) }
                    Row(
                        Modifier
                            .then(if (index == 0) Modifier.focusRequester(listFocus) else Modifier)
                            .onFocusChanged {
                                focused = it.isFocused
                                if (it.isFocused) lastFocusedGameId = game.id
                            }
                            .background(if (focused) LocalAccentColor.current.copy(alpha = 0.12f) else Color.Transparent)
                            .focusOutline()
                            .onPreviewKeyEvent { e ->
                                if (e.key != androidx.compose.ui.input.key.Key.ButtonY) return@onPreviewKeyEvent false
                                if (e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) {
                                    menuGame = game
                                }
                                true
                            }
                            .combinedClickable(onClick = { onLaunchGame(game) }, onLongClick = { menuGame = game })
                            .padding(horizontal = com.overclocked.launcher.ui.components.canvasPx(14f), vertical = com.overclocked.launcher.ui.components.canvasPx(10f))
                            .height(com.overclocked.launcher.ui.components.canvasPx(200f)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (focused) Box(Modifier.padding(start = com.overclocked.launcher.ui.components.canvasPx(8f)).width(com.overclocked.launcher.ui.components.canvasPx(4f)).height(com.overclocked.launcher.ui.components.canvasPx(96f)).background(LocalAccentColor.current))
                        Spacer(Modifier.width(com.overclocked.launcher.ui.components.canvasPx(12f)))
                        Text("%02d".format(index + 1), style = com.overclocked.launcher.controlcenter.mono(18f, 700, LocalAccentColor.current))
                        Spacer(Modifier.width(com.overclocked.launcher.ui.components.canvasPx(16f)))
                        val art = com.overclocked.launcher.ui.components.rememberArtworkBitmap(androidx.compose.ui.platform.LocalContext.current, gameArtwork[game.id], 256)
                        Box(Modifier.size(com.overclocked.launcher.ui.components.canvasPx(108f), com.overclocked.launcher.ui.components.canvasPx(150f)).background(Color(0xFF1C1B21))) {
                            if (art != null) androidx.compose.foundation.Image(art, game.title, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                        }
                        Spacer(Modifier.width(com.overclocked.launcher.ui.components.canvasPx(18f)))
                        Column(Modifier.weight(1f)) {
                            Text(game.title, style = com.overclocked.launcher.ui.components.redesignTitle(46f, 600), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(game.system.label, style = com.overclocked.launcher.ui.components.redesignBody(26f, 500, LocalAccentColor.current), maxLines = 1)
                            Text("${played}m", style = com.overclocked.launcher.ui.components.redesignBody(22f, 500, Color(0xFF9A98A6)), maxLines = 1)
                        }
                        // HQ compat (Jan 1): all-games List badge at
                        // row end, same Variant B as console list.
                        com.overclocked.launcher.ui.components.HqCompatBadge(game)
                    }
                }
            }
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(72.dp)
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xFF121116)),
                        ),
                    ),
            )
            LaunchedEffect(listActive) { runCatching { listFocus.requestFocus() } }
        } else if (listActive) {
            val listGames = remember(games) { games.sortedBy { it.title.lowercase() } }
            androidx.compose.foundation.lazy.LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 20.dp, end = 20.dp, top = if (isGlassTheme(LocalRiftTheme.current)) com.overclocked.launcher.ui.components.canvasPx(174f) else 96.dp, bottom = bottomClearance),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(listGames, key = { it.id }) { game ->
                    val played = playtime["game:${game.id}"]?.totalMinutes ?: 0
                    com.overclocked.launcher.ui.components.GameRowCard(
                        game = game,
                        emulatorLabel = game.system.label,
                        playedMinutes = played,
                        artworkPath = gameArtwork[game.id],
                        isFavorite = game.id in com.overclocked.launcher.ui.components.LocalFavoriteGameIds.current,
                        onClick = { onLaunchGame(game) },
                        onLongClick = { menuGame = game },
                        onYPress = { menuGame = game },
                    )
                }
            }
        } else if (allGamesActive) {
            val allFocus = remember { androidx.compose.ui.focus.FocusRequester() }
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(5),
                modifier = Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = com.overclocked.launcher.ui.components.canvasPx(174f), bottom = bottomClearance),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(games.size) { index ->
                    val game = games[index]
                    Box(
                        Modifier.onPreviewKeyEvent { event ->
                            if (event.key == androidx.compose.ui.input.key.Key.ButtonY &&
                                event.type == androidx.compose.ui.input.key.KeyEventType.KeyDown &&
                                event.nativeKeyEvent.repeatCount == 0
                            ) {
                                menuGame = game
                                true
                            } else false
                        }
                    ) {
                        com.overclocked.launcher.ui.components.GameProgressCard(
                            title = game.title,
                            subtitle = game.system.label,
                            artPath = gameArtwork[game.id],
                            percent = 0,
                            focusRequester = if (index == 0) allFocus else null,
                            onClick = { detailGame = game },
                        )
                    }
                }
            }
            LaunchedEffect(allGamesActive) {
                subViewEntryClaim = { runCatching { allFocus.requestFocus(); true }.getOrDefault(false) }
                runCatching { allFocus.requestFocus() }
            }
        } else if (pickerActive && glassLibrary) {
            val pickerSystems = systemsWithGames + GameSystem.PC + GameSystem.MAC
            com.overclocked.launcher.ui.components.GamesGlassConsoles(
                systems = pickerSystems,
                games = games,
                playtime = playtime,
                consoleArtwork = consoleArtwork,
                consoleArtworkFit = consoleArtworkFit,
                gameArtwork = gameArtwork,
                gameHeroArtwork = gameHeroArtwork,
                emulatorLabelForSystem = { system ->
                    DefaultEmulators.resolveSaved(
                        consoleDefaultEmulators[system.name],
                        DefaultEmulators.installedChoices(system, EmulatorCatalog.entries, installedApps.map { it.packageName }.toSet()),
                        system.defaultEmulator,
                    ) ?: system.defaultEmulator
                },
                focusRequesters = consoleFocusRequesters,
                initialSystem = lastOpenedSystem,
                upTarget = gamesPillFocus,
                onOpen = { system ->
                    lastOpenedSystem = system
                    consoleOptionsInitially = false
                    consoleLibraryCoverFlow = false
                    overlaySystem = system
                },
                onOpenOptions = { system ->
                    lastOpenedSystem = system
                    consoleOptionsInitially = true
                    consoleLibraryCoverFlow = false
                    overlaySystem = system
                },
                onRowFocused = { system -> focusedConsoleName = system.name },
                onRegisterEntryClaim = { subViewEntryClaim = it },
            )
        } else if (pickerActive) {
            // Console Shelf picker (0.5.9): art column + console
            // rows replace the tile grid; the fixed header above
            // stays, so the panel pads clear of it.
            ConsoleShelfPicker(
                systems = systemsWithGames + GameSystem.PC + GameSystem.MAC,
                games = games,
                playtime = playtime,
                consoleArtwork = consoleArtwork,
                consoleArtworkFit = consoleArtworkFit,
                emulatorLabelForSystem = { system ->
                    DefaultEmulators.resolveSaved(
                        consoleDefaultEmulators[system.name],
                        DefaultEmulators.installedChoices(system, EmulatorCatalog.entries, installedApps.map { it.packageName }.toSet()),
                        system.defaultEmulator,
                    ) ?: system.defaultEmulator
                },
                consoleTileSpans = consoleTileSpans,
                focusRequesters = consoleFocusRequesters,
                initialFocusSystem = lastOpenedSystem,
                hiddenGames = hiddenGames,
                onUnhideGame = onUnhideGame,
                pickerSession = pickerSession,
                topPadding = if (isGlassTheme(LocalRiftTheme.current)) com.overclocked.launcher.ui.components.canvasPx(196f) else 96.dp,
                bottomClearance = if (isGlassTheme(LocalRiftTheme.current)) 8.dp else bottomClearance,
                onTileBounds = { system, rect ->
                    tileBounds = tileBounds + (system.name to rect)
                },
                onOpen = { system ->
                    lastOpenedSystem = system
                    consoleOptionsInitially = false
                    consoleLibraryCoverFlow = false
                    overlaySystem = system
                },
                onOpenOptions = { system ->
                    lastOpenedSystem = system
                    consoleOptionsInitially = true
                    consoleLibraryCoverFlow = false
                    overlaySystem = system
                },
                // Bug 17: picker row focus gains verify the
                // restore claim above.
                onRowFocused = { system -> focusedConsoleName = system.name },
                // R3 hotfix: first row Up routes to the
                // Games tab pill.
                upTarget = gamesPillFocus,
                onRegisterEntryClaim = { subViewEntryClaim = it },
                gameArtwork = gameArtwork,
                gameHeroArtwork = gameHeroArtwork,
            )
        } else if (playlistsActive && isGlassTheme(LocalRiftTheme.current)) {
            // Magazine is drawn above the shared header so the cover can
            // pass in front of the header hairline. See the overlay below.
        } else if (playlistsActive) {
            com.overclocked.launcher.ui.components.PlaylistsSection(
                games = games,
                playtime = playtime,
                gameFirstSeen = gameFirstSeen,
                playlists = playlists,
                gameArtwork = gameArtwork,
                gameHeroArtwork = gameHeroArtwork,
                gameMetadata = gameMetadata,
                userName = userName,
                selectedCollectionKey = openCollection?.key,
                onCollectionsChanged = { playlistCollections = it },
                onBack = { playlistsView = false },
                installedApps = installedApps,
                onLaunchGame = onLaunchGame,
                onOpenGame = { detailGame = it },
                onOpenCollection = { openCollection = it },
                onCloseCollection = { openCollection = null },
                onCreatePlaylist = onCreatePlaylist,
                onRenamePlaylist = onRenamePlaylist,
                onDeletePlaylist = onDeletePlaylist,
                fullPage = true,
                onRegisterEntryClaim = { subViewEntryClaim = it },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = if (isGlassTheme(LocalRiftTheme.current)) com.overclocked.launcher.ui.components.canvasPx(269f) else 96.dp)
                    .then(if (isGlassTheme(LocalRiftTheme.current)) gamesContentMotion else Modifier)
            )
        } else if (paneSubTab == LibrarySubTab.REFORGE) {
            com.overclocked.launcher.ui.components.ReforgeScreen(
                ctx = androidx.compose.ui.platform.LocalContext.current,
                onBack = { subTab = LibrarySubTab.GAMES },
                embedded = true,
                view = paneReforgeView,
                onViewChange = { reforgeView = it },
                scanRoots = listOfNotNull(parentRomFolder) + romFolders.values.flatten(),
                onRegisterEntryClaim = { subViewEntryClaim = it },
                onDetailOpenChanged = { reforgeDetailOpen = it },
            )
        } else if (isGlassTheme(LocalRiftTheme.current) && (paneSubTab == LibrarySubTab.MILESTONES || paneSubTab == LibrarySubTab.ACHIEVEMENTS)) {
            // These pages own a weighted card grid. Nesting that grid in a
            // LazyVerticalGrid item gives it unbounded height, so the cards
            // measure to zero while the stats above them still draw.
            val config = androidx.compose.ui.platform.LocalConfiguration.current
            val pageScale = min(config.screenWidthDp / 1920f, config.screenHeightDp / 1080f)
            CompositionLocalProvider(com.overclocked.launcher.ui.components.LocalCanvasScale provides pageScale) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(top = com.overclocked.launcher.ui.components.canvasPx(269f)),
            ) {
                if (paneSubTab == LibrarySubTab.MILESTONES) {
                    com.overclocked.launcher.ui.components.MilestonesTab(
                        playtime = playtime,
                        games = games,
                        beatenGameIds = beatenGameIds,
                        gameArtwork = gameArtwork,
                        gameHeroArtwork = gameHeroArtwork,
                        gameLogoArtwork = gameLogoArtwork,
                        milestoneStates = milestoneStates,
                        capturesCount = milestoneCapturesCount,
                        comebackGameIds = milestoneComebackGames,
                        gameFirstSeen = gameFirstSeen,
                        trackingStartMs = milestoneTrackingStartMs,
                        onRequestCapturesAccess = onRequestCapturesAccess,
                        onRegisterEntryClaim = { subViewEntryClaim = it },
                        onOpenAccounts = onOpenAccounts,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    com.overclocked.launcher.ui.components.AchievementsTab(
                        games = games,
                        gameArtwork = gameArtwork,
                        gameHeroArtwork = gameHeroArtwork,
                        gameLogoArtwork = gameLogoArtwork,
                        playtime = playtime,
                        focusGameId = achievementsFocusGameId,
                        onFocusConsumed = onAchievementsFocusConsumed,
                        onRegisterEntryClaim = { subViewEntryClaim = it },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            }
        }
        }
        if (!glassLibrary) {
        LazyVerticalGrid(
            state = libraryGridState,
            columns = GridCells.Fixed(gridColumns.coerceIn(3, 8)),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            // B65: the top clears the fixed status bar (~50dp) plus
            // the fixed tabs row below it — 146dp on the Games tab
            // (tall playlist cards), 96dp when the row is just the
            // pill (Milestones / Achievements / empty library).
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 20.dp, end = 20.dp, top = if (isGlassTheme(LocalRiftTheme.current)) com.overclocked.launcher.ui.components.canvasPx(174f) else 96.dp, bottom = 20.dp)
        ) {
            // v0.4.5 (wave 1): the Milestones page — the second tab
            // inside this page. The Games page below stays untouched.
            if (subTab == LibrarySubTab.MILESTONES) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    com.overclocked.launcher.ui.components.MilestonesTab(
                        playtime = playtime,
                        games = games,
                        beatenGameIds = beatenGameIds,
                        gameArtwork = gameArtwork,
                        gameHeroArtwork = gameHeroArtwork,
                        gameLogoArtwork = gameLogoArtwork,
                        milestoneStates = milestoneStates,
                        capturesCount = milestoneCapturesCount,
                        comebackGameIds = milestoneComebackGames,
                        gameFirstSeen = gameFirstSeen,
                        trackingStartMs = milestoneTrackingStartMs,
                        onRequestCapturesAccess = onRequestCapturesAccess,
                        onRegisterEntryClaim = { subViewEntryClaim = it },
                        onOpenAccounts = onOpenAccounts,
                    )
                }
            } else if (subTab == LibrarySubTab.ACHIEVEMENTS) {
                // B62: the Achievements page — the third tab. The RA
                // sets live here (one row per game, resolved by ROM
                // hash); Milestones stays exactly as it was.
                item(span = { GridItemSpan(maxLineSpan) }) {
                    com.overclocked.launcher.ui.components.AchievementsTab(
                        games = games,
                        gameArtwork = gameArtwork,
                        gameHeroArtwork = gameHeroArtwork,
                        gameLogoArtwork = gameLogoArtwork,
                        playtime = playtime,
                        focusGameId = achievementsFocusGameId,
                        onFocusConsumed = onAchievementsFocusConsumed,
                        onRegisterEntryClaim = { subViewEntryClaim = it }
                    )
                }
                // Dock clearance, same as the Games page footer, so the dock never
                // covers the last Achievements card or row.
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Spacer(modifier = Modifier.height(bottomClearance))
                }
            } else {
            // Playlist V3: the Playlists view is hoisted above
            // (playlistsActive branch); the grid keeps the
            // console tiles for the Console view.

            // Parent ROM folder (v0.1.3, item 12): ONE tap. Pick one folder
            // and every console subfolder inside it is detected and linked
            // automatically — standard ES-DE layout (ps2, psp, switch, gc,
            // wii, psx, n64, gba, nds, 3ds, dreamcast, saturn).
            // v0.1.8, item 14: this card shows ONLY when no ROM folder
            // (parent or per-console) is linked at all. Once any folder
            // is linked it disappears entirely — changing the folder is
            // done from Settings, never here — and it comes back if
            // every folder is later unlinked.
            if (parentRomFolder == null && linkedSystems.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = tileCardColor()), border = com.overclocked.launcher.ui.theme.TileBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Link your ROM folder", style = OverclockedTypography.titleMedium, color = OverclockedColors.TextPrimary)
                            Text(
                                "Point to one big ROM folder once. Consoles are detected from its subfolders.",
                                style = OverclockedTypography.bodyMedium,
                                color = OverclockedColors.TextMuted
                            )
                        }
                        DriveModeChip(
                            label = "Link your ROM folder",
                            selected = false,
                            leadingIcon = com.overclocked.launcher.controlcenter.CcIcons.Disk,
                            leadingIconTint = accent,
                            onClick = onPickParentFolder
                        )
                    }
                }
            }
            }

            if (linkedSystems.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = tileCardColor()), border = com.overclocked.launcher.ui.theme.TileBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .focusRequester(emptyCardFocus)
                            .focusOutline(16.dp)
                            .focusable()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                if (romStorageWaiting) "Waiting for storage…" else "No ROM folders linked yet",
                                style = OverclockedTypography.titleMedium,
                                color = OverclockedColors.TextPrimary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                if (romStorageWaiting) {
                                    "Your ROM folder is linked, but its storage isn't ready yet " +
                                        "(the SD card can take a bit to mount after a restart). " +
                                        "Your library is kept as-is and will refresh on its own. " +
                                        "no need to relink anything."
                                } else {
                                    "Link one parent ROM folder above and its subfolders are matched " +
                                        "to systems automatically. The standard ES-DE layout, one " +
                                        "subfolder per system. The library is built from the scan; " +
                                        "titles come from the filenames, and artwork comes from the " +
                                        "SteamGridDB scrape in Settings once a key is set."
                                },
                                style = OverclockedTypography.bodyMedium,
                                color = OverclockedColors.TextMuted
                            )
                        }
                    }
                }
            } else if (systemsWithGames.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = tileCardColor()), border = com.overclocked.launcher.ui.theme.TileBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .focusRequester(emptyCardFocus)
                            .focusOutline(16.dp)
                            .focusable()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                if (romStorageWaiting) "Waiting for storage…" else "Folders linked, no games found yet",
                                style = OverclockedTypography.titleMedium,
                                color = OverclockedColors.TextPrimary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                if (romStorageWaiting) {
                                    "Your ROM folder is linked, but its storage isn't ready yet " +
                                        "(the SD card can take a bit to mount after a restart). " +
                                        "The library will refresh on its own. No need to relink anything."
                                } else {
                                    "Your linked folders contain no game files the launcher recognises. " +
                                        "Check the folder contents, or tap Rescan above."
                                },
                                style = OverclockedTypography.bodyMedium,
                                color = OverclockedColors.TextMuted
                            )
                        }
                    }
                }
            } else {
                // Round 2: no "Consoles" heading and no "Y or hold"
                // hint — the tab already says where you are and the
                // controller hints already show Y for the menu, so
                // the console tiles start right under the header.
                // Compact square console tiles. Tap opens the console's
                // games in a pop-up overlay; long-press opens that
                // console's settings (default emulator, drive mode,
                // ROM folder, artwork). Tiles show the console's
                // custom / scraped artwork when set (v0.1.5, item 19).
                items(
                    // v0.3.4: Steam / PC is a real folder now, laid out like a console.
                    systemsWithGames + GameSystem.PC + GameSystem.MAC,
                    key = { it.name },
                    contentType = { "platform" },
                    // v0.1.9, item 2: a console tile's width is its
                    // column span (1–3). The grid itself is fixed
                    // columns, so whole columns are the only width
                    // steps a tile can take — 1 column is the floor.
                    span = {
                        GridItemSpan(
                            (consoleTileSpans[it.name] ?: 1).coerceIn(1, 3)
                        )
                    }
                ) { system ->
                    val systemGames = games.filter { it.system == system }
                    val span = (consoleTileSpans[system.name] ?: 1).coerceIn(1, 3)
                    val showCount = showGameCounts
                    val context = LocalContext.current
                    val art = rememberArtworkBitmap(context, consoleArtwork[system.name])
                    // v0.1.9, item 5: the label lives UNDERNEATH the
                    // box by default (it used to hover centred over
                    // the middle of the tile), or in a corner of the
                    // box when the Settings choice says so.
                    Column(modifier = Modifier.fillMaxWidth()) {
                        val tileFocusRequester = remember(system.name) {
                            consoleFocusRequesters.getOrPut(system.name) { androidx.compose.ui.focus.FocusRequester() }
                        }
                        Card(
                            shape = com.overclocked.launcher.ui.theme.themeTileShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                // A wide tile stays the same height as
                                // a 1-column tile: the aspect follows
                                // the span.
                                .aspectRatio(span.toFloat())
                                .clip(com.overclocked.launcher.ui.theme.themeTileShape(12.dp))
                                .then(if (com.overclocked.launcher.ui.theme.themeBaseId() == "cyber") Modifier.cyberGlitchSafe() else Modifier)
                                .focusRequester(tileFocusRequester)
                                // v0.4.0 (31): Y on a highlighted folder opens the same menu as press and hold.
                                .onPreviewKeyEvent { e ->
                                    if (e.key != androidx.compose.ui.input.key.Key.ButtonY) return@onPreviewKeyEvent false
                                    if (e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) {
                                        // Note 4: Y on a console tile =
                                        // console options.
                                        libFocusLog("Y on grid console ${system.name} -> console options")
                                        lastOpenedSystem = system
                                        consoleOptionsInitially = true
                                        overlaySystem = system
                                    }
                                    true
                                }
                                .focusOutline()
                                // Bug 17: report focus gains so the
                                // grid-entry claim can verify.
                                .onFocusChanged {
                                    if (it.isFocused) focusedConsoleName = system.name
                                    else if (focusedConsoleName == system.name) focusedConsoleName = null
                                }
                                .combinedClickable(
                                    onClick = {
                                        lastOpenedSystem = system
                                        consoleOptionsInitially = false
                                        consoleLibraryCoverFlow = false
                                        overlaySystem = system
                                    },
                                    onLongClick = {
                                        lastOpenedSystem = system
                                        consoleOptionsInitially = true
                                        overlaySystem = system
                                    }
                                )
                                .onGloballyPositioned {
                                    tileBounds = tileBounds + (system.name to it.boundsInRoot())
                                },
                            colors = CardDefaults.cardColors(containerColor = tileCardColor()), border = com.overclocked.launcher.ui.theme.TileBorder
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                if (art != null) {
                                    // v0.1.8, item 12b: the console tile's
                                    // art honors its own fit (Fill / Fit +
                                    // zoom), set from its settings sheet.
                                    com.overclocked.launcher.ui.components.ArtworkImage(
                                        bitmap = art,
                                        fit = consoleArtworkFit[system.name]
                                            ?: com.overclocked.launcher.data.ArtworkFit.DEFAULT,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    // v0.2.2, item 33: NO full-tile matte
                                    // overlay any more — the old 0.45
                                    // black scrim dulled HD art. Text
                                    // over the art stays legible via a
                                    // shadow on the text itself (below),
                                    // not a scrim over the picture.
                                } else {
                                    // v0.3.0: no artwork yet = the redesign's
                                    // brand-colored tile with the console name.
                                    com.overclocked.launcher.ui.components.PackIconImage(system = system, modifier = Modifier.fillMaxSize()) {
                                        ConsolePlaceholder(system)
                                    }
                                }
                                if (showCount && labelPosition == ConsoleLabelPosition.UNDERNEATH) {
                                    CountBadge("${systemGames.size} games", Modifier.align(Alignment.BottomStart).padding(8.dp))
                                }
                                if (labelPosition == ConsoleLabelPosition.CORNER) {
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(10.dp)
                                    ) {
                                        // v0.2.2, item 33: the label sits
                                        // straight on the art now (no
                                        // scrim), so it carries its own
                                        // shadow for legibility.
                                        Text(
                                            system.label,
                                            style = OverclockedTypography.titleMedium.copy(
                                                shadow = Shadow(
                                                    color = Color.Black.copy(alpha = 0.75f),
                                                    offset = Offset(0f, 2f),
                                                    blurRadius = 6f
                                                )
                                            ),
                                            color = OverclockedColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        // v0.1.9, item 6: the count
                                        // hides per system when its
                                        // toggle is off.
                                        if (showCount) {
                                            Text(
                                                "${systemGames.size} games",
                                                style = OverclockedTypography.labelSmall.copy(
                                                    shadow = Shadow(
                                                        color = Color.Black.copy(alpha = 0.75f),
                                                        offset = Offset(0f, 2f),
                                                        blurRadius = 6f
                                                    )
                                                ),
                                                color = OverclockedColors.TextMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (labelPosition == ConsoleLabelPosition.UNDERNEATH) {
                            Spacer(modifier = Modifier.height(6.dp))
                            // v0.3.0: the count moved onto the tile as a badge.
                            Text(
                                system.label,
                                style = com.overclocked.launcher.controlcenter.sans(13f, 700, OverclockedColors.TextPrimary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // Footer: hidden games, per-console linking in Settings, dock clearance.
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Spacer(modifier = Modifier.height(8.dp))
                    if (hiddenGames.isNotEmpty()) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = tileCardColor()), border = com.overclocked.launcher.ui.theme.TileBorder,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Hidden games (${hiddenGames.size})",
                                        style = OverclockedTypography.titleMedium,
                                        color = OverclockedColors.TextPrimary
                                    )
                                    TextButton(
                                        onClick = { hiddenToggled = true; showHidden = !showHidden },
                                        modifier = Modifier.focusRequester(showHiddenFocus)
                                    ) {
                                        Text(
                                            if (showHidden) "Hide" else "Show",
                                            style = OverclockedTypography.labelMedium,
                                            color = accent
                                        )
                                    }
                                }
                                // Note 3: hidden rows compose only
                                // while shown (unfocusable collapsed).
                                if (showHidden) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    hiddenGames.forEachIndexed { index, game ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                game.title,
                                                style = OverclockedTypography.bodyLarge,
                                                color = OverclockedColors.TextPrimary,
                                                modifier = Modifier.weight(1f)
                                            )
                                            TextButton(
                                                onClick = { unhideFocusPending = true; onUnhideGame(game) },
                                                modifier = if (index == 0) Modifier.focusRequester(firstHiddenFocus) else Modifier
                                            ) {
                                                Text("Unhide", style = OverclockedTypography.labelMedium, color = accent)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    // v0.1.10, item 8: the manage-folders entry shows
                    // ONLY while no ROM folder is assigned yet — the
                    // way in for first-time setup, next to the "Link
                    // your ROM folder" card above. Once any folder is
                    // linked it disappears entirely; folder management
                    // lives in Settings from then on.
                    if (parentRomFolder == null && linkedSystems.isEmpty()) {
                        TextButton(onClick = onOpenSettings) {
                            Text(
                                "Manage folders in Settings → ROM folders",
                                style = OverclockedTypography.labelMedium,
                                color = accent
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(bottomClearance))
                }
            }
            } // end of the Games page (v0.4.5)
        }
        }

        // B65: the header row is FIXED now, not a scrolling grid
        // item — the "Game Library" title lives in the top bar
        // (MainActivity) and this row sits just below it, so the
        // consoles start higher and more fit on screen. Same B64
        // layout: the Games/Milestones/Achievements pill at the far
        // left, playlist filters taking the rest of the row.
        // B66: the solid background B65 gave this row is gone — it
        // read as one big black bar across the top with the top bar
        // above it. Same fade the homepage top bar uses instead
        // (TopBarScrim): dark at the top, fading to transparent at
        // the row's bottom edge, so the consoles fade in underneath
        // instead of sliding under a solid band. Row position and
        // padding are unchanged.
        // B67: the fade was still too tall — it ran the full height
        // of this row and reached into the pill/filters row. Now
        // the scrim lives ONLY on a 52dp strip above the tabs (the
        // same extent as the home top bar's fade); the tabs row
        // itself sits on the plain background with no fade over it.
        // Total height is unchanged, so nothing below moves.
        // B68: the strip is GONE — root cause of the library top
        // still reading darker than Home. The top bar in
        // MainActivity already draws TopBarScrim over its own
        // height, exactly as on Home; this strip drew the SAME
        // gradient a second time directly below it, so the top
        // had two stacked dark bands (dark → fade → dark again →
        // fade) — the visible "slide in" Chris saw. A plain 52dp
        // spacer keeps the tabs row at the exact same Y; the only
        // fade left is the top bar's own, byte-identical to Home.
        // Hidden while a Cover Flow detail or the Shelf Shift
        // detail takes over the screen.
        // R3 hotfix (Dec 20, R3-4): the library draws its
        // own 56dp top scrim UNDER the header (MainActivity
        // drops the top bar's scrim on this screen while
        // no detail takeover is up), so the tab pills
        // render bright above the fade instead of sitting
        // dimmed beneath the bar's shadow. Scrolling
        // content still fades under the status bar.
        if (!coverDetailOpen && !shelfOpen && overlaySystem == null && !isGlassTheme(LocalRiftTheme.current)) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .height(56.dp)
                    .background(com.overclocked.launcher.ui.components.TopBarScrim)
            )
        }
        val useCombinedTabs = isGlassTheme(LocalRiftTheme.current)
        if ((!coverDetailOpen || glassLibrary) && !shelfOpen && useCombinedTabs && (overlaySystem == null || !consoleOptionsOpen && !consoleOptionsInitially)) {
            val overlayEmu = overlaySystem?.let { system ->
                DefaultEmulators.resolveSaved(
                    consoleDefaultEmulators[system.name],
                    DefaultEmulators.installedChoices(system, EmulatorCatalog.entries, installedApps.map { it.packageName }.toSet()),
                    system.defaultEmulator,
                ) ?: system.defaultEmulator
            } ?: ""
            val header = com.overclocked.launcher.ui.components.gamesTabHeaderModel(
                subTab = subTab,
                playlistsView = playlistsView,
                libraryViewMode = libraryViewMode,
                overlaySystem = overlaySystem,
                games = games,
                systems = systemsWithGames + GameSystem.PC + GameSystem.MAC,
                playtime = playtime,
                foldersLinked = overlaySystem?.let { romFolders[it.name].orEmpty().size } ?: 0,
                emulator = overlayEmu,
                playlistCount = playlists.size,
                playlistGames = playlistHeader.games,
                playlistMinutes = playlistHeader.minutes,
                playlistLastPlayed = playlistHeader.lastPlayed,
                playlistIssue = playlistHeader.issue,
                playlistAuto = playlistHeader.auto,
                playlistOpen = playlistHeader.open,
                favoritesIssue = playlistHeader.favorites,
            )
            com.overclocked.launcher.ui.components.GamesSharedChrome(
                section = gamesSection,
                view = if (subTab == LibrarySubTab.REFORGE) {
                    if (reforgeView == "Cover Flow") 1 else 0
                } else gamesView,
                reforgeViews = subTab == LibrarySubTab.REFORGE,
                title = header.title,
                subtitle = header.subtitle,
                counts = header.counts,
                hints = if (coverDetailOpen && glassLibrary) {
                    listOf("A" to "Launch", "B" to "Back to Cover Flow", "Y" to "Options")
                } else if (reforgeDetailOpen) {
                    listOf("A" to "Download", "B" to "Back", "X" to "Source")
                } else header.hints,
                onSection = { index ->
                    subTab = when (index) {
                        1 -> LibrarySubTab.REFORGE
                        2 -> LibrarySubTab.MILESTONES
                        3 -> LibrarySubTab.ACHIEVEMENTS
                        else -> LibrarySubTab.GAMES
                    }
                },
                onView = { index ->
                    if (subTab == LibrarySubTab.REFORGE) {
                        reforgeView = if (index == 1) "Cover Flow" else "Grid"
                        return@GamesSharedChrome
                    }
                    subTab = LibrarySubTab.GAMES
                    overlaySystem = null
                    when (index) {
                        1 -> { playlistsView = false; onLibraryViewModeSelected(GamesViewMode.LIST) }
                        2 -> { playlistsView = false; onLibraryViewModeSelected(GamesViewMode.COVER_FLOW) }
                        3 -> playlistsView = true
                        else -> { playlistsView = false; onLibraryViewModeSelected(GamesViewMode.GRID) }
                    }
                },
                onDown = { claimEntry() },
                sectionFocus = gamesPillFocus,
                viewFocus = consolePillFocus,
                tightCounts = playlistsView && subTab == LibrarySubTab.GAMES,
                headerHidden = (coverDetailOpen && glassLibrary) || reforgeDetailOpen,
                sortLabel = libraryViewMode == GamesViewMode.COVER_FLOW && subTab == LibrarySubTab.GAMES && !playlistsView,
                hintProgress = { coverDetailMotion },
                hintClosing = coverDetailClosing,
                detailHints = if (glassLibrary) listOf("A" to "Launch", "B" to "Back to Cover Flow", "Y" to "Options") else null,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
        if (playlistsActive && useCombinedTabs && !coverDetailOpen && !shelfOpen && overlaySystem == null) {
            com.overclocked.launcher.ui.components.GamesPlaylistsMagazine(
                games = games,
                playtime = playtime,
                playlists = playlists,
                installedApps = installedApps,
                gameArtwork = gameArtwork,
                gameHeroArtwork = gameHeroArtwork,
                userName = userName,
                onHeader = { playlistHeader = it },
                onOpenGame = { detailGame = it },
                onLaunchGame = onLaunchGame,
                onNewPlaylist = { onCreatePlaylist("New playlist") },
                onOptions = { game -> if (game != null) menuGame = game },
                onBack = { playlistsView = false },
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (!coverDetailOpen && !shelfOpen && overlaySystem == null && false && useCombinedTabs) {
            val switcherVisible = subTab == LibrarySubTab.GAMES && games.isNotEmpty()
            val pickerTargetName = (lastOpenedSystem?.takeIf { it in systemsWithGames }
                ?: systemsWithGames.firstOrNull())?.name
            val pickerTargetFocus = remember(pickerTargetName, subTab, coverFlowActive, playlistsActive, systemsWithGames.size) {
                if (subTab == LibrarySubTab.GAMES && !coverFlowActive && !playlistsActive && systemsWithGames.isNotEmpty()) {
                    pickerTargetName?.let {
                        consoleFocusRequesters.getOrPut(it) {
                            androidx.compose.ui.focus.FocusRequester()
                        }
                    }
                } else null
            }
            val viewSelected = when {
                playlistsView -> 3
                libraryViewMode == GamesViewMode.LIST -> 1
                libraryViewMode == GamesViewMode.COVER_FLOW -> 2
                else -> 0
            }
            com.overclocked.launcher.ui.components.LibraryCombinedTabRow(
                primaryLabels = LibrarySubTab.entries.map { it.label },
                primarySelected = LibrarySubTab.entries.indexOf(subTab).coerceAtLeast(0),
                onPrimarySelected = { subTab = LibrarySubTab.entries[it] },
                viewLabels = listOf("Console", "List", "Cover Flow", "Playlists"),
                viewSelected = viewSelected,
                viewVisible = switcherVisible,
                onViewSelected = { index ->
                    when (index) {
                        0 -> { playlistsView = false; onLibraryViewModeSelected(GamesViewMode.GRID) }
                        1 -> { playlistsView = false; onLibraryViewModeSelected(GamesViewMode.LIST) }
                        2 -> { playlistsView = false; onLibraryViewModeSelected(GamesViewMode.COVER_FLOW) }
                        else -> playlistsView = true
                    }
                },
                primaryFocusRequester = gamesPillFocus,
                viewFocusRequester = consolePillFocus,
                downTarget = pickerTargetFocus,
                trailing = if (subTab != LibrarySubTab.GAMES) {
                    {
                        val pillAccent = LocalAccentColor.current
                        Row(
                            Modifier
                                .background(pillAccent.copy(alpha = 0.17f), RoundedCornerShape(999.dp))
                                .border(1.dp, pillAccent.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 15.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(Modifier.size(9.dp).background(pillAccent, CircleShape))
                            Text(
                                "%,d".format(java.util.Locale.US, headerTotalPoints),
                                style = com.overclocked.launcher.controlcenter.sans(14f, 800, OverclockedColors.TextPrimary),
                                maxLines = 1
                            )
                            Text(
                                "Rift points",
                                style = com.overclocked.launcher.controlcenter.sans(12f, 600, OverclockedColors.TextMuted),
                                maxLines = 1
                            )
                        }
                    }
                } else null,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .fillMaxWidth()
                    .padding(
                        start = com.overclocked.launcher.ui.components.canvasPx(572f),
                        top = com.overclocked.launcher.ui.components.canvasPx(116f),
                        end = com.overclocked.launcher.ui.components.canvasPx(52f)
                    )
            )
        }
        if (!coverDetailOpen && !shelfOpen && overlaySystem == null && !useCombinedTabs) {
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
        ) {
            // R3 hotfix (Dec 20, R3-2/3/6): two header
            // rows. Row 1 keeps the tab pills in the
            // top-bar band (R2 Bug 10) but compact and
            // inside the 22.5% art column (R3-3). Row 2
            // restores the view switcher / points pill
            // below the status bar (R3-2 — #173 lifted
            // it behind the status pill). Content top
            // paddings are back to 96dp to clear both
            // rows. Pill D-pad routes are explicit
            // (R3-6): Down from any tab pill lands on
            // the console list, Right off the last pill
            // reaches the switcher instead of dropping
            // to the dock.
            val pickerTargetName = (lastOpenedSystem?.takeIf { it in systemsWithGames }
                ?: systemsWithGames.firstOrNull())?.name
            val pickerTargetFocus = remember(pickerTargetName, subTab, coverFlowActive, playlistsActive, systemsWithGames.size) {
                if (subTab == LibrarySubTab.GAMES && !coverFlowActive && !playlistsActive && systemsWithGames.isNotEmpty()) {
                    pickerTargetName?.let {
                        consoleFocusRequesters.getOrPut(it) {
                            androidx.compose.ui.focus.FocusRequester()
                        }
                    }
                } else null
            }
            val switcherVisible = (subTab == LibrarySubTab.GAMES && games.isNotEmpty()) || subTab == LibrarySubTab.REFORGE
            Spacer(
                Modifier
                    .fillMaxWidth()
                    .height(8.dp)
            )
            Box(
                Modifier
                    .fillMaxWidth(0.225f)
                    .padding(start = 20.dp, end = 4.dp)
            ) {
            // Note 1: tab chips are real focus stops — D-pad /
            // stick movement is free between the tab rows and
            // the consoles/games below, with no dead zones.
            com.overclocked.launcher.ui.components.SegTrack {
                com.overclocked.launcher.ui.components.SegPill(
                    "Games", subTab == LibrarySubTab.GAMES,
                    onClick = { subTab = LibrarySubTab.GAMES },
                    compact = true,
                    focusRequester = gamesPillFocus,
                    focusProperties = { pickerTargetFocus?.let { down = it } }
                )
                com.overclocked.launcher.ui.components.SegPill(
                    "ReFORGE", subTab == LibrarySubTab.REFORGE,
                    onClick = { subTab = LibrarySubTab.REFORGE },
                    compact = true,
                    focusProperties = { pickerTargetFocus?.let { down = it } }
                )
                com.overclocked.launcher.ui.components.SegPill(
                    "Milestones", subTab == LibrarySubTab.MILESTONES,
                    onClick = { subTab = LibrarySubTab.MILESTONES },
                    compact = true,
                    focusProperties = { pickerTargetFocus?.let { down = it } }
                )
                com.overclocked.launcher.ui.components.SegPill(
                    "Achievements", subTab == LibrarySubTab.ACHIEVEMENTS,
                    onClick = { subTab = LibrarySubTab.ACHIEVEMENTS },
                    compact = true,
                    focusProperties = {
                        pickerTargetFocus?.let { down = it }
                        right = if (switcherVisible) consolePillFocus
                            else androidx.compose.ui.focus.FocusRequester.Cancel
                    }
                )
            }
            }
            Spacer(
                Modifier
                    .fillMaxWidth()
                    .height(14.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 32.dp)
                    .padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
            Spacer(modifier = Modifier.weight(1f))
            if (subTab == LibrarySubTab.MILESTONES || subTab == LibrarySubTab.ACHIEVEMENTS) {
                // Mockup B: the right end of the tab row always has
                // a job — on the progress tabs it is the Rift
                // points pill (total only; the breakdown lives in
                // the Milestones overall card).
                val pillAccent = com.overclocked.launcher.ui.theme.LocalAccentColor.current
                Row(
                    Modifier
                        .background(pillAccent.copy(alpha = 0.17f), RoundedCornerShape(999.dp))
                        .border(1.dp, pillAccent.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 15.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(Modifier.size(9.dp).background(pillAccent, CircleShape))
                    Text(
                        "%,d".format(java.util.Locale.US, headerTotalPoints),
                        style = com.overclocked.launcher.controlcenter.sans(14f, 800, OverclockedColors.TextPrimary),
                        maxLines = 1
                    )
                    Text(
                        "Rift points",
                        style = com.overclocked.launcher.controlcenter.sans(12f, 600, OverclockedColors.TextMuted),
                        maxLines = 1
                    )
                }
            }
            if (subTab == LibrarySubTab.REFORGE) {
                com.overclocked.launcher.ui.components.SegTrack {
                    com.overclocked.launcher.ui.components.SegPill(
                        "Grid", reforgeView == "Grid",
                        onClick = { reforgeView = "Grid" },
                        focusRequester = consolePillFocus,
                        focusProperties = { left = gamesPillFocus }
                    )
                    com.overclocked.launcher.ui.components.SegPill(
                        "Cover Flow", reforgeView == "Cover Flow",
                        onClick = { reforgeView = "Cover Flow" },
                        focusProperties = {
                            right = androidx.compose.ui.focus.FocusRequester.Cancel
                        }
                    )
                }
            }
            if (subTab == LibrarySubTab.GAMES && games.isNotEmpty()) {
                // 0.5.6 library polish (option B): Console / Cover
                // Flow / Playlists view toggle. Playlists used to
                // live in this header row (B63), which made the
                // Games header taller than Milestones/Achievements
                // and the tab bar jumped between tabs. Now the bar
                // is pinned at one height and Playlists is its
                // own view below it.
                com.overclocked.launcher.ui.components.SegTrack {
                    com.overclocked.launcher.ui.components.SegPill(
                        "Console", !playlistsView && libraryViewMode == GamesViewMode.GRID,
                        onClick = { playlistsView = false; onLibraryViewModeSelected(GamesViewMode.GRID) },
                        // R3 hotfix (R3-6): Left returns
                        // to the tab pills, Down lands
                        // on the console list.
                        focusRequester = consolePillFocus,
                        focusProperties = {
                            left = gamesPillFocus
                            pickerTargetFocus?.let { down = it }
                        }
                    )
                    com.overclocked.launcher.ui.components.SegPill(
                        "List", !playlistsView && libraryViewMode == GamesViewMode.LIST,
                        onClick = { playlistsView = false; onLibraryViewModeSelected(GamesViewMode.LIST) }
                    )
                    com.overclocked.launcher.ui.components.SegPill(
                        "Cover Flow", !playlistsView && libraryViewMode == GamesViewMode.COVER_FLOW,
                        onClick = { playlistsView = false; onLibraryViewModeSelected(GamesViewMode.COVER_FLOW) }
                    )
                    com.overclocked.launcher.ui.components.SegPill(
                        "Playlists", playlistsView,
                        onClick = { playlistsView = true },
                        // R3 hotfix (R3-6): Right off
                        // the switcher's end clamps
                        // instead of dropping to the
                        // dock.
                        focusProperties = {
                            right = androidx.compose.ui.focus.FocusRequester.Cancel
                        }
                    )
                }
            }
            }
        }
        }

        } // end focus-gated library layer (Note 9)

        // Console Shelf detail (0.5.9, Variant A): opening a
        // console lands on the merged games-first screen —
        // shared games body + setup rail; Y on a game opens
        // Shelf Shift V2, setup rows open console options.
        overlaySystem?.let { system ->
            val glassConsole = isGlassTheme(LocalRiftTheme.current) && !consoleOptionsInitially && !consoleOptionsOpen
            if (glassConsole) {
                val pickerSystems = systemsWithGames + GameSystem.PC + GameSystem.MAC
                val systemEmulator = com.overclocked.launcher.data.DefaultEmulators.resolveSaved(
                    consoleDefaultEmulators[system.name],
                    DefaultEmulators.installedChoices(system, EmulatorCatalog.entries, installedApps.map { it.packageName }.toSet()),
                    system.defaultEmulator,
                ) ?: system.defaultEmulator
                com.overclocked.launcher.ui.components.GamesGlassConsolePage(
                    systems = pickerSystems,
                    system = system,
                    games = games,
                    playtime = playtime,
                    consoleArtwork = consoleArtwork,
                    consoleArtworkFit = consoleArtworkFit,
                    gameArtwork = gameArtwork,
                    gameHeroArtwork = gameHeroArtwork,
                    gameLogoArtwork = gameLogoArtwork,
                    emulatorLabelForSystem = { item ->
                        DefaultEmulators.resolveSaved(
                            consoleDefaultEmulators[item.name],
                            DefaultEmulators.installedChoices(item, EmulatorCatalog.entries, installedApps.map { it.packageName }.toSet()),
                            item.defaultEmulator,
                        ) ?: item.defaultEmulator
                    },
                    foldersLinked = romFolders[system.name].orEmpty().size,
                    driveMode = consoleDriveModes[system.name],
                    tileSpan = (consoleTileSpans[system.name] ?: 1).coerceIn(1, 3),
                    emulator = systemEmulator,
                    sortMode = sortMode,
                    artMode = artMode,
                    viewMode = consoleGamesLayout.label,
                    onSort = { sortMode = it },
                    onArt = { artMode = it },
                    onView = { label ->
                        GamesViewMode.entries.firstOrNull { it.label == label }?.let(onConsoleGamesLayoutSelected)
                    },
                    onSwitchConsole = { next ->
                        lastOpenedSystem = next
                        overlaySystem = next
                    },
                    onLaunch = onLaunchGame,
                    onDetails = { game -> fullDetailGame = game },
                    onOpenOptions = { consoleOptionsOpen = true },
                    onPickFolder = {
                        when {
                            system.isRomSystem -> onPickFolder(system)
                            system == GameSystem.MAC -> onOpenMachlator()
                            else -> onAddPcGame()
                        }
                    },
                    onClose = {
                        overlaySystem = null
                        consoleOptionsInitially = false
                        consoleOptionsOpen = false
                        consoleLibraryCoverFlow = false
                    },
                )
                return@let
            }
            val systemGames = games.filter { it.system == system }
            val shelfChoices = rememberInstalledEmulatorChoices(system, installedApps)
            val switch2Choices = if (system == GameSystem.SWITCH) {
                rememberInstalledEmulatorChoices(system, installedApps, hubLabel = "Switch 2")
            } else emptyList()
            val systemEmulator = com.overclocked.launcher.data.DefaultEmulators.resolveSaved(
                consoleDefaultEmulators[system.name], shelfChoices, system.defaultEmulator,
            ) ?: system.defaultEmulator
            val switch2Emulator = com.overclocked.launcher.data.DefaultEmulators.resolveSaved(
                consoleDefaultEmulators[com.overclocked.launcher.data.Switch2Support.DEFAULT_KEY],
                switch2Choices,
                com.overclocked.launcher.data.Switch2Support.BUILT_IN_DEFAULT,
            ) ?: com.overclocked.launcher.data.Switch2Support.BUILT_IN_DEFAULT
            ConsoleShelfDetail(
                emulatorChoices = shelfChoices,
                switch2EmulatorLabel = switch2Emulator,
                switch2EmulatorChoices = switch2Choices,
                onSwitch2EmulatorSelected = onSwitch2DefaultEmulatorSelected,
                onSwitchBothEmulatorSelected = onSwitchBothDefaultEmulatorSelected,
                onSwitchBothEmulatorCleared = onSwitchBothDefaultEmulatorCleared,
                consoleDefaults = consoleDefaultEmulators,
                installedApps = installedApps,
                onOpenDownloads = { onOpenDownloadsForConsole(system) },
                system = system,
                games = systemGames,
                playtime = playtime,
                gameArtwork = gameArtwork,
                gameHeroArtwork = gameHeroArtwork,
                gameFirstSeen = gameFirstSeen,
                beatenGameIds = beatenGameIds,
                emulatorLabel = systemEmulator,
                folders = romFolders[system.name].orEmpty(),
                driveMode = consoleDriveModes[system.name],
                tileSpan = (consoleTileSpans[system.name] ?: 1).coerceIn(1, 3),
                artworkPath = consoleArtwork[system.name],
                artworkFit = consoleArtworkFit[system.name]
                    ?: com.overclocked.launcher.data.ArtworkFit.DEFAULT,
                droidDeckFolderLinked = droidDeckFolderLinked,
                initialOptions = consoleOptionsInitially,
                suspended = shelfOpen || fullDetailGame != null || menuGame != null,
                libraryCoverFlow = consoleLibraryCoverFlow,
                onLaunchGame = onLaunchGame,
                onYPressGame = { game ->
                    libFocusLog("Y on game ${game.id} in ${system.name} -> game menu")
                    menuGame = game
                },
                onLongPressGame = { game -> menuGame = game },
                focusedGameId = lastFocusedGameId,
                onReportCompat = onReportCompat,
                onEmulatorSelected = { emulator ->
                    onConsoleDefaultEmulatorSelected(system, emulator)
                },
                onDriveModeSelected = { mode ->
                    onConsoleDriveModeSelected(system, mode)
                },
                onTileSpanSelected = { span ->
                    onConsoleTileSpanSelected(system, span)
                },
                onPickFolder = { onPickFolder(system) },
                onUnlinkFolder = { uri -> onUnlinkFolder(system, uri) },
                onAddPcGame = onAddPcGame,
                onOpenMachlator = onOpenMachlator,
                onPickDroidDeckFolder = onPickDroidDeckFolder,
                onChangeArtwork = { onChangeConsoleArtwork(system) },
                onScrapeArtwork = { onScrapeConsoleArtwork(system) },
                onBrowseArtwork = { onBrowseConsoleArtwork(system) },
                onArtworkFit = { onOpenConsoleArtworkFit(system) },
                onRemoveArtwork = { onRemoveConsoleArtwork(system) },
                onClose = {
                    if (glassLibraryNow && consoleOptionsOpen && !consoleOptionsInitially) {
                        consoleOptionsOpen = false
                    } else {
                        overlaySystem = null
                        consoleOptionsInitially = false
                        consoleOptionsOpen = false
                        consoleLibraryCoverFlow = false
                    }
                },
                // Bug 19: OPTIONS-state report for the
                // modal-focus derivation.
                onOptionsOpenChanged = { consoleOptionsOpen = it },
                hiddenGames = hiddenGames.filter { it.system == system },
                // Mockup unhide: the game returns to the grid
                // and focus lands on it there.
                onUnhideGame = { game ->
                    onUnhideGame(game)
                    lastFocusedGameId = game.id
                    focusRestoreKey++
                },
                onToggleBeatenGame = onToggleGameBeaten,
                onHideGame = onHideGame,
                gameLogoArtwork = gameLogoArtwork,
                driversContent = {
                    RecommendedDriverChips(
                        system = system,
                        consoleDefaultEmulator = systemEmulator,
                        showLabel = true,
                        openRows = true
                    )
                },
                libraryBody = {
                    ConsoleGamesBody(
                        system = system,
                        sessionKey = system.name,
                        games = systemGames,
                        emulatorLabelFor = ::emulatorLabelFor,
                        playtime = playtime,
                        gameArtwork = gameArtwork,
                        gameHeroArtwork = gameHeroArtwork,
                        gameLogoArtwork = gameLogoArtwork,
                        gameArtworkFit = gameArtworkFit,
                        consoleDefaultEmulator = systemEmulator,
                        layout = consoleGamesLayout,
                        onLayoutSelected = onConsoleGamesLayoutSelected,
                        artSize = consoleGamesArtSize,
                        onArtSizeSelected = onConsoleGamesArtSizeSelected,
                        artMode = artMode,
                        onArtModeSelected = { artMode = it },
                        variantA = true,
                        sortMode = sortMode,
                        onSortModeSelected = { sortMode = it },
                        gameFirstSeen = gameFirstSeen,
                        initialFocusGameId = lastFocusedGameId,
                        onGameFocused = { lastFocusedGameId = it },
                        focusRestoreKey = focusRestoreKey,
                        coverFlowHere = consoleLibraryCoverFlow,
                        onCoverFlowHereChanged = { consoleLibraryCoverFlow = it },
                        onPickFolder = {
                            when {
                                system.isRomSystem -> onPickFolder(system)
                                system == GameSystem.MAC -> onOpenMachlator()
                                else -> onAddPcGame()
                            }
                        },
                        onLaunchGame = onLaunchGame,
                        onLongPressGame = { game -> menuGame = game },
                        onYPressGame = { game ->
                            libFocusLog("Y on game ${game.id} in ${system.name} -> game menu")
                            menuGame = game
                        },
                        onOpenDetails = { game -> fullDetailGame = game },
                        // R3 hotfix: while the Shelf Shift
                        // detail / full detail / options
                        // menu sits above, the body makes
                        // no focus claims and its tiles do
                        // not consume Y.
                        suspended = shelfOpen || fullDetailGame != null || menuGame != null,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            )
        }


        // Playlist V3 binder: collections open in the tabbed
        // binder (PlaylistV3.kt) instead of the console games
        // menu — the console path above (ConsoleShelfDetail)
        // is untouched. Tap/A on a game opens Shelf Shift V2
        // with the playlist spine label; the footer Play
        // launches (closing the binder, as before); Y /
        // long-press opens the game options menu; user
        // playlists keep Remove via that menu. B returns to
        // the rack (BackHandler above).
        openCollection?.takeIf { !com.overclocked.launcher.ui.theme.isGlassTheme(com.overclocked.launcher.ui.theme.LocalRiftTheme.current) }?.let { collection ->
            val userPlaylist = (collection as? PlaylistCollection.User)?.playlist
            com.overclocked.launcher.ui.components.PlaylistBinder(
                collections = playlistCollections.ifEmpty { listOf(collection) },
                selectedKey = collection.key,
                playtime = playtime,
                gameArtwork = gameArtwork,
                gameHeroArtwork = gameHeroArtwork,
                gameMetadata = gameMetadata,
                beatenGameIds = beatenGameIds,
                emptyText = if (userPlaylist != null)
                    "Nothing here yet. Add games from a game's detail menu (${controllerKeyName("Y", LocalControllerType.current)}), Add to playlist."
                else if (collection.key == "favorites")
                    "Nothing here yet. Press ${controllerKeyName("Y", LocalControllerType.current)} on a game or app to favorite it."
                else
                    "Nothing here yet. Play a game and it will show up.",
                suspended = shelfOpen || fullDetailGame != null || menuGame != null,
                onSelectCollection = { openCollection = it },
                onOpenGame = { game ->
                    detailContextLabel = (
                        if (userPlaylist != null) "PLAYLIST · ${collection.title}"
                        else "COLLECTION · ${collection.title}"
                        ).uppercase()
                    detailGame = game
                },
                onLaunchGame = { game -> openCollection = null; onLaunchGame(game) },
                onLongPressGame = { game -> menuGame = game },
                onToggleBeaten = onToggleGameBeaten,
                onRemoveGame = userPlaylist?.let { playlist ->
                    { game: GameEntry -> onRemoveGameFromPlaylist(playlist.id, game) }
                },
                onHideGame = onHideGame,
                onClose = { openCollection = null },
                modifier = Modifier.fillMaxSize()
            )
        }
    } // end sideways shelf shift: details must not inherit that transform

    // Long-press options menu for one game.
    menuGame?.let { game ->
        val context = androidx.compose.ui.platform.LocalContext.current
        ConsoleGameOptionsPanel(
            game = game,
            emulatorLabel = emulatorLabelFor(game),
            boxArt = rememberArtworkBitmap(context, gameArtwork[game.id], 640),
            heroArt = rememberArtworkBitmap(context, gameHeroArtwork[game.id], 640),
            artworkFit = gameArtworkFit[game.id] ?: com.overclocked.launcher.data.ArtworkFit.DEFAULT,
            playtime = playtime["game:${game.id}"] ?: playtime[game.id],
            onPlay = { menuGame = null; onLaunchGame(game) },
            onDetails = { menuGame = null; fullDetailGame = game },
            onPin = { menuGame = null; onPinGame(game) },
            onHide = { menuGame = null; onHideGame(game) },
            onReportCompat = { menuGame = null; onReportCompat(game) },
            onRemovePc = if (game.id.startsWith("PC:m:")) {
                { menuGame = null; onRemovePcGame(game) }
            } else null,
            onChangeEmulator = { menuGame = null; onChangeEmulator(game) },
            onEmulatorInfo = { menuGame = null; onOpenEmulatorInfo(game) },
            onOpenFile = if (game.fileUri != null) {
                { menuGame = null; onOpenFileLocation(game) }
            } else null,
            onChangeArtwork = { menuGame = null; onChangeGameArtwork(game) },
            onScrapeArtwork = { menuGame = null; onScrapeGameArtwork(game) },
            onBrowseArtwork = { menuGame = null; onBrowseGameArtwork(game) },
            onArtworkFit = { menuGame = null; onOpenGameArtworkFit(game) },
            onSaveFit = { fit -> onSaveGameArtworkFit(game, fit) },
            onDismiss = { menuGame = null },
        )
    }

    // Y game detail (v0.4.5, wave 1): metadata, milestones,
    // performance profile, beaten mark, playlists, and actions.
    // 0.5.9: console/playlist Y renders Shelf Shift. Bug 18:
    // Cover Flow browsing Y opens nothing (its own detail
    // owns Y there), so Shelf Shift is the only Y detail.
    detailGame?.let { game ->
        com.overclocked.launcher.ui.components.ShelfShiftDetail(
            game = game,
            metadata = gameMetadata[game.id],
            emulatorLabel = emulatorLabelFor(game),
            playtime = playtime["game:${game.id}"],
            gameDriveMode = gameDriveModes[game.id],
            gameFanMode = gameFanModes[game.id],
            beaten = game.id in beatenGameIds,
            playlists = playlists,
            artworkPath = gameArtwork[game.id],
            spineArtworkPath = gameSpineArtwork[game.id],
            contextLabel = detailContextLabel.ifBlank {
                "${game.system.label} · ${emulatorLabelFor(game)}".uppercase()
            },
            progress = shelfProgress.value,
            onPlay = { clearShelfNow(); onLaunchGame(game) },
            onOpenFullDetails = { clearShelfNow(); fullDetailGame = game },
            onChangeEmulator = { clearShelfNow(); onChangeEmulator(game) },
            onPinGame = { clearShelfNow(); onPinGame(game) },
            // System Note 6: hide keeps the detail mounted so its
            // Undo bar can show; the detail closes itself after.
            onHideGame = { onHideGame(game) },
            hidden = hiddenGames.any { it.id == game.id },
            onUnhideGame = { onUnhideGame(game) },
            // System Note 9: edge paging swaps to the neighbouring
            // visible game of the same console; focus re-lands on
            // the new game's detail (ShelfShiftDetail effect).
            onNextGame = {
                val siblings = games.filter { candidate ->
                    candidate.system == game.system &&
                        hiddenGames.none { it.id == candidate.id }
                }
                val index = siblings.indexOfFirst { it.id == game.id }
                if (index >= 0 && index < siblings.lastIndex) {
                    detailGame = siblings[index + 1]
                }
            },
            onPrevGame = {
                val siblings = games.filter { candidate ->
                    candidate.system == game.system &&
                        hiddenGames.none { it.id == candidate.id }
                }
                val index = siblings.indexOfFirst { it.id == game.id }
                if (index > 0) {
                    detailGame = siblings[index - 1]
                }
            },
            onChangeArtwork = { clearShelfNow(); onChangeGameArtwork(game) },
            onScrapeArtwork = { clearShelfNow(); onScrapeGameArtwork(game) },
            onBrowseArtwork = { clearShelfNow(); onBrowseGameArtwork(game) },
            onDriveModeSelected = { mode -> onGameDriveModeSelected(game, mode) },
            onFanModeSelected = { mode -> onGameFanModeSelected(game, mode) },
            onToggleBeaten = { onToggleGameBeaten(game) },
            onAddToPlaylist = { playlistId -> onAddGameToPlaylist(playlistId, game) },
            onCreatePlaylist = { name -> onCreatePlaylistWithGame(name, game) },
            onFetchMetadata = { onFetchGameMetadata(game) },
            onToggleFavorite = { onToggleFavorite(game) },
            // R2 Bugs 2–3: Y counter fallback for the Shelf
            // Shift manage toggle (same contract as Cover
            // Flow's yPressRequests wiring above).
            yPressRequests = yPressRequests,
            onCloseRequest = { closeShelfDetail() }
        )
    }

    // B72 (Wave 2): the FULL game detail screen — Cover Flow's
    // selection target and the long-press "Game details" target.
    // Big artwork left with the scraped video underneath, facts
    // and description right, Play launches the game.
    fullDetailGame?.let { game ->
        com.overclocked.launcher.ui.components.GameDetailScreen(
            game = game,
            metadata = gameMetadata[game.id],
            emulatorLabel = emulatorLabelFor(game),
            playtime = playtime["game:${game.id}"],
            artworkPath = gameArtwork[game.id],
            heroArtworkPath = gameHeroArtwork[game.id],
            artworkFit = gameArtworkFit[game.id] ?: com.overclocked.launcher.data.ArtworkFit.DEFAULT,
            onPlay = { fullDetailGame = null; onLaunchGame(game) },
            onFetchMetadata = { onFetchGameMetadata(game) },
            onSaveMetadata = { metadata -> onSaveGameMetadata(game, metadata) },
            onDismiss = { fullDetailGame = null }
        )
    }
    }
}

/**
 * The console games menu (v0.1.9, item 7): a console's games in
 * a menu that GROWS OUT OF the tapped
 * tile — it starts at the tile's own rect and expands to a centred
 * panel — instead of sliding in as a separate sheet the way the old
 * OverlaySheet pop-up did. The menu offers the same List / Grid view
 * choice as the app drawer, switchable inside the menu and remembered
 * (one setting, stored in DataStore). B73: the Cover Flow pill in the
 * header is a SESSION-ONLY switch on this page — it flips the open
 * menu into the carousel and is never stored, so tapping a console
 * always lands in Grid/List; Cover Flow is never the state you open
 * into. Grid shows just the game
 * squares (artwork tiles); List shows each game as a row with its
 * full name (the shared GameRowCard). Tap launches a game;
 * long-press opens the same per-game options menu as before (play,
 * change emulator, pin, artwork, hide, …). Closing shrinks the menu
 * back down toward the tile before it disappears.
 *
 * 0.5.9: consoles open in the Console Shelf detail instead;
 * this menu remains the collections surface (and the render
 * tests' hook), sharing ConsoleGamesBody with the shelf.
 *
 * v0.4.6: the same menu also opens playlists and auto-collections
 * (Continue Playing, Most Played, Favorites) — pass
 * [system] = null with [headerKicker]/[headerTitle] instead of a
 * console, and the menu grows from screen centre (null [anchor]).
 * Collections get the same List/Grid, art-size and Boxart/Hero/Logo
 * controls; user playlists additionally get a per-row Remove in List
 * view via [onRemoveGame]. The Add-folder button only shows for a
 * real console ([onPickFolder] non-null).
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun ConsoleGamesMenu(
    system: GameSystem? = null,
    anchor: Rect?,
    games: List<GameEntry>,
    emulatorLabelFor: (GameEntry) -> String,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String> = emptyMap(),
    gameLogoArtwork: Map<String, String> = emptyMap(),
    gameArtworkFit: Map<String, com.overclocked.launcher.data.ArtworkFit>,
    consoleDefaultEmulator: String = "",
    // B72: Grid / List / Cover Flow — the same choice as the app
    // drawer used to be, now with Cover Flow as a third mode.
    // B73: Cover Flow is session-only on this page (see
    // coverFlowHere below) — [layout] itself only ever carries
    // the stored Grid/List choice now.
    layout: GamesViewMode,
    onLayoutSelected: (GamesViewMode) -> Unit,
    // Box-art size in Grid view (v0.1.10, item 2): Small / Medium /
    // Large — Large is the current size. Grid only; List is unchanged.
    artSize: ConsoleGridArtSize = ConsoleGridArtSize.LARGE,
    onArtSizeSelected: (ConsoleGridArtSize) -> Unit = {},
    artMode: LibraryArtMode = LibraryArtMode.BOXART,
    onArtModeSelected: (LibraryArtMode) -> Unit = {},
    // Header overrides for collections (v0.4.6): when set, these
    // replace the console-derived kicker/title. Null falls back to
    // "${system.label} · via $consoleDefaultEmulator" / "${label} games".
    headerKicker: String? = null,
    headerTitle: String? = null,
    // Empty-state text override for collections; null falls back to
    // the console wording.
    emptyText: String? = null,
    onPickFolder: (() -> Unit)? = null,
    // Per-row Remove in List view (v0.4.6): only for user playlists.
    // Null hides the button (consoles and auto-collections).
    onRemoveGame: ((GameEntry) -> Unit)? = null,
    onLaunchGame: (GameEntry) -> Unit,
    onLongPressGame: (GameEntry) -> Unit,
    // v0.4.5 (wave 1): Y on a game opens its detail menu.
    onYPressGame: (GameEntry) -> Unit = {},
    // B72 (Wave 2): Cover Flow taps open the full detail screen
    // instead of launching the game.
    onOpenDetails: (GameEntry) -> Unit = {},
    onClose: () -> Unit,
    /** Render-test hook: start fully grown instead of animating open. */
    initiallyOpen: Boolean = false
) {
    val accent = LocalAccentColor.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val inspecting = androidx.compose.ui.platform.LocalInspectionMode.current
    val progress = remember { Animatable(if (inspecting || initiallyOpen) 1f else 0f) }
    // B73: Cover Flow is a SESSION-ONLY view on this page, never
    // the state you land in when you tap a console. Hoisted here
    // (keyed per console/collection) so the header subtitle and
    // the shared body's hints agree; the body owns the rest.
    var coverFlowHere by remember(system?.name, headerTitle) { mutableStateOf(false) }
    // v0.4.6: collections have no system — key the open animation on
    // the header title instead, so reopening another menu replays it.
    LaunchedEffect(headerTitle ?: system?.label) {
        progress.animateTo(1f, tween(350, easing = FastOutSlowInEasing))
    }
    fun requestClose() {
        scope.launch {
            progress.animateTo(0f, tween(250, easing = FastOutSlowInEasing))
            onClose()
        }
    }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenW = with(density) { maxWidth.toPx() }
        val screenH = with(density) { maxHeight.toPx() }
        val targetW = screenW * 0.92f
        val targetH = screenH * 0.82f
        val targetLeft = (screenW - targetW) / 2f
        val targetTop = (screenH - targetH) / 2f
        // No anchor (tile scrolled off / not yet measured): grow from
        // a small square at screen centre instead of from nowhere.
        val start = anchor ?: Rect(
            left = screenW / 2f - 60f,
            top = screenH / 2f - 60f,
            right = screenW / 2f + 60f,
            bottom = screenH / 2f + 60f
        )
        val p = progress.value
        val left = lerp(start.left, targetLeft, p)
        val top = lerp(start.top, targetTop, p)
        val width = lerp(start.width, targetW, p)
        val height = lerp(start.height, targetH, p)
        // Content fades in once the panel is mostly grown, so the
        // list never renders squished inside the small tile rect.
        val contentAlpha = ((p - 0.45f) / 0.55f).coerceIn(0f, 1f)

        // Scrim — tap outside the menu to close.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(com.overclocked.launcher.ui.components.ModalVeil.copy(alpha = 0.62f * p))
                .clickable { requestClose() }
        )
        Box(
            modifier = Modifier
                .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                .size(
                    width = with(density) { width.toDp() },
                    height = with(density) { height.toDp() }
                )
                // v0.3.0: the redesign's glass panel.
                .glassPanel(accent, RoundedCornerShape(22.dp))
                .clip(RoundedCornerShape(22.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .graphicsLayer { alpha = contentAlpha }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        // v0.4.6: collections override the kicker/title;
                        // consoles keep "${label} · via $emulator".
                        Kicker(
                            headerKicker
                                ?: system?.let { "${it.label} · via $consoleDefaultEmulator" }
                                .orEmpty()
                        )
                        Text(
                            headerTitle ?: "${system?.label} games",
                            style = com.overclocked.launcher.controlcenter.riftTitle(22f, 800, OverclockedColors.TextPrimary)
                        )
                        Text(
                            if (coverFlowHere || layout == GamesViewMode.COVER_FLOW) "${games.size} games · tap one for details"
                            else "${games.size} games · tap one to launch",
                            style = com.overclocked.launcher.controlcenter.sans(11.5f, 600, OverclockedColors.TextMuted)
                        )
                    }
                    com.overclocked.launcher.ui.components.CloseButton(onClick = { requestClose() })
                }
                Spacer(modifier = Modifier.height(8.dp))
                ConsoleGamesBody(
                    system = system,
                    sessionKey = headerTitle ?: system?.label,
                    games = games,
                    emulatorLabelFor = emulatorLabelFor,
                    playtime = playtime,
                    gameArtwork = gameArtwork,
                    gameHeroArtwork = gameHeroArtwork,
                    gameLogoArtwork = gameLogoArtwork,
                    gameArtworkFit = gameArtworkFit,
                    consoleDefaultEmulator = consoleDefaultEmulator,
                    layout = layout,
                    onLayoutSelected = onLayoutSelected,
                    artSize = artSize,
                    onArtSizeSelected = onArtSizeSelected,
                    artMode = artMode,
                    onArtModeSelected = onArtModeSelected,
                    coverFlowHere = coverFlowHere,
                    onCoverFlowHereChanged = { coverFlowHere = it },
                    emptyText = emptyText,
                    onPickFolder = onPickFolder,
                    onRemoveGame = onRemoveGame,
                    onLaunchGame = onLaunchGame,
                    onLongPressGame = onLongPressGame,
                    onYPressGame = onYPressGame,
                    onOpenDetails = onOpenDetails,
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
            }
        }
    }
}

/**
 * Recommended-driver chips for one console (B65–B68): the
 * picks for [system], each a one-tap GitHub download showing
 * progress, then a green check once the asset sits in
 * Downloads/Rift. Shared by the legacy games body (inline in
 * its controls row) and the Variant A landing rail. Renders
 * nothing when the system has no picks.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecommendedDriverChips(
    system: GameSystem?,
    consoleDefaultEmulator: String,
    showLabel: Boolean = true,
    openRows: Boolean = false
) {
    val accent = LocalAccentColor.current
    val menuContext = LocalContext.current
    val menuDriversCache by DownloadsHub.drivers(menuContext)
        .collectAsState(initial = DriversCache(null, null, 0L, false))
    var menuGpu by remember { mutableStateOf<DetectedGpu?>(null) }
    val downloadTasks by DownloadManager.tasks.collectAsState()
    // Bug 14: task ids this composition has seen active (or
    // tapped to start). Only an armed task may toast its
    // completion here; a DONE first observed on console
    // entry is a past download and stays silent. The
    // process-wide once-only gate in DownloadManager is the
    // second lock (the old composition-local handled map
    // died on console close, so every re-entry re-toasted).
    val armedDriverTasks = remember { mutableSetOf<String>() }
    LaunchedEffect(system) {
        if (system != null && DownloadsHub.recommendedDrivers(system).isNotEmpty()) {
            menuGpu = GpuDetect.detect()
            DownloadsHub.refreshIfStale(menuContext)
        }
    }
    var downloadedDriverIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    LaunchedEffect(system, menuDriversCache.drivers, menuGpu) {
        if (system == null) return@LaunchedEffect
        val picks = DownloadsHub.recommendedDrivers(system).mapNotNull { rec ->
            val driver = DownloadsHub.driverById(menuDriversCache.drivers.orEmpty(), rec.driverId)
            val asset = driver?.let { DownloadsHub.resolveRecommendedAsset(it, menuGpu?.gen) }?.second
            if (asset != null) rec.driverId to asset.name else null
        }
        downloadedDriverIds = withContext(Dispatchers.IO) {
            picks.filter { (_, name) -> DownloadsHub.isDriverAssetDownloaded(menuContext, name) }
                .map { it.first }.toSet()
        }
    }
    // Per-chip completion (Bug 14): a finished
    // recommended-driver download flips its chip to the
    // green check and toasts exactly once — only when this
    // composition armed the task (saw it active, or the tap
    // that started it) AND DownloadManager's gate consumes
    // the run. A DONE/FAILED first observed on console
    // entry is seeded silently: entering a console never
    // re-emits a past download's notice (the Blade toast
    // already fired at commit time in DownloadsHub).
    LaunchedEffect(downloadTasks, system, menuDriversCache.drivers, menuGpu) {
        if (system == null) return@LaunchedEffect
        DownloadsHub.recommendedDrivers(system).forEach { rec ->
            val asset = DownloadsHub.driverById(menuDriversCache.drivers.orEmpty(), rec.driverId)
                ?.let { DownloadsHub.resolveRecommendedAsset(it, menuGpu?.gen) }?.second
                ?: return@forEach
            val task = downloadTasks[DownloadManager.driverTaskId(asset.url)] ?: return@forEach
            when {
                task.isActive -> {
                    if (armedDriverTasks.add(task.id)) {
                        dlLog("armed ${task.id} (${task.status}) on ${system.name}")
                    }
                }
                task.status == DownloadManager.Status.CANCELLED -> {
                    if (armedDriverTasks.remove(task.id)) {
                        dlLog("cancelled ${task.id}; disarmed, no notice")
                    }
                    DownloadManager.markCompletionSeen(task.id, task.finishedAtMs)
                }
                task.status == DownloadManager.Status.DONE ||
                    task.status == DownloadManager.Status.FAILED -> {
                    if (task.status == DownloadManager.Status.DONE) {
                        downloadedDriverIds = downloadedDriverIds + rec.driverId
                    }
                    val wasArmed = armedDriverTasks.remove(task.id)
                    if (!wasArmed) {
                        DownloadManager.markCompletionSeen(task.id, task.finishedAtMs)
                        dlLog("seeded pre-existing ${task.status} ${task.id} finishedAt=${task.finishedAtMs} on ${system.name} entry; no toast")
                    } else if (DownloadManager.consumeCompletionNotice(task.id, task.finishedAtMs)) {
                        dlLog("consumed ${task.status} ${task.id} finishedAt=${task.finishedAtMs}; toast fired")
                        Toast.makeText(
                            menuContext,
                            if (task.status == DownloadManager.Status.DONE) "Saved ${asset.name} to Downloads/Rift. Import it in $consoleDefaultEmulator's driver manager"
                            else "Download failed. Check the connection and try again",
                            Toast.LENGTH_LONG
                        ).show()
                    } else {
                        dlLog("suppressed duplicate ${task.status} ${task.id} finishedAt=${task.finishedAtMs}; gate already consumed")
                    }
                }
            }
        }
    }
    if (system == null) return
    val recommended = DownloadsHub.recommendedDrivers(system)
    if (recommended.isEmpty()) return
    // Bug 13 (Dec 20): the GameCube arrangement for every
    // console — the label on its own line, the driver chips
    // grouped together right beneath it. The old single
    // FlowRow put the label and the first chip on one line
    // whenever the first label was short (Switch: "Apex"
    // beside the label, Mister Purple hanging below), while
    // GameCube's long labels wrapped tidy by accident. One
    // code path now: Column, label, chips.
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (showLabel) {
            if (openRows) {
                Column(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp)) {
                    Text(
                        "RECOMMENDED DRIVERS",
                        style = com.overclocked.launcher.controlcenter.mono(11f, 700, accent, 0.16f),
                        maxLines = 1
                    )
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.09f)))
                }
            } else {
                Text(
                    "Recommended drivers",
                    style = com.overclocked.launcher.controlcenter.sans(11f, 800, OverclockedColors.TextMuted),
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
        }
        if (openRows) {
            Column(Modifier.fillMaxWidth()) {
                recommended.forEach { rec ->
                    val driver = DownloadsHub.driverById(menuDriversCache.drivers.orEmpty(), rec.driverId)
                    val resolved = driver?.let { DownloadsHub.resolveRecommendedAsset(it, menuGpu?.gen) }
                    val isDownloaded = downloadedDriverIds.contains(rec.driverId)
                    val task = resolved?.let { downloadTasks[DownloadManager.driverTaskId(it.second.url)] }
                    val displayName = DownloadsHub.recommendedDisplayName(rec, driver, menuGpu?.gen)
                    val label = when (task?.status) {
                        DownloadManager.Status.DOWNLOADING ->
                            if (task.progress >= 0f) "$displayName ${(task.progress * 100).toInt()}%" else "$displayName …"
                        DownloadManager.Status.QUEUED -> "$displayName Queued"
                        else -> displayName
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .foundationClickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) {
                                if (resolved != null) {
                                    if (task?.isActive == true) {
                                        DownloadManager.cancel(task.id)
                                    } else {
                                        val taskId = DownloadManager.driverTaskId(resolved.second.url)
                                        armedDriverTasks.add(taskId)
                                        dlLog("armed $taskId at tap on ${system.name}; enqueueing ${resolved.second.name}")
                                        DownloadManager.enqueueDriver(menuContext, resolved.second)
                                    }
                                }
                            }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            if (isDownloaded) "✓" else "↓",
                            style = com.overclocked.launcher.controlcenter.sans(16f, 700, if (isDownloaded) com.overclocked.launcher.controlcenter.Cc.Ok else OverclockedColors.TextMuted)
                        )
                        Text(
                            label,
                            style = com.overclocked.launcher.controlcenter.sans(15f, 500, OverclockedColors.TextPrimary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.07f)))
                }
            }
        } else FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
        ) {
            recommended.forEach { rec ->
                val driver = DownloadsHub.driverById(menuDriversCache.drivers.orEmpty(), rec.driverId)
                val resolved = driver?.let { DownloadsHub.resolveRecommendedAsset(it, menuGpu?.gen) }
                val isDownloaded = downloadedDriverIds.contains(rec.driverId)
                val task = resolved?.let { downloadTasks[DownloadManager.driverTaskId(it.second.url)] }
                // Bug 15: the label carries the live version
                // of the exact release this chip downloads.
                val displayName = DownloadsHub.recommendedDisplayName(rec, driver, menuGpu?.gen)
                DriveModeChip(
                    label = when (task?.status) {
                        DownloadManager.Status.DOWNLOADING ->
                            if (task.progress >= 0f) "$displayName ${(task.progress * 100).toInt()}%" else "$displayName …"
                        DownloadManager.Status.QUEUED -> "$displayName Queued"
                        else -> displayName
                    },
                    selected = false,
                    leadingIcon = if (task?.isActive == true) null
                        else if (isDownloaded) Icons.Filled.CheckCircle
                        else Icons.Filled.KeyboardArrowDown,
                    leadingIconTint = if (isDownloaded) com.overclocked.launcher.controlcenter.Cc.Ok
                        else OverclockedColors.TextMuted,
                    onClick = {
                        if (resolved != null) {
                            // Tap again cancels just this chip's download.
                            if (task?.isActive == true) {
                                DownloadManager.cancel(task.id)
                            } else {
                                // Bug 14: arm at the tap so even a
                                // fast completion toasts once.
                                val taskId = DownloadManager.driverTaskId(resolved.second.url)
                                armedDriverTasks.add(taskId)
                                dlLog("armed $taskId at tap on ${system.name}; enqueueing ${resolved.second.name}")
                                DownloadManager.enqueueDriver(menuContext, resolved.second)
                            }
                        }
                    }
                )
            }
        }
    }
}

/**
 * The shared console/collection games body (0.5.9 Console
 * Shelf extraction): the controls row (Grid/List/session
 * Cover Flow, Size, Art mode, recommended-driver chips, Add
 * folder) plus the games area. ConsoleGamesMenu wraps it in
 * its growing panel for collections; the Console Shelf
 * library state hosts it directly in the detail panel.
 * First-tile focus lands 140 ms after open, as before.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun ConsoleGamesBody(
    system: GameSystem?,
    sessionKey: String?,
    games: List<GameEntry>,
    emulatorLabelFor: (GameEntry) -> String,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String> = emptyMap(),
    gameLogoArtwork: Map<String, String> = emptyMap(),
    gameArtworkFit: Map<String, com.overclocked.launcher.data.ArtworkFit>,
    consoleDefaultEmulator: String = "",
    layout: GamesViewMode,
    onLayoutSelected: (GamesViewMode) -> Unit,
    artSize: ConsoleGridArtSize = ConsoleGridArtSize.LARGE,
    onArtSizeSelected: (ConsoleGridArtSize) -> Unit = {},
    artMode: LibraryArtMode = LibraryArtMode.BOXART,
    onArtModeSelected: (LibraryArtMode) -> Unit = {},
    // Variant A (opened console landing): Sort + Art
    // toolbar (Bug 16: no Tile group — ratio derives from
    // Art), fixed 4-column grid, NEW badges, last-played
    // meta, and focus restore to the invoking game. The
    // collections menu keeps the legacy body (variantA=false).
    variantA: Boolean = false,
    sortMode: LibrarySortMode = LibrarySortMode.RECENT,
    onSortModeSelected: (LibrarySortMode) -> Unit = {},
    gameFirstSeen: Map<String, Long> = emptyMap(),
    initialFocusGameId: String? = null,
    onGameFocused: (String) -> Unit = {},
    focusRestoreKey: Int = 0,
    coverFlowHere: Boolean,
    onCoverFlowHereChanged: (Boolean) -> Unit,
    emptyText: String? = null,
    onPickFolder: (() -> Unit)? = null,
    onRemoveGame: ((GameEntry) -> Unit)? = null,
    onLaunchGame: (GameEntry) -> Unit,
    onLongPressGame: (GameEntry) -> Unit,
    onYPressGame: (GameEntry) -> Unit = {},
    onOpenDetails: (GameEntry) -> Unit = {},
    // R3 hotfix (Dec 20): true while a detail/menu layer
    // sits above this body. While suspended the body
    // makes no focus claims (a claim here steals focus
    // out of the detail) and its tiles do not consume
    // Y (a consumed Y re-opens the same detail as a
    // no-op and starves the detail's Y counter
    // fallback — the console detail-Y failure).
    suspended: Boolean = false,
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    val effectiveLayout = if (coverFlowHere) GamesViewMode.COVER_FLOW else layout
    var sizeMenuOpen by remember { mutableStateOf(false) }
    val gridState: LazyGridState = rememberLazyGridState()
    val listState: LazyListState = rememberLazyListState()

    // Variant A: sorted view of the console's games. Recent
    // carries the old Jump Back In value and pins just-added
    // (NEW) games first, then last played, newest-added and
    // A–Z tie-breaks — opening a console lands focus on the
    // NEW game under Recent (mockup). Newest is purely
    // added-date; A–Z is alphabetical. The legacy
    // collections body keeps the caller's order.
    val displayGames = remember(games, variantA, sortMode, playtime, gameFirstSeen) {
        if (!variantA) games else when (sortMode) {
            LibrarySortMode.RECENT -> games.sortedWith(
                compareByDescending<GameEntry> { isNewGame(gameFirstSeen[it.id] ?: 0L) }
                    .thenByDescending { playtime["game:${it.id}"]?.lastPlayedEpochMs ?: 0L }
                    .thenByDescending { gameFirstSeen[it.id] ?: 0L }
                    .thenBy { it.title.lowercase() }
            )
            LibrarySortMode.NEWEST -> games.sortedWith(
                compareByDescending<GameEntry> { gameFirstSeen[it.id] ?: 0L }
                    .thenBy { it.title.lowercase() }
            )
            LibrarySortMode.AZ -> games.sortedBy { it.title.lowercase() }
        }
    }
    // Bug 16: tile ratio derives from Art — no separate
    // Tile selector. Variant A: Box -> box ratio, Hero ->
    // hero ratio, Logo -> hero ratio (hero + logo), Auto ->
    // per game (box ratio when box art exists, hero ratio
    // otherwise; the art follows the same per-game pick).
    // The legacy collections body keeps the art mode's own
    // aspect and its Auto -> Box resolution, unchanged.
    fun tileArtModeFor(game: GameEntry): LibraryArtMode = when (artMode) {
        LibraryArtMode.AUTO -> if (variantA) {
            if (gameArtwork[game.id] != null) LibraryArtMode.BOXART else LibraryArtMode.HERO
        } else LibraryArtMode.BOXART
        else -> artMode
    }
    fun tileAspectFor(game: GameEntry): Float = if (!variantA) {
        artMode.aspectRatio
    } else when (tileArtModeFor(game)) {
        LibraryArtMode.BOXART -> BOX_TILE_RATIO
        else -> HERO_TILE_RATIO
    }

    // Notes 2/9: per-game focus requesters so entry, layout
    // switches and layer closes land focus on the restored
    // game (or the first) instead of nowhere.
    val gameFocusRequesters = remember { mutableMapOf<String, androidx.compose.ui.focus.FocusRequester>() }
    fun focusRequesterFor(gameId: String): androidx.compose.ui.focus.FocusRequester =
        gameFocusRequesters.getOrPut(gameId) { androidx.compose.ui.focus.FocusRequester() }
    // Bug 17: the game whose tile/row last reported a focus
    // gain inside this body — landGameFocus's verification
    // signal (cleared at each claim so a stale gain from
    // before the claim cannot fake a landing).
    var bodyFocusedGameId by remember { mutableStateOf<String?>(null) }
    suspend fun landGameFocus(reason: String, forceFirst: Boolean = false) {
        // R3 hotfix: never claim game focus while a
        // detail/menu layer owns the screen above.
        if (suspended) {
            libFocusLog("body focus ($reason) skipped — suspended under a layer")
            return
        }
        if (displayGames.isEmpty() || effectiveLayout == GamesViewMode.COVER_FLOW) return
        val targetId = if (forceFirst) displayGames.first().id
            else initialFocusGameId?.takeIf { id -> displayGames.any { it.id == id } }
                ?: displayGames.first().id
        val idx = displayGames.indexOfFirst { it.id == targetId }
        when (effectiveLayout) {
            GamesViewMode.GRID -> runCatching { gridState.scrollToItem(idx) }
            GamesViewMode.LIST -> runCatching { listState.scrollToItem(idx) }
            else -> Unit
        }
        kotlinx.coroutines.delay(60)
        // Bug 17: retrying claim, verified by the target's
        // focus-gain report, result logged (was single-shot).
        bodyFocusedGameId = null
        requestFocusRetrying(focusRequesterFor(targetId), "body focus ($reason) -> $targetId") {
            bodyFocusedGameId == targetId
        }
    }
    LaunchedEffect(sessionKey) {
        kotlinx.coroutines.delay(120)
        landGameFocus("entry")
    }
    LaunchedEffect(focusRestoreKey) {
        if (focusRestoreKey > 0) {
            kotlinx.coroutines.delay(80)
            landGameFocus("restore")
        }
    }
    LaunchedEffect(effectiveLayout, sessionKey) {
        kotlinx.coroutines.delay(80)
        landGameFocus("layout")
    }
    // Variant A (mockup): picking a sort lands focus on the
    // first game of the new order. The first composition is
    // the entry landing's job, so only real changes refocus.
    var landedSortMode by remember { mutableStateOf<LibrarySortMode?>(null) }
    LaunchedEffect(sortMode) {
        if (!variantA) return@LaunchedEffect
        if (landedSortMode == null) {
            landedSortMode = sortMode
            return@LaunchedEffect
        }
        if (landedSortMode == sortMode) return@LaunchedEffect
        landedSortMode = sortMode
        kotlinx.coroutines.delay(80)
        landGameFocus("sort", forceFirst = true)
    }
    // B63: favorited games wear a star badge on their artwork tile /
    // row — the flag lives in the DataStore favorite sets (games by
    // id, apps by package for the synthetic "app:" entries).
    val favGameIds = com.overclocked.launcher.ui.components.LocalFavoriteGameIds.current
    val favAppPkgs = com.overclocked.launcher.ui.components.LocalFavoriteAppPackages.current
    fun isFavorite(game: GameEntry): Boolean =
        game.id in favGameIds ||
            (game.id.startsWith("app:") && game.id.removePrefix("app:") in favAppPkgs)
    Column(modifier = modifier) {
        // v0.2.2, item 30: the controls live IN the header now,
        // right under the folder name, for EVERY console folder
        // — List/Grid, the art size, and Add folder. They do
        // not collapse away any more (the v0.1.10 collapsing
        // header is gone): the controls belong in the header
        // where they are always reachable. The ROM path rows,
        // the Unlink buttons and the tap/long-press hint text
        // are gone — unlinking stays reachable from Settings
        // → Games & ROM folders, and long-press needs no
        // explanation. Dropping the folder rows also frees the
        // pop-up menu's room.
        // Header controls wrap onto a second line when
        // they don't fit (a plain Row never wraps: on a
        // system with recommended drivers — worst on
        // GameCube/Wii, two long driver names — the row
        // overflowed the panel, the trailing chips were
        // measured at zero width so their labels wrapped
        // into tall stacks, and the header ballooned into
        // the huge gap Chris saw). FlowRow is already the
        // established pattern for this (ControlCenterPanel,
        // ArtworkScreen).
        if (variantA) {
            ConsoleOpenToolbar(
                layout = effectiveLayout,
                sortMode = sortMode,
                artMode = artMode,
                onView = { mode ->
                    if (mode == GamesViewMode.COVER_FLOW) onCoverFlowHereChanged(true)
                    else {
                        onCoverFlowHereChanged(false)
                        onLayoutSelected(mode)
                    }
                },
                onSort = onSortModeSelected,
                onArt = onArtModeSelected
            )
        } else FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        ) {
            // B72: Grid / List / Cover Flow — Cover Flow is
            // the old iTunes carousel: tap opens the detail
            // screen instead of launching.
            // B73: the pill is a view switch ON this page
            // only. Grid/List persist (and reset the
            // session); Cover Flow switches this open menu
            // and is never stored — the next console tap
            // opens in Grid/List again.
            com.overclocked.launcher.ui.components.SegTrack {
                com.overclocked.launcher.ui.components.SegPill("Grid", effectiveLayout == GamesViewMode.GRID, onClick = { onCoverFlowHereChanged(false); onLayoutSelected(GamesViewMode.GRID) })
                com.overclocked.launcher.ui.components.SegPill("List", effectiveLayout == GamesViewMode.LIST, onClick = { onCoverFlowHereChanged(false); onLayoutSelected(GamesViewMode.LIST) })
                com.overclocked.launcher.ui.components.SegPill("Cover Flow", effectiveLayout == GamesViewMode.COVER_FLOW, onClick = { onCoverFlowHereChanged(true) })
            }
            // Variant A toolbar (mockup, Bug 16 amended):
            // segmented SORT / ART groups beside the view
            // switch, every option a direct focus stop. Sort
            // applies to every view of the opened console;
            // tile ratio derives from Art, no Tile group.
            if (variantA) {
                Text(
                    "SORT",
                    style = com.overclocked.launcher.controlcenter.mono(10f, 700, OverclockedColors.TextMuted, 0.18f),
                    maxLines = 1
                )
                com.overclocked.launcher.ui.components.SegTrack {
                    LibrarySortMode.entries.forEach { mode ->
                        com.overclocked.launcher.ui.components.SegPill(
                            mode.label, sortMode == mode,
                            onClick = { onSortModeSelected(mode) }
                        )
                    }
                }
            }
            // Box-art size (v0.1.10, item 2): grid only.
            // A big library means a lot of scrolling at
            // the current size; smaller art fits more
            // games on screen. The choice persists.
            // Variant A derives tile ratio from Art instead
            // (Bug 16), so it shows no size control.
            if (!variantA && effectiveLayout == GamesViewMode.GRID) {
                Box {
                    DriveModeChip(
                        label = "Size: ${artSize.label}",
                        selected = false,
                        onClick = { sizeMenuOpen = true }
                    )
                    DropdownMenu(
                        expanded = sizeMenuOpen,
                        onDismissRequest = { sizeMenuOpen = false },
                        modifier = Modifier.background(OverclockedColors.Card)
                    ) {
                        ConsoleGridArtSize.entries.forEach { size ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        size.label,
                                        style = OverclockedTypography.bodyLarge,
                                        color = if (size == artSize) accent
                                        else OverclockedColors.TextPrimary
                                    )
                                },
                                onClick = {
                                    sizeMenuOpen = false
                                    onArtSizeSelected(size)
                                }
                            )
                        }
                    }
                }
            }
            if (variantA) {
                Text(
                    "ART",
                    style = com.overclocked.launcher.controlcenter.mono(10f, 700, OverclockedColors.TextMuted, 0.18f),
                    maxLines = 1
                )
                com.overclocked.launcher.ui.components.SegTrack {
                    LibraryArtMode.entries.forEach { mode ->
                        com.overclocked.launcher.ui.components.SegPill(
                            mode.label, artMode == mode,
                            onClick = { onArtModeSelected(mode) }
                        )
                    }
                }
            }
            if (!variantA && effectiveLayout == GamesViewMode.GRID) {
                var artModeMenuOpen by remember { mutableStateOf(false) }
                Box {
                    DriveModeChip(
                        label = "Art: ${artMode.label}",
                        selected = false,
                        onClick = { artModeMenuOpen = true }
                    )
                    DropdownMenu(
                        expanded = artModeMenuOpen,
                        onDismissRequest = { artModeMenuOpen = false },
                        modifier = Modifier.background(OverclockedColors.Card)
                    ) {
                        LibraryArtMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        mode.label,
                                        style = OverclockedTypography.bodyLarge,
                                        color = if (mode == artMode) accent else OverclockedColors.TextPrimary
                                    )
                                },
                                onClick = {
                                    artModeMenuOpen = false
                                    onArtModeSelected(mode)
                                }
                            )
                        }
                    }
                }
            }
            // B67: recommended drivers stay in the controls
            // row for the legacy body; Variant A moves them
            // to the landing rail.
            if (!variantA) {
                RecommendedDriverChips(
                    system = system,
                    consoleDefaultEmulator = consoleDefaultEmulator,
                    showLabel = true
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            // v0.4.6: Add folder is a console thing only —
            // collections pass onPickFolder = null and the
            // button disappears entirely. Variant A carries
            // it in the landing rail instead.
            if (!variantA && onPickFolder != null && system != null) {
                // QoL (Dec 19, 2026): a real chip button like
                // its neighbors in this row (Size / Art /
                // driver chips), not bare accent text.
                DriveModeChip(
                    label = when {
                        system.isRomSystem -> "Add folder"
                        system == GameSystem.MAC -> "Open Machlator"
                        else -> "Add PC game"
                    },
                    selected = false,
                    leadingIcon = com.overclocked.launcher.controlcenter.CcIcons.Plus,
                    leadingIconTint = accent,
                    onClick = onPickFolder
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        if (games.isEmpty()) {
            Text(
                emptyText ?: when {
                    system == GameSystem.MAC -> "Machlator starts games already in its own library. Opening it does not start a game from Rift."
                    system?.isRomSystem != false -> "No games scanned from this folder yet."
                    else -> "No PC games yet. In GameNative or GameHub, add a game shortcut to the home screen and the launcher picks it up, or tap + Add PC game."
                },
                style = OverclockedTypography.bodyMedium,
                color = OverclockedColors.TextMuted
            )
        } else if (effectiveLayout == GamesViewMode.GRID) {
            LazyVerticalGrid(
                // Variant A: the all-games grid is 4 columns;
                // Art mode changes the tile aspect, not the
                // count (Bug 16).
                columns = GridCells.Fixed(if (variantA) 4 else artSize.columns),
                state = gridState,
                horizontalArrangement = Arrangement.spacedBy(if (variantA) 16.dp else 8.dp),
                verticalArrangement = Arrangement.spacedBy(if (variantA) 14.dp else 8.dp),
                // Jan 1 focus fix: outset ring (4dp + halo) was
                // clipped by the grid viewport on top/bottom rows
                // (Astral Chain top, BioShock bottom/badge).
                contentPadding = PaddingValues(
                    start = 6.dp, end = 6.dp, top = 8.dp, bottom = 10.dp
                ),
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) {
                items(displayGames.size, key = { displayGames[it].id }, contentType = { "game" }) { idx ->
                    val game = displayGames[idx]
                    // Bug 16: Auto resolves per game, so the
                    // art pick (and the tile aspect below) is
                    // computed per tile, not once for the grid.
                    val gameArtMode = tileArtModeFor(game)
                    val displayArt = when (gameArtMode) {
                        LibraryArtMode.BOXART -> gameArtwork[game.id]
                        LibraryArtMode.HERO -> gameHeroArtwork[game.id] ?: gameArtwork[game.id]
                        LibraryArtMode.LOGO -> gameHeroArtwork[game.id] ?: gameArtwork[game.id]
                        LibraryArtMode.AUTO -> gameArtwork[game.id]
                    }
                    val overlayLogo = if (gameArtMode == LibraryArtMode.LOGO) gameLogoArtwork[game.id] else null
                    val firstSeen = gameFirstSeen[game.id] ?: 0L
                    ConsoleGameGridTile(
                        game = game,
                        artworkPath = displayArt,
                        logoPath = overlayLogo,
                        artworkFit = gameArtworkFit[game.id]
                            ?: com.overclocked.launcher.data.ArtworkFit.DEFAULT,
                        aspectRatio = tileAspectFor(game),
                        // v0.4.5 (wave 1): hours played on the tile.
                        playedMinutes = playtime["game:${game.id}"]?.totalMinutes ?: 0,
                        isFavorite = isFavorite(game),
                        // Variant A: NEW badge on recently added
                        // games; mockup meta under the title.
                        isNew = variantA && isNewGame(firstSeen),
                        metaText = if (variantA) gameMetaText(playtime["game:${game.id}"], firstSeen) else null,
                        openTile = variantA,
                        onClick = { onLaunchGame(game) },
                        onLongClick = { onLongPressGame(game) },
                        onYPress = { onYPressGame(game) },
                        ySuspended = suspended,
                        modifier = Modifier
                            .focusRequester(focusRequesterFor(game.id))
                            .onFocusChanged {
                                if (it.hasFocus) {
                                    bodyFocusedGameId = game.id
                                    onGameFocused(game.id)
                                    val pt = playtime["game:" + game.id]
                                    com.overclocked.launcher.data.DualScreenBus.hover(
                                        com.overclocked.launcher.data.DualHero(
                                            id = game.id,
                                            title = game.title,
                                            platform = game.system.label,
                                            heroArtPath = gameHeroArtwork[game.id],
                                            boxArtPath = gameArtwork[game.id],
                                            logoArtPath = gameLogoArtwork[game.id],
                                            playtimeMinutes = pt?.totalMinutes ?: 0,
                                            lastPlayedEpochMs = pt?.lastPlayedEpochMs ?: 0,
                                        )
                                    )
                                }
                            }
                    )
                }
            }
        } else if (effectiveLayout == GamesViewMode.LIST) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(displayGames, key = { it.id }, contentType = { "game" }) { game ->
                    val played = playtime["game:${game.id}"]?.totalMinutes ?: 0
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.weight(1f)) {
                            GameRowCard(
                                game = game,
                                emulatorLabel = emulatorLabelFor(game),
                                playedMinutes = played,
                                // Variant A list parity: NEW tag +
                                // mockup meta under the title.
                                metaText = if (variantA) gameMetaText(
                                    playtime["game:${game.id}"], gameFirstSeen[game.id] ?: 0L
                                ) else null,
                                isNew = variantA && isNewGame(gameFirstSeen[game.id] ?: 0L),
                                isFavorite = isFavorite(game),
                                artworkPath = gameArtwork[game.id],
                                artworkFit = gameArtworkFit[game.id]
                                    ?: com.overclocked.launcher.data.ArtworkFit.DEFAULT,
                                onClick = { onLaunchGame(game) },
                                onLongClick = { onLongPressGame(game) },
                                // v0.4.5 (wave 1): Y opens the detail menu.
                                onYPress = { onYPressGame(game) },
                                ySuspended = suspended,
                                modifier = Modifier
                                    .focusRequester(focusRequesterFor(game.id))
                                    .onFocusChanged {
                                        if (it.hasFocus) {
                                            bodyFocusedGameId = game.id
                                            onGameFocused(game.id)
                                        }
                                    }
                            )
                        }
                        // v0.4.6: user playlists keep their
                        // per-row Remove here (was in the old
                        // dialog menu); consoles and auto-
                        // collections pass onRemoveGame = null.
                        if (onRemoveGame != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            TextButton(onClick = { onRemoveGame(game) }) {
                                Text("Remove", style = OverclockedTypography.labelMedium, color = OverclockedColors.Bad)
                            }
                        }
                    }
                }
            }
        } else {
            // B72 (Wave 2): Cover Flow — the old iTunes
            // carousel. Tap opens the detail screen; it
            // never launches straight into the emulator.
            CoverFlowGames(
                games = displayGames,
                gameArtwork = gameArtwork,
                gameHeroArtwork = gameHeroArtwork,
                isFavorite = ::isFavorite,
                initialFocusGameId = initialFocusGameId,
                onGameFocused = onGameFocused,
                focusRestoreKey = focusRestoreKey,
                playtime = playtime,
                gameFirstSeen = gameFirstSeen,
                variantA = variantA,
                sortMode = sortMode,
                onOpenDetails = onOpenDetails,
                onLongPressGame = onLongPressGame,
                onYPressGame = onYPressGame,
                ySuspended = suspended,
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
        }
    }
}

/**
 * B72 (Wave 2): Cover Flow — the old iTunes carousel as a third
 * Games-tab view. A horizontal row of box art with snap scrolling;
 * the centre game is enlarged and the neighbours shrink and fade,
 * so the eye always knows what is selected. Stick / D-pad left and
 * right move through the row; A (tap) opens the game's full detail
 * screen — it never launches straight into the emulator — and Y
 * opens the v1 detail sheet, like everywhere else. The caption
 * under the row names the centred game.
 *
 * B73: the covers are sized to the height actually available, show
 * the BOX art, and always FIT the whole box inside the card
 * (letterboxed when the aspect differs) — B72 cropped the box two
 * ways at once: it preferred 16:9 hero art in a portrait slot, it
 * honored the per-game Fill/zoom, and a fixed 260dp cover was
 * taller than the landscape row, so the LazyRow clipped its top
 * and bottom. None of that can crop the box any more.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CoverFlowGames(
    games: List<GameEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String> = emptyMap(),
    isFavorite: (GameEntry) -> Boolean,
    // Notes 2/9: entry/restore lands on the restored game.
    initialFocusGameId: String? = null,
    onGameFocused: (String) -> Unit = {},
    focusRestoreKey: Int = 0,
    playtime: Map<String, PlaytimeEntry> = emptyMap(),
    gameFirstSeen: Map<String, Long> = emptyMap(),
    variantA: Boolean = false,
    sortMode: LibrarySortMode = LibrarySortMode.RECENT,
    onOpenDetails: (GameEntry) -> Unit,
    onLongPressGame: (GameEntry) -> Unit,
    onYPressGame: (GameEntry) -> Unit,
    // R3 hotfix (Dec 20): while a detail/menu layer sits
    // above the carousel, cover Y is not consumed (see
    // GameRowCard) so the detail's Y counter fallback
    // still fires.
    ySuspended: Boolean = false,
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    val state = rememberLazyListState()
    // Reading these snapshot values subscribes the composition to
    // scroll changes, so the centre scale tracks the carousel.
    @Suppress("UNUSED_VARIABLE")
    val scrollTick by remember {
        derivedStateOf { state.firstVisibleItemIndex * 100000 + state.firstVisibleItemScrollOffset }
    }
    val centeredIndex by remember {
        derivedStateOf {
            val info = state.layoutInfo
            if (info.visibleItemsInfo.isEmpty()) 0
            else {
                val viewportCenter = (info.viewportStartOffset + info.viewportEndOffset) / 2
                info.visibleItemsInfo.minByOrNull { item ->
                    kotlin.math.abs((item.offset + item.size / 2) - viewportCenter)
                }?.index ?: 0
            }
        }
    }
    // Notes 2/9: per-game requesters so entry and layer-close
    // restore land on the restored cover, not nowhere. The
    // restore key bumps when a detail/menu above closes.
    val gameFocusRequesters = remember { mutableMapOf<String, androidx.compose.ui.focus.FocusRequester>() }
    fun focusRequesterFor(gameId: String): androidx.compose.ui.focus.FocusRequester =
        gameFocusRequesters.getOrPut(gameId) { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit, focusRestoreKey) {
        if (games.isNotEmpty()) {
            val targetIndex = games.indexOfFirst { it.id == initialFocusGameId }.coerceAtLeast(0)
            runCatching { state.scrollToItem(targetIndex) }
            kotlinx.coroutines.delay(140)
            libFocusLog("coverflow ${if (focusRestoreKey > 0) "restore" else "entry"} -> ${games.getOrNull(targetIndex)?.id}")
            runCatching { focusRequesterFor(games[targetIndex].id).requestFocus() }
        }
    }
    // Variant A (mockup): picking a sort lands on the first
    // cover of the new order (first composition is entry's job).
    var landedSortMode by remember { mutableStateOf<LibrarySortMode?>(null) }
    LaunchedEffect(sortMode) {
        if (!variantA) return@LaunchedEffect
        if (landedSortMode == null) {
            landedSortMode = sortMode
            return@LaunchedEffect
        }
        if (landedSortMode == sortMode) return@LaunchedEffect
        landedSortMode = sortMode
        if (games.isNotEmpty()) {
            runCatching { state.scrollToItem(0) }
            kotlinx.coroutines.delay(140)
            libFocusLog("coverflow sort -> ${games.first().id}")
            runCatching { focusRequesterFor(games.first().id).requestFocus() }
        }
    }
    BoxWithConstraints(modifier = modifier) {
        // B73: size the covers to the height actually available, so
        // the whole box fits. A fixed 260dp cover was taller than
        // the row on landscape, and the LazyRow clipped its top and
        // bottom — the "cuts off the box" Chris saw. The row is the
        // area minus the caption (~32dp); the item is shrunk by
        // 1.10x so even the centred cover at 1.08x scale stays
        // inside the row, and the card keeps the box's 0.67 aspect
        // (10dp spacer + ~20dp title sit below the card).
        val rowH = (maxHeight - 32.dp).coerceAtLeast(200.dp)
        val itemWidth = ((rowH / 1.10f - 30.dp) * 0.67f).coerceIn(160.dp, 300.dp)
        val sidePadding = ((maxWidth - itemWidth) / 2).coerceAtLeast(0.dp)
        Column(modifier = Modifier.fillMaxSize()) {
            LazyRow(
                state = state,
                flingBehavior = rememberSnapFlingBehavior(lazyListState = state),
                contentPadding = PaddingValues(horizontal = sidePadding),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) {
                items(games.size, key = { games[it].id }, contentType = { "game" }) { idx ->
                    val game = games[idx]
                    // Subscribe this item to scroll changes.
                    @Suppress("UNUSED_VARIABLE")
                    val tick = scrollTick
                    val info = state.layoutInfo
                    val itemInfo = info.visibleItemsInfo.firstOrNull { it.index == idx }
                    val fraction = if (itemInfo == null) 0f else {
                        val viewportCenter = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                        val itemCenter = itemInfo.offset + itemInfo.size / 2f
                        val halfViewport = ((info.viewportEndOffset - info.viewportStartOffset) / 2f)
                            .coerceAtLeast(1f)
                        (1f - kotlin.math.abs(itemCenter - viewportCenter) / halfViewport)
                            .coerceIn(0f, 1f)
                    }
                    val scale = 0.78f + 0.30f * fraction
                    val alpha = 0.55f + 0.45f * fraction
                    val art = rememberArtworkBitmap(
                        LocalContext.current,
                        // B73: the cover slot shows the BOX art.
                        // B72 preferred hero art (16:9) in this
                        // portrait slot, so it was cropped to a
                        // sliver; hero is only the fallback when a
                        // game has no box art.
                        gameArtwork[game.id] ?: gameHeroArtwork[game.id],
                        maxDim = 512
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(itemWidth)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                this.alpha = alpha
                            }
                    ) {
                        Card(
                            shape = com.overclocked.launcher.ui.theme.themeTileShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.67f)
                                .then(if (com.overclocked.launcher.ui.theme.themeBaseId() == "cyber") Modifier.cyberGlitchSafe() else Modifier)
                                .focusRequester(focusRequesterFor(game.id))
                                .onPreviewKeyEvent { e ->
                                    if (e.key != androidx.compose.ui.input.key.Key.ButtonY || ySuspended) return@onPreviewKeyEvent false
                                    if (e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) {
                                        onYPressGame(game)
                                    }
                                    true
                                }
                                .combinedClickable(
                                    onClick = { onOpenDetails(game) },
                                    onLongClick = { onLongPressGame(game) }
                                )
                                .onFocusChanged { if (it.isFocused) onGameFocused(game.id) }
                                .focusOutline(),
                            colors = CardDefaults.cardColors(containerColor = tileCardColor()),
                            border = com.overclocked.launcher.ui.theme.TileBorder
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                if (art != null) {
                                    com.overclocked.launcher.ui.components.ArtworkImage(
                                        bitmap = art,
                                        // B73: Cover Flow always
                                        // FITS the whole box inside
                                        // the card (letterboxed when
                                        // the aspect differs) — the
                                        // per-game Fill/zoom is
                                        // ignored here, because Fill
                                        // crops the box. Grid/List
                                        // still honor the per-game fit.
                                        fit = com.overclocked.launcher.data.ArtworkFit(
                                            com.overclocked.launcher.data.ArtworkFitMode.FIT
                                        ),
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    val wash = LocalAccentColor.current
                                    Box(
                                        Modifier.fillMaxSize().background(
                                            androidx.compose.ui.graphics.Brush.linearGradient(
                                                listOf(wash.copy(alpha = 0.30f), Color.Transparent)
                                            )
                                        )
                                    )
                                }
                                // HQ compat (Cover Flow only): dot +
                                // label ON the cover art, glass chip.
                                com.overclocked.launcher.ui.components.HqCompatBadge(
                                    game,
                                    onArt = true,
                                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                                )
                                if (isFavorite(game)) {
                                    Box(
                                        Modifier.align(Alignment.BottomEnd).padding(8.dp)
                                            .size(26.dp)
                                            .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                                            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Filled.Star,
                                            contentDescription = "Favorite",
                                            tint = OverclockedColors.Warn,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        // HQ compat Cover Flow: dot + label line
                        // under the title (kept, per Chris) — the
                        // on-art chip is inside the card above.
                        com.overclocked.launcher.ui.components.HqCompatBadge(game)
                        Text(
                            game.title,
                            style = com.overclocked.launcher.controlcenter.sans(13f, 800, OverclockedColors.TextPrimary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        com.overclocked.launcher.ui.components.Switch2Tag(
                            game,
                            modifier = Modifier.padding(top = 4.dp).align(Alignment.CenterHorizontally),
                        )
                    }
                }
            }
            // Caption for the centred game. Variant A (mockup):
            // title + NEW tag, then meta · Y for Shelf Shift V2.
            val centered = games.getOrNull(centeredIndex)
            if (centered != null) {
                Spacer(modifier = Modifier.height(4.dp))
                if (variantA) {
                    val centeredFirstSeen = gameFirstSeen[centered.id] ?: 0L
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            centered.title,
                            style = com.overclocked.launcher.controlcenter.sans(13f, 800, OverclockedColors.TextPrimary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isNewGame(centeredFirstSeen)) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                Modifier
                                    .background(accent, RoundedCornerShape(999.dp))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    "NEW",
                                    style = com.overclocked.launcher.controlcenter.mono(8.5f, 800, accent.readableOn(), 0.08f),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Text(
                        "${gameMetaText(playtime["game:${centered.id}"], centeredFirstSeen)} · ${controllerKeyName("Y", LocalControllerType.current)} for Shelf Shift V2",
                        style = com.overclocked.launcher.controlcenter.sans(11.5f, 600, OverclockedColors.TextMuted),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(
                        "${centered.system.label} · tap for details · ${controllerKeyName("Y", LocalControllerType.current)} for options",
                        style = com.overclocked.launcher.controlcenter.sans(11.5f, 600, OverclockedColors.TextMuted),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

/** One game square in the console menu's Grid view: artwork tile, tap to launch, long-press for options. */
internal enum class LibraryArtMode(val label: String, val aspectRatio: Float) {
    // Bug 16: on Variant A the tile ratio derives from the
    // art pick (Box -> box ratio, Hero/Logo -> hero ratio,
    // Auto -> per game), so these aspectRatios serve only
    // the legacy collections body. AUTO's aspectRatio is
    // unused there too — legacy Auto resolves to Box.
    AUTO("Auto", 0.67f),
    BOXART("Box", 0.67f),
    HERO("Hero", 1.77f),
    LOGO("Logo", 1.5f),
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConsoleGameGridTile(
    game: GameEntry,
    artworkPath: String?,
    logoPath: String? = null,
    artworkFit: com.overclocked.launcher.data.ArtworkFit,
    aspectRatio: Float = 0.67f,
    // v0.4.5 (wave 1): hours played, shown under the title.
    playedMinutes: Int = 0,
    // B63: favorited games wear a star badge on the bottom right of
    // their artwork (box art, hero or logo).
    isFavorite: Boolean = false,
    // Variant A: NEW badge (recently added) and a last-played
    // meta line replacing the hours line when present.
    isNew: Boolean = false,
    metaText: String? = null,
    openTile: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    // v0.4.5 (wave 1): Y opens the game's detail menu.
    onYPress: (() -> Unit)? = null,
    // R3 hotfix (Dec 20): while a detail/menu layer sits
    // above this tile, Y is not consumed here (see
    // GameRowCard) — the press must reach the detail's
    // Y counter fallback instead of re-opening the same
    // detail as a no-op.
    ySuspended: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val art = rememberArtworkBitmap(context, artworkPath, maxDim = 384)
    val logo = rememberArtworkBitmap(context, logoPath, maxDim = 384)
    // Rift Resume: cracked edge only on the running game (Jan 1: Resume button overlay removed, cracks signal resumable).
    val resumeUi = com.overclocked.launcher.ui.components.LocalResumeUi.current
    val resumeKey = if (game.id.startsWith("app:")) game.id else "game:${game.id}"
    val resumeIndicator = resumeUi?.indicatorVisible(resumeKey, null) == true
    var resumeFocused by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    // Dual screen: drop this game's hover hero once its tile leaves the screen.
    androidx.compose.runtime.DisposableEffect(game.id) {
        onDispose { com.overclocked.launcher.data.DualScreenBus.clearHover(game.id) }
    }
    if (openTile) {
        OpenConsoleGameTile(
            game = game,
            art = art,
            logo = logo,
            artworkFit = artworkFit,
            aspectRatio = aspectRatio,
            metaText = metaText,
            isNew = isNew,
            isFavorite = isFavorite,
            resumeIndicator = resumeIndicator,
            resumeUi = resumeUi,
            resumeKey = resumeKey,
            resumeFocused = resumeFocused,
            onResumeFocus = { resumeFocused = it },
            onClick = onClick,
            onLongClick = onLongClick,
            onYPress = onYPress,
            ySuspended = ySuspended,
            modifier = modifier
        )
        return
    }
    // Dec 31 crack layering: focusOutline draws its ring after the
    // tile content (drawWithContent), so a crack inside the tile is
    // painted over by the ring halo. Ring and crack are siblings
    // here instead, crack last, mirroring the Home pin fix (#268).
    Box(Modifier.zIndex(if (resumeFocused) 1f else 0f)) {
    Card(
        shape = com.overclocked.launcher.ui.theme.themeTileShape(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio)
            .clip(com.overclocked.launcher.ui.theme.themeTileShape(12.dp))
            .then(if (com.overclocked.launcher.ui.theme.themeBaseId() == "cyber") Modifier.cyberGlitchSafe() else Modifier)
            .registerResumeTile(resumeKey)
            .onPreviewKeyEvent { e ->
                if (e.key != androidx.compose.ui.input.key.Key.ButtonY || ySuspended) return@onPreviewKeyEvent false
                if (e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) {
                    onYPress?.invoke()
                }
                true
            }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .onFocusChanged { resumeFocused = it.isFocused },
        colors = CardDefaults.cardColors(containerColor = tileCardColor()), border = com.overclocked.launcher.ui.theme.TileBorder
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (art != null) {
                com.overclocked.launcher.ui.components.ArtworkImage(
                    bitmap = art,
                    fit = artworkFit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                // v0.3.4: no art yet, a soft accent wash instead of a flat tile.
                val wash = LocalAccentColor.current
                Box(
                    Modifier.fillMaxSize().background(
                        androidx.compose.ui.graphics.Brush.linearGradient(
                            listOf(wash.copy(alpha = 0.30f), Color.Transparent)
                        )
                    )
                )
            }
            if (logo != null) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (art != null) 0.35f else 0f)))
                androidx.compose.foundation.Image(
                    bitmap = logo,
                    contentDescription = game.title,
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(10.dp)
                )
            } else {
                Column(
                    modifier = Modifier.align(Alignment.BottomStart)
                        .padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = if (isFavorite) 40.dp else 8.dp)
                ) {
                    Text(
                        game.title,
                        style = com.overclocked.launcher.controlcenter.sans(12f, 800, OverclockedColors.TextPrimary).copy(
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.75f),
                                offset = Offset(0f, 2f),
                                blurRadius = 6f
                            )
                        ),
                        color = OverclockedColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    com.overclocked.launcher.ui.components.HqCompatBadge(game)
                    if (metaText != null) {
                        Text(
                            metaText,
                            style = com.overclocked.launcher.controlcenter.sans(10.5f, 700, Color.White).copy(
                                shadow = Shadow(
                                    color = Color.Black.copy(alpha = 0.75f),
                                    offset = Offset(0f, 2f),
                                    blurRadius = 6f
                                )
                            ),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (playedMinutes > 0) {
                        Text(
                            "${com.overclocked.launcher.ui.components.formatPlaytime(playedMinutes)} played",
                            style = com.overclocked.launcher.controlcenter.sans(10.5f, 700, Color.White).copy(
                                shadow = Shadow(
                                    color = Color.Black.copy(alpha = 0.75f),
                                    offset = Offset(0f, 2f),
                                    blurRadius = 6f
                                )
                            ),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            // Crack + chip paint as siblings after the ring (below).
            if (isNew) {
                // Variant A: NEW badge on recently added games.
                val badgeAccent = LocalAccentColor.current
                Box(
                    Modifier.align(Alignment.TopStart).padding(8.dp)
                        .background(badgeAccent, RoundedCornerShape(999.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        "NEW",
                        style = com.overclocked.launcher.controlcenter.mono(8.5f, 800, badgeAccent.readableOn(), 0.08f),
                        maxLines = 1
                    )
                }
            }
            if (isFavorite) {
                // B63: star badge on the bottom right of the artwork.
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(8.dp)
                        .size(26.dp)
                        .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Star,
                        contentDescription = "Favorite",
                        tint = OverclockedColors.Warn,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
    Box(Modifier.matchParentSize().focusOutline(focused = resumeFocused))
    if (resumeIndicator && resumeUi != null) {
        Box(Modifier.matchParentSize()) {
            com.overclocked.launcher.ui.components.RunningIndicator(
                modifier = Modifier.fillMaxSize(),
                sealStartMs = resumeUi.sealStartFor(resumeKey, null),
                focused = resumeFocused,
                seed = resumeKey,
                targetKey = resumeKey,
            )
        }
    }
    }
}

@Composable
private fun ConsoleOpenToolbar(
    layout: GamesViewMode,
    sortMode: LibrarySortMode,
    artMode: LibraryArtMode,
    onView: (GamesViewMode) -> Unit,
    onSort: (LibrarySortMode) -> Unit,
    onArt: (LibraryArtMode) -> Unit,
) {
    val accent = LocalAccentColor.current
    val reduce = com.overclocked.launcher.ui.theme.LocalReduceEffects.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 12.dp, end = 8.dp)
            .drawBehind {
                drawLine(
                    Color.White.copy(alpha = 0.09f),
                    Offset(0f, size.height),
                    Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx()
                )
            },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        ConsoleOpenTabGroup(
            label = "VIEW",
            options = listOf("Grid", "List", "Cover Flow"),
            selected = when (layout) {
                GamesViewMode.GRID -> 0
                GamesViewMode.LIST -> 1
                GamesViewMode.COVER_FLOW -> 2
            },
            accent = accent,
            reduce = reduce,
            onSelect = { index ->
                onView(
                    when (index) {
                        1 -> GamesViewMode.LIST
                        2 -> GamesViewMode.COVER_FLOW
                        else -> GamesViewMode.GRID
                    }
                )
            }
        )
        ConsoleOpenTabGroup(
            label = "SORT",
            options = LibrarySortMode.entries.map { it.label },
            selected = LibrarySortMode.entries.indexOf(sortMode).coerceAtLeast(0),
            accent = accent,
            reduce = reduce,
            onSelect = { onSort(LibrarySortMode.entries[it]) }
        )
        ConsoleOpenTabGroup(
            label = "ART",
            options = LibraryArtMode.entries.map { it.label },
            selected = LibraryArtMode.entries.indexOf(artMode).coerceAtLeast(0),
            accent = accent,
            reduce = reduce,
            onSelect = { onArt(LibraryArtMode.entries[it]) }
        )
    }
}

@Composable
private fun ConsoleOpenTabGroup(
    label: String,
    options: List<String>,
    selected: Int,
    accent: Color,
    reduce: Boolean,
    onSelect: (Int) -> Unit,
) {
    val positions = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }
    val target = positions[selected]
    var focusedIndex by remember { mutableIntStateOf(-1) }
    val mark = if (focusedIndex >= 0) focusedIndex else selected
    val focusedTarget = positions[mark]
    val underlineX by animateFloatAsState(
        targetValue = focusedTarget?.first ?: 0f,
        animationSpec = tween(if (reduce) 0 else 280, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)),
        label = "console-tab-x"
    )
    val underlineW by animateFloatAsState(
        targetValue = focusedTarget?.second ?: 0f,
        animationSpec = tween(if (reduce) 0 else 280, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)),
        label = "console-tab-w"
    )
    Column {
        Text(
            label,
            style = com.overclocked.launcher.controlcenter.mono(11f, 700, OverclockedColors.TextMuted, 0.16f),
            maxLines = 1
        )
        Box(Modifier.padding(top = 6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                options.forEachIndexed { index, option ->
                    var focused by remember { mutableStateOf(false) }
                    Text(
                        option,
                        style = com.overclocked.launcher.controlcenter.sans(
                            13.5f,
                            600,
                            if (index == selected || focused) Color.White else Color(0xFF8F8D99)
                        ),
                        modifier = Modifier
                            .wrapContentWidth()
                            .onGloballyPositioned { coords ->
                                positions[index] = coords.positionInParent().x to coords.size.width.toFloat()
                            }
                            .onFocusChanged {
                                focused = it.isFocused
                                if (it.isFocused) focusedIndex = index
                                else if (focusedIndex == index) focusedIndex = -1
                            }
                            .foundationClickable(
                                indication = null,
                                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                            ) { onSelect(index) }
                            .padding(top = 4.dp, bottom = 10.dp),
                        maxLines = 1
                    )
                }
            }
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .offset { IntOffset(underlineX.roundToInt(), 0) }
                    .width(with(LocalDensity.current) { underlineW.toDp() })
                    .height(3.dp)
                    .background(accent, RoundedCornerShape(3.dp))
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OpenConsoleGameTile(
    game: GameEntry,
    art: androidx.compose.ui.graphics.ImageBitmap?,
    logo: androidx.compose.ui.graphics.ImageBitmap?,
    artworkFit: com.overclocked.launcher.data.ArtworkFit,
    aspectRatio: Float,
    metaText: String?,
    isNew: Boolean,
    isFavorite: Boolean,
    resumeIndicator: Boolean,
    resumeUi: com.overclocked.launcher.ui.components.ResumeUiState?,
    resumeKey: String,
    resumeFocused: Boolean,
    onResumeFocus: (Boolean) -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onYPress: (() -> Unit)?,
    ySuspended: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccentColor.current
    val reduce = com.overclocked.launcher.ui.theme.LocalReduceEffects.current
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.05f else 1f,
        animationSpec = tween(if (reduce) 0 else 200),
        label = "console-tile-scale"
    )
    val shape = RoundedCornerShape(14.dp)
    // Dec 31 crack layering: same sibling order as the Card tile —
    // column, then focus ring, then crack over the art area — so the
    // ring halo cannot paint over the Resume crack.
    Box(Modifier.zIndex(if (focused) 1f else 0f)) {
    Column(
        modifier
            .fillMaxWidth()
            .onPreviewKeyEvent { e ->
                if (e.key != androidx.compose.ui.input.key.Key.ButtonY || ySuspended) return@onPreviewKeyEvent false
                if (e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) {
                    onYPress?.invoke()
                }
                true
            }
            .onFocusChanged {
                focused = it.isFocused
                onResumeFocus(focused)
            }
            .foundationCombinedClickable(
                indication = null,
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(start = 4.dp, top = 4.dp, end = 4.dp, bottom = 7.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(aspectRatio)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    clip = false
                    shadowElevation = if (focused) 18f else 0f
                    this.shape = shape
                    ambientShadowColor = accent.copy(alpha = 0.35f)
                    spotShadowColor = accent.copy(alpha = 0.35f)
                }
                .clip(shape)
                .registerResumeTile(resumeKey)
        ) {
            if (art != null) {
                com.overclocked.launcher.ui.components.ArtworkImage(
                    bitmap = art,
                    fit = artworkFit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    Modifier.fillMaxSize().background(
                        androidx.compose.ui.graphics.Brush.linearGradient(
                            listOf(accent.copy(alpha = 0.30f), Color.Transparent)
                        )
                    )
                )
            }
            if (logo != null) {
                androidx.compose.foundation.Image(
                    bitmap = logo,
                    contentDescription = game.title,
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(10.dp)
                )
            }
            // Crack + chip paint as siblings after the ring (below).
            if (isNew) {
                Box(
                    Modifier.align(Alignment.TopStart).padding(8.dp)
                        .background(accent, RoundedCornerShape(999.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        "NEW",
                        style = com.overclocked.launcher.controlcenter.mono(8.5f, 800, accent.readableOn(), 0.08f),
                        maxLines = 1
                    )
                }
            }
            if (isFavorite) {
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(8.dp)
                        .size(26.dp)
                        .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Star, contentDescription = "Favorite", tint = OverclockedColors.Warn, modifier = Modifier.size(15.dp))
                }
            }
        }
        Text(
            game.title,
            style = com.overclocked.launcher.controlcenter.sans(15f, 600, OverclockedColors.TextPrimary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp)
        )
        // HQ compat (Jan 1, Variant B): dot + label under the
        // title, only when Overclocked HQ has a report.
        com.overclocked.launcher.ui.components.HqCompatBadge(
            game, modifier = Modifier.padding(top = 3.dp)
        )
        com.overclocked.launcher.ui.components.Switch2Tag(game, modifier = Modifier.padding(top = 4.dp))
        if (metaText != null) {
            Text(
                metaText,
                style = com.overclocked.launcher.controlcenter.sans(13f, 500, OverclockedColors.TextMuted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
    Box(Modifier.matchParentSize().focusOutline(focused = focused, cornerRadius = 14.dp, outset = 4.dp))
    if (resumeIndicator && resumeUi != null) {
        // Same geometry as the art box: column padding 4.dp, then
        // full-width aspect-ratio art, with the same focus scale.
        Box(
            Modifier
                .fillMaxWidth()
                .padding(4.dp)
                .aspectRatio(aspectRatio)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    clip = false
                }
        ) {
            com.overclocked.launcher.ui.components.RunningIndicator(
                modifier = Modifier.fillMaxSize(),
                sealStartMs = resumeUi.sealStartFor(resumeKey, null),
                focused = resumeFocused,
                seed = resumeKey,
                targetKey = resumeKey,
            )
        }
    }
    }
}

/**
 * Per-console ROM folder linking, shared by the Library and Settings
 * screens: one row per console with its linked folder (or "Link folder").
 */
@Composable
fun RomFolderList(
    romFolders: Map<String, List<String>>,
    onPickFolder: (GameSystem) -> Unit,
    onUnlinkFolder: (GameSystem, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier) {
        GameSystem.romSystems.forEach { system ->
            val linked = romFolders[system.name].orEmpty()
            Card(
                colors = CardDefaults.cardColors(containerColor = OverclockedColors.Card),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(system.label, style = OverclockedTypography.bodyLarge, color = OverclockedColors.TextPrimary)
                            Text(
                                if (linked.isEmpty()) "No folder linked"
                                else linked.joinToString("\n") { RomScanner.folderDisplayName(it) },
                                style = OverclockedTypography.bodyMedium,
                                color = OverclockedColors.TextMuted
                            )
                            Text(
                                system.extensions.joinToString(" ") { ".$it" },
                                style = OverclockedTypography.labelSmall,
                                color = OverclockedColors.TextMuted
                            )
                        }
                        DriveModeChip(
                            label = if (linked.isNotEmpty()) "Add folder" else "Link folder",
                            selected = false,
                            leadingIcon = com.overclocked.launcher.controlcenter.CcIcons.Plus,
                            leadingIconTint = accent,
                            onClick = { onPickFolder(system) }
                        )
                    }
                    linked.forEach { folderUri ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DriveModeChip(
                                label = "Unlink ${RomScanner.folderDisplayName(folderUri)}",
                                selected = false,
                                onClick = { onUnlinkFolder(system, folderUri) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DriveModeChip(
    label: String,
    selected: Boolean,
    /** B68: optional small leading icon (driver chips: download arrow, green check when downloaded). */
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    leadingIconTint: Color = OverclockedColors.TextPrimary,
    chamfered: Boolean = false,
    onClick: () -> Unit
) {
    // v0.3.0: the redesign's chip: glass pill, solid accent + glow when on.
    val accent = LocalAccentColor.current
    val chipShape = if (chamfered) com.overclocked.launcher.ui.theme.ClusterTuneChipShape else RoundedCornerShape(999.dp)
    Box(
        modifier = Modifier
            .then(if (selected) Modifier.glow(accent.copy(alpha = 0.42f), 12.dp, chipShape) else Modifier)
            .background(if (selected) accent else Color(0xB324232B), chipShape)
            .border(1.dp, if (selected) accent else Color.White.copy(alpha = 0.08f), chipShape)
            .clip(chipShape)
            .focusOutline()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        if (leadingIcon != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(leadingIcon, contentDescription = null, tint = leadingIconTint, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = label,
                    style = com.overclocked.launcher.controlcenter.sans(12f, 800, if (selected) accent.readableOn() else OverclockedColors.TextPrimary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Text(
                text = label,
                style = com.overclocked.launcher.controlcenter.sans(12f, 800, if (selected) accent.readableOn() else OverclockedColors.TextPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Emulator picker for one game (v0.1.4): the "Change emulator" step
 * from the long-press menu. Tapping an emulator makes it that game's
 * remembered override (and beats the console default for that game);
 * "Console default" clears the override. The per-game drive mode
 * lives here too — it saves on tap. The old tap → launch sheet is
 * gone from the main path: tapping a game launches immediately.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmulatorPickerSheet(
    game: GameEntry,
    rememberedEmulator: String?,
    consoleDefaultEmulator: String,
    gameDriveMode: ClusterTune.DriveMode?,
    onEmulatorChosen: (String) -> Unit,
    onUseConsoleDefault: () -> Unit,
    onDriveModeChosen: (ClusterTune.DriveMode?) -> Unit,
    metadata: GameMetadata? = null,
    onFetchMetadata: () -> Unit = {},
    onDismiss: () -> Unit,
    installedApps: List<com.overclocked.launcher.data.InstalledApp> = emptyList(),
    onOpenDownloads: () -> Unit = {},
) {

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        // v0.3.0: glass sheet with an accent hairline, like the control center.
        containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        scrimColor = com.overclocked.launcher.ui.components.ModalVeil,
        sheetMaxWidth = 760.dp,
        modifier = Modifier.then(com.overclocked.launcher.ui.components.sheetEdge())
    ) {
        EmulatorPickerContent(
            game = game, rememberedEmulator = rememberedEmulator,
            consoleDefaultEmulator = consoleDefaultEmulator, gameDriveMode = gameDriveMode,
            onEmulatorChosen = onEmulatorChosen, onUseConsoleDefault = onUseConsoleDefault,
            onDriveModeChosen = onDriveModeChosen, metadata = metadata,
            onFetchMetadata = onFetchMetadata, onDismiss = onDismiss,
            installedApps = installedApps, onOpenDownloads = onOpenDownloads,
        )
    }
}

/** v0.3.0: the emulator picker / game details body, split out so it renders in tests. */
@Composable
internal fun EmulatorPickerContent(
    game: GameEntry,
    rememberedEmulator: String?,
    consoleDefaultEmulator: String,
    gameDriveMode: ClusterTune.DriveMode?,
    onEmulatorChosen: (String) -> Unit,
    onUseConsoleDefault: () -> Unit,
    onDriveModeChosen: (ClusterTune.DriveMode?) -> Unit,
    metadata: GameMetadata? = null,
    onFetchMetadata: () -> Unit = {},
    onDismiss: () -> Unit,
    installedApps: List<com.overclocked.launcher.data.InstalledApp> = emptyList(),
    onOpenDownloads: () -> Unit = {},
) {
    val accent = LocalAccentColor.current
    var pickedMode by remember(game.id) { mutableStateOf(gameDriveMode) }
    val firstFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    var sheetHasFocus by remember { mutableStateOf(false) }
    val sheetHasFocusState = androidx.compose.runtime.rememberUpdatedState(sheetHasFocus)
    val sheetView = androidx.compose.ui.platform.LocalView.current
    val pickerChoices = rememberInstalledEmulatorChoices(
        game.system,
        installedApps,
        hubLabel = if (game.isSwitch2Game(metadata)) "Switch 2" else null,
    )
    val emulators = pickerChoices.map { it.name }
    val fetchButtonShown = metadata == null || !metadata.hasAnything
    LaunchedEffect(game.id) {
        repeat(20) {
            if (sheetHasFocusState.value) return@LaunchedEffect
            runCatching {
                if (sheetView.isInTouchMode) sheetView.requestFocusFromTouch()
                firstFocus.requestFocus()
            }
            kotlinx.coroutines.delay(60)
        }
    }

        Column(
            modifier = Modifier
                .onFocusChanged { sheetHasFocus = it.hasFocus }
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Kicker("Game details · ${game.system.label}")
            Spacer(modifier = Modifier.height(8.dp))
            Text(game.title, style = com.overclocked.launcher.controlcenter.riftTitle(26f, 800, OverclockedColors.TextPrimary))
            com.overclocked.launcher.ui.components.Switch2Tag(game, metadata, modifier = Modifier.padding(top = 6.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "${game.system.label} · via ${rememberedEmulator ?: "$consoleDefaultEmulator (console default)"}",
                style = OverclockedTypography.bodyMedium,
                color = OverclockedColors.TextMuted
            )
            Spacer(modifier = Modifier.height(16.dp))
            // Game details (v0.1.6): scraped metadata — description,
            // HowLongToBeat times and review score, LaunchBox-style
            // facts. Fields stay blank when a source had nothing;
            // nothing here is invented.
            
            if (metadata == null) {
                Text(
                    "No details fetched yet for this game.",
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onFetchMetadata,
                    modifier = Modifier.focusRequester(firstFocus).focusOutline(),
                    colors = ButtonDefaults.buttonColors(containerColor = OverclockedColors.CardElevated)
                ) { Text("Fetch details", color = OverclockedColors.TextPrimary) }
            } else if (!metadata.hasAnything) {
                Text(
                    "No details found. The sources came back empty for this game. Try again later; nothing was made up.",
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onFetchMetadata,
                    modifier = Modifier.focusRequester(firstFocus).focusOutline(),
                    colors = ButtonDefaults.buttonColors(containerColor = OverclockedColors.CardElevated)
                ) { Text("Try fetching again", color = OverclockedColors.TextPrimary) }
            } else {
                metadata.description?.takeIf { it.isNotBlank() }?.let { description ->
                    Text(description, style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                }
                // v0.3.0: each fact is its own glass cell, two per row, like
                // the redesign's details panel. Blank fields are simply absent.
                val cells = listOfNotNull(
                    metadata.hltbMainHours?.let { "HowLongToBeat · Main story" to "~%.1f h".format(it) },
                    metadata.hltbExtraHours?.let { "HowLongToBeat · Main + extras" to "~%.1f h".format(it) },
                    metadata.hltbCompletionistHours?.let { "HowLongToBeat · Completionist" to "~%.1f h".format(it) },
                    metadata.genre?.let { "Genre" to it },
                    metadata.releaseYear?.let { "Release year" to it.toString() },
                    metadata.developer?.let { "Developer" to it },
                    metadata.publisher?.let { "Publisher" to it },
                    metadata.players?.let { "Players" to it.toString() },
                    metadata.hltbReviewScore?.let { "HowLongToBeat review score" to "$it / 100" }
                )
                cells.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { (k, v) ->
                            Column(
                                Modifier
                                    .weight(1f)
                                    .glass(RoundedCornerShape(12.dp))
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(k.uppercase(), style = com.overclocked.launcher.controlcenter.mono(9.5f, 600, accent, 0.12f), maxLines = 1)
                                Spacer(Modifier.height(4.dp))
                                Text(v, style = com.overclocked.launcher.controlcenter.riftTitle(16f, 800, OverclockedColors.TextPrimary), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                Text(
                    "A standalone critic rating needs its own keyed source and is left blank rather than guessed.",
                    style = OverclockedTypography.labelSmall,
                    color = OverclockedColors.TextMuted
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Kicker("Emulator for this game")
            Spacer(modifier = Modifier.height(8.dp))
            DefaultEmulatorChoiceList(
                system = game.system,
                choices = pickerChoices,
                selected = rememberedEmulator ?: consoleDefaultEmulator,
                onSelect = { emulator ->
                    onEmulatorChosen(emulator)
                    onDismiss()
                },
                onOpenDownloads = onOpenDownloads,
                emptyLabel = if (game.isSwitch2Game(metadata)) "Switch 2" else game.system.label,
            )
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .then(if (!fetchButtonShown && emulators.isEmpty()) Modifier.focusRequester(firstFocus) else Modifier)
                    .focusOutline()
                    .clickable {
                        onUseConsoleDefault()
                        onDismiss()
                    },
                colors = CardDefaults.cardColors(containerColor = com.overclocked.launcher.ui.theme.tileCardColor()), border = com.overclocked.launcher.ui.theme.TileBorder
            ) {
                Text(
                    text = "Console default ($consoleDefaultEmulator)",
                    modifier = Modifier.padding(14.dp),
                    style = OverclockedTypography.bodyLarge,
                    color = OverclockedColors.TextPrimary
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Kicker("Drive mode for this game")
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DriveModeChip(
                    label = "Default",
                    selected = pickedMode == null,
                    chamfered = true,
                    onClick = {
                        pickedMode = null
                        onDriveModeChosen(null)
                    }
                )
                ClusterTune.DriveMode.entries.forEach { mode ->
                    DriveModeChip(
                        label = mode.label,
                        selected = pickedMode == mode,
                        chamfered = true,
                        onClick = {
                            pickedMode = mode
                            onDriveModeChosen(mode)
                        }
                    )
                }
            }
            Text(
                "Applied when this game launches. Default follows the console mode, then the global drive mode.",
                style = OverclockedTypography.bodyMedium,
                color = OverclockedColors.TextMuted
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
}


/** v0.3.0: brand colors per console for tiles without artwork (the redesign's gradient tiles). */
internal fun consoleBrand(system: GameSystem?): Pair<List<Color>, String> = when (system) {
    null, GameSystem.PC -> listOf(Color(0xFF2A3A4C), Color(0xFF151C26)) to "STEAM"
    GameSystem.SWITCH -> listOf(Color(0xFFD8323C), Color(0xFF2E6FD8)) to "SWITCH"
    GameSystem.PS2 -> listOf(Color(0xFF2A2A30), Color(0xFF141418)) to "PS2"
    GameSystem.PS3 -> listOf(Color(0xFF2A2A30), Color(0xFF141418)) to "PS3"
    GameSystem.PSP -> listOf(Color(0xFF1E4FB0), Color(0xFF10306E)) to "PSP"
    GameSystem.PS1 -> listOf(Color(0xFF4A4E58), Color(0xFF24262C)) to "PS1"
    GameSystem.GAMECUBE -> listOf(Color(0xFF3B46A8), Color(0xFF1D2560)) to "GC"
    GameSystem.WII -> listOf(Color(0xFF2B7F96), Color(0xFF134656)) to "WII"
    GameSystem.WIIU -> listOf(Color(0xFF2B8FB0), Color(0xFF134E66)) to "WII U"
    GameSystem.N64 -> listOf(Color(0xFF2F7A3E), Color(0xFF174222)) to "N64"
    GameSystem.GBA -> listOf(Color(0xFF5A3FA0), Color(0xFF2E2058)) to "GBA"
    GameSystem.DS -> listOf(Color(0xFF6A6E78), Color(0xFF35373E)) to "DS"
    GameSystem.N3DS -> listOf(Color(0xFFC0393E), Color(0xFF6E1C20)) to "3DS"
    GameSystem.DREAMCAST -> listOf(Color(0xFFC77A2E), Color(0xFF6E3E12)) to "DC"
    GameSystem.SATURN -> listOf(Color(0xFF5E6068), Color(0xFF2E3036)) to "SS"
    GameSystem.XBOX360 -> listOf(Color(0xFF2E9A2E), Color(0xFF145814)) to "XBOX 360"
    GameSystem.XBOX -> listOf(Color(0xFF3E7A3E), Color(0xFF1C3A1C)) to "XBOX"
    GameSystem.PSVITA -> listOf(Color(0xFF3A6EA8), Color(0xFF1A3250)) to "VITA"
    GameSystem.NES -> listOf(Color(0xFF8A3A34), Color(0xFF3E1A16)) to "NES"
    GameSystem.SNES -> listOf(Color(0xFF6A5AA8), Color(0xFF2E2650)) to "SNES"
    GameSystem.GB -> listOf(Color(0xFF7A8A4A), Color(0xFF363E1E)) to "GB"
    GameSystem.GBC -> listOf(Color(0xFF8A4A7A), Color(0xFF3E1E36)) to "GBC"
    GameSystem.GENESIS -> listOf(Color(0xFF3A4A8A), Color(0xFF171E3E)) to "MD"
    GameSystem.MASTER_SYSTEM -> listOf(Color(0xFF8A4A3A), Color(0xFF3E1E16)) to "SMS"
    GameSystem.GAME_GEAR -> listOf(Color(0xFF3A7A8A), Color(0xFF16363E)) to "GG"
    GameSystem.ATARI2600 -> listOf(Color(0xFFA86A2E), Color(0xFF4A2E12)) to "2600"
    GameSystem.NEOGEO -> listOf(Color(0xFF4A6EA8), Color(0xFF1E3250)) to "NEO GEO"
    GameSystem.ARCADE -> listOf(Color(0xFF8A3A6E), Color(0xFF3E1630)) to "ARCADE"
    GameSystem.PCENGINE -> listOf(Color(0xFFA83A3A), Color(0xFF4A1616)) to "PCE"
    GameSystem.SEGACD -> listOf(Color(0xFF3A5A7A), Color(0xFF162636)) to "SEGA CD"
    GameSystem.SEGA32X -> listOf(Color(0xFF6E3A8A), Color(0xFF30163E)) to "32X"
    GameSystem.NGPC -> listOf(Color(0xFF4A8A7A), Color(0xFF1E3E36)) to "NGPC"
    GameSystem.WONDERSWAN -> listOf(Color(0xFF7A6E4A), Color(0xFF36301E)) to "WS"
    GameSystem.C64 -> listOf(Color(0xFF4A5AA8), Color(0xFF1E2650)) to "C64"
    GameSystem.MSX -> listOf(Color(0xFF3A8A5A), Color(0xFF163E26)) to "MSX"
    GameSystem.PS4 -> listOf(Color(0xFF1E4FB0), Color(0xFF0C2458)) to "PS4"
    GameSystem.PS5 -> listOf(Color(0xFF2A2A30), Color(0xFF101014)) to "PS5"
    GameSystem.ATARI7800 -> listOf(Color(0xFFA86A2E), Color(0xFF4A2E12)) to "7800"
    GameSystem.ATARI_LYNX -> listOf(Color(0xFF8A4A2E), Color(0xFF3E1E12)) to "LYNX"
    GameSystem.ATARI_JAGUAR -> listOf(Color(0xFF6E3A2E), Color(0xFF2E1612)) to "JAGUAR"
    GameSystem.VIRTUAL_BOY -> listOf(Color(0xFF8A2020), Color(0xFF3A0C0C)) to "VB"
    GameSystem.POKEMON_MINI -> listOf(Color(0xFF8A7A2E), Color(0xFF3E3612)) to "MINI"
    GameSystem.THREEDO -> listOf(Color(0xFF3A6A8A), Color(0xFF163044)) to "3DO"
    GameSystem.NEOGEO_CD -> listOf(Color(0xFF3A5A98), Color(0xFF162848)) to "NEO CD"
    GameSystem.DOS -> listOf(Color(0xFF4A4A58), Color(0xFF1E1E28)) to "DOS"
    GameSystem.MAC -> listOf(Color(0xFF4A4E58), Color(0xFF1C1E24)) to "MAC"
    else -> listOf(Color(0xFF3A3942), Color(0xFF1C1B21)) to system.label.uppercase()
}

@Composable
private fun ConsolePlaceholder(system: GameSystem?) {
    val (colors, name) = consoleBrand(system)
    val brush = if (system == GameSystem.SWITCH)
        androidx.compose.ui.graphics.Brush.horizontalGradient(0f to colors[0], 0.5f to colors[0], 0.5f to colors[1], 1f to colors[1])
    else androidx.compose.ui.graphics.Brush.verticalGradient(colors)
    Box(Modifier.fillMaxSize().background(brush), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.08f), Color.Transparent, Color.Black.copy(alpha = 0.25f)))))
        Text(name, style = com.overclocked.launcher.controlcenter.riftTitle(18f, 800, Color.White), maxLines = 1)
    }
}

/** v0.3.0: the mono game-count badge on a console tile. */
@Composable
private fun CountBadge(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .background(Color(0xCC121116), RoundedCornerShape(999.dp))
            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(999.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) { Text(text, style = com.overclocked.launcher.controlcenter.mono(8.5f, 600, Color(0xFFE8E6EE), 0.04f)) }
}
