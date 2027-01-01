package com.overclocked.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.result.ActivityResult
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.overclocked.launcher.clustertune.ClusterTune
import com.overclocked.launcher.clustertune.DriveModeRestore
import com.overclocked.launcher.data.*
import com.overclocked.launcher.ui.components.CoverDetailBackdropState
import com.overclocked.launcher.ui.components.DriveModeUi
import com.overclocked.launcher.ui.components.FocusedHomeItem
import com.overclocked.launcher.ui.components.ResumeUiState
import com.overclocked.launcher.ui.components.SocialTab
import com.overclocked.launcher.ui.screens.FullLayoutPane
import com.overclocked.launcher.ui.screens.LibrarySubTab
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Snapshot-backed launcher state. Section composables read this holder
 * instead of capturing every local, so generated lambdas stay well under
 * the JVM argument limit. New features belong in their own section and
 * their own small holder, not as more fields on this facade.
 */
@Stable
internal class LauncherUi {
    lateinit var homePagesState: State<List<HomePage>>
    val homePages: List<HomePage>
        get() = homePagesState.value
    lateinit var homeWidgetsState: State<List<HomeWidget>>
    val homeWidgets: List<HomeWidget>
        get() = homeWidgetsState.value
    lateinit var pinnedItemsState: State<List<PinnedItem>>
    val pinnedItems: List<PinnedItem>
        get() = pinnedItemsState.value
    lateinit var homeEditingState: MutableState<Boolean>
    var homeEditing: Boolean
        get() = homeEditingState.value
        set(value) { homeEditingState.value = value }
    lateinit var crossPageCarryState: MutableState<CrossPageCarry?>
    var crossPageCarry: CrossPageCarry?
        get() = crossPageCarryState.value
        set(value) { crossPageCarryState.value = value }
    lateinit var currentHomePageState: MutableState<Int>
    var currentHomePage: Int
        get() = currentHomePageState.value
        set(value) { currentHomePageState.value = value }
    lateinit var pickedUpWidgetIdState: MutableState<String?>
    var pickedUpWidgetId: String?
        get() = pickedUpWidgetIdState.value
        set(value) { pickedUpWidgetIdState.value = value }
    lateinit var pickedUpPinnedState: MutableState<String?>
    var pickedUpPinned: String?
        get() = pickedUpPinnedState.value
        set(value) { pickedUpPinnedState.value = value }
    lateinit var pickedUpStatState: MutableState<String?>
    var pickedUpStat: String?
        get() = pickedUpStatState.value
        set(value) { pickedUpStatState.value = value }
    lateinit var pickedUpDriveModeState: MutableState<Boolean>
    var pickedUpDriveMode: Boolean
        get() = pickedUpDriveModeState.value
        set(value) { pickedUpDriveModeState.value = value }
    lateinit var continuousHorizontalTargetState: MutableState<Triple<Float, Float, Int>?>
    var continuousHorizontalTarget: Triple<Float, Float, Int>?
        get() = continuousHorizontalTargetState.value
        set(value) { continuousHorizontalTargetState.value = value }
    lateinit var screenState: MutableState<Screen>
    var screen: Screen
        get() = screenState.value
        set(value) { screenState.value = value }
    lateinit var fullLayoutSettingsDeepState: MutableState<Boolean>
    var fullLayoutSettingsDeep: Boolean
        get() = fullLayoutSettingsDeepState.value
        set(value) { fullLayoutSettingsDeepState.value = value }
    lateinit var artworkReturnToState: MutableState<Screen>
    var artworkReturnTo: Screen
        get() = artworkReturnToState.value
        set(value) { artworkReturnToState.value = value }
    lateinit var platformsReturnToState: MutableState<Screen>
    var platformsReturnTo: Screen
        get() = platformsReturnToState.value
        set(value) { platformsReturnToState.value = value }
    lateinit var socialReturnToState: MutableState<Screen>
    var socialReturnTo: Screen
        get() = socialReturnToState.value
        set(value) { socialReturnToState.value = value }
    lateinit var fullLayoutPaneState: MutableState<FullLayoutPane>
    var fullLayoutPane: FullLayoutPane
        get() = fullLayoutPaneState.value
        set(value) { fullLayoutPaneState.value = value }
    lateinit var fullLayoutOverlayState: MutableState<Boolean>
    var fullLayoutOverlay: Boolean
        get() = fullLayoutOverlayState.value
        set(value) { fullLayoutOverlayState.value = value }
    lateinit var fullLayoutConsoleState: MutableState<GameSystem?>
    var fullLayoutConsole: GameSystem?
        get() = fullLayoutConsoleState.value
        set(value) { fullLayoutConsoleState.value = value }
    lateinit var fullLayoutDetailGameState: MutableState<GameEntry?>
    var fullLayoutDetailGame: GameEntry?
        get() = fullLayoutDetailGameState.value
        set(value) { fullLayoutDetailGameState.value = value }
    lateinit var emulatorPickerGameState: MutableState<GameEntry?>
    var emulatorPickerGame: GameEntry?
        get() = emulatorPickerGameState.value
        set(value) { emulatorPickerGameState.value = value }
    lateinit var statDetailState: MutableState<String?>
    var statDetail: String?
        get() = statDetailState.value
        set(value) { statDetailState.value = value }
    lateinit var quickSettingsOpenState: MutableState<Boolean>
    var quickSettingsOpen: Boolean
        get() = quickSettingsOpenState.value
        set(value) { quickSettingsOpenState.value = value }
    lateinit var addWidgetPickerOpenState: MutableState<Boolean>
    var addWidgetPickerOpen: Boolean
        get() = addWidgetPickerOpenState.value
        set(value) { addWidgetPickerOpenState.value = value }
    lateinit var dockAutoHideState: State<DockAutoHide>
    val dockAutoHide: DockAutoHide
        get() = dockAutoHideState.value
    lateinit var homeLayoutModeState: State<HomeLayoutMode>
    val homeLayoutMode: HomeLayoutMode
        get() = homeLayoutModeState.value
    lateinit var dockVisibleState: MutableState<Boolean>
    var dockVisible: Boolean
        get() = dockVisibleState.value
        set(value) { dockVisibleState.value = value }
    lateinit var lastInteractionMsState: MutableState<Long>
    var lastInteractionMs: Long
        get() = lastInteractionMsState.value
        set(value) { lastInteractionMsState.value = value }
    lateinit var homeContentHasFocusState: MutableState<Boolean>
    var homeContentHasFocus: Boolean
        get() = homeContentHasFocusState.value
        set(value) { homeContentHasFocusState.value = value }
    lateinit var dockHasFocusState: MutableState<Boolean>
    var dockHasFocus: Boolean
        get() = dockHasFocusState.value
        set(value) { dockHasFocusState.value = value }
    lateinit var restoreDockFocusHomeState: MutableState<Boolean>
    var restoreDockFocusHome: Boolean
        get() = restoreDockFocusHomeState.value
        set(value) { restoreDockFocusHomeState.value = value }
    lateinit var libraryContentHasFocusState: MutableState<Boolean>
    var libraryContentHasFocus: Boolean
        get() = libraryContentHasFocusState.value
        set(value) { libraryContentHasFocusState.value = value }
    lateinit var appsContentHasFocusState: MutableState<Boolean>
    var appsContentHasFocus: Boolean
        get() = appsContentHasFocusState.value
        set(value) { appsContentHasFocusState.value = value }
    lateinit var settingsContentHasFocusState: MutableState<Boolean>
    var settingsContentHasFocus: Boolean
        get() = settingsContentHasFocusState.value
        set(value) { settingsContentHasFocusState.value = value }
    lateinit var socialTabState: MutableState<SocialTab>
    var socialTab: SocialTab
        get() = socialTabState.value
        set(value) { socialTabState.value = value }
    lateinit var achievementsFocusGameIdState: MutableState<String?>
    var achievementsFocusGameId: String?
        get() = achievementsFocusGameIdState.value
        set(value) { achievementsFocusGameIdState.value = value }
    lateinit var librarySubTabRequestState: MutableState<LibrarySubTab?>
    var librarySubTabRequest: LibrarySubTab?
        get() = librarySubTabRequestState.value
        set(value) { librarySubTabRequestState.value = value }
    lateinit var settingsInitialPageState: MutableState<String?>
    var settingsInitialPage: String?
        get() = settingsInitialPageState.value
        set(value) { settingsInitialPageState.value = value }
    lateinit var updatePageRequestState: MutableState<Int>
    var updatePageRequest: Int
        get() = updatePageRequestState.value
        set(value) { updatePageRequestState.value = value }
    lateinit var updatePromptState: MutableState<Pair<String, Int?>?>
    var updatePrompt: Pair<String, Int?>?
        get() = updatePromptState.value
        set(value) { updatePromptState.value = value }
    lateinit var customizationState: State<RiftCustomizationState>
    val customization: RiftCustomizationState
        get() = customizationState.value
    lateinit var reduceEffectsState: State<Boolean>
    val reduceEffects: Boolean
        get() = reduceEffectsState.value
    lateinit var emulatorChoicesState: State<Map<String, String>>
    val emulatorChoices: Map<String, String>
        get() = emulatorChoicesState.value
    lateinit var consoleDefaultEmulatorsState: State<Map<String, String>>
    val consoleDefaultEmulators: Map<String, String>
        get() = consoleDefaultEmulatorsState.value
    lateinit var gameMetadataState: State<Map<String, GameMetadata>>
    val gameMetadata: Map<String, GameMetadata>
        get() = gameMetadataState.value
    lateinit var enhancedEnabledState: State<Boolean>
    val enhancedEnabled: Boolean
        get() = enhancedEnabledState.value
    lateinit var gameDriveModesState: State<Map<String, ClusterTune.DriveMode>>
    val gameDriveModes: Map<String, ClusterTune.DriveMode>
        get() = gameDriveModesState.value
    lateinit var consoleDriveModesState: State<Map<String, ClusterTune.DriveMode>>
    val consoleDriveModes: Map<String, ClusterTune.DriveMode>
        get() = consoleDriveModesState.value
    lateinit var gameFanModesState: State<Map<String, GameFanMode>>
    val gameFanModes: Map<String, GameFanMode>
        get() = gameFanModesState.value
    lateinit var accentArgbState: State<Int>
    val accentArgb: Int
        get() = accentArgbState.value
    lateinit var appGameOverridesState: State<Map<String, Boolean>>
    val appGameOverrides: Map<String, Boolean>
        get() = appGameOverridesState.value
    lateinit var resumeOptOutsState: State<Set<String>>
    val resumeOptOuts: Set<String>
        get() = resumeOptOutsState.value
    lateinit var riftThemeState: State<RiftThemePack>
    val riftTheme: RiftThemePack
        get() = riftThemeState.value
    lateinit var homeBackgroundState: State<HomeBackground>
    val homeBackground: HomeBackground
        get() = homeBackgroundState.value
    lateinit var scrapeTypesOffState: State<Set<String>>
    val scrapeTypesOff: Set<String>
        get() = scrapeTypesOffState.value
    lateinit var steamGridDbKeyState: State<String>
    val steamGridDbKey: String
        get() = steamGridDbKeyState.value
    lateinit var scrapePlatformsState: State<Set<String>>
    val scrapePlatforms: Set<String>
        get() = scrapePlatformsState.value
    lateinit var scrapeRegionState: State<SteamGridDb.ArtworkRegion>
    val scrapeRegion: SteamGridDb.ArtworkRegion
        get() = scrapeRegionState.value
    lateinit var dataFolderUriState: State<String?>
    val dataFolderUri: String?
        get() = dataFolderUriState.value
    lateinit var gameArtworkFitState: State<Map<String, ArtworkFit>>
    val gameArtworkFit: Map<String, ArtworkFit>
        get() = gameArtworkFitState.value
    lateinit var consoleArtworkState: State<Map<String, String>>
    val consoleArtwork: Map<String, String>
        get() = consoleArtworkState.value
    lateinit var consoleArtworkFitState: State<Map<String, ArtworkFit>>
    val consoleArtworkFit: Map<String, ArtworkFit>
        get() = consoleArtworkFitState.value
    lateinit var tileOpacityState: State<Float>
    val tileOpacity: Float
        get() = tileOpacityState.value
    lateinit var gameHomeLookState: State<Map<String, String>>
    val gameHomeLook: Map<String, String>
        get() = gameHomeLookState.value
    lateinit var gameHeroArtworkState: State<Map<String, String>>
    val gameHeroArtwork: Map<String, String>
        get() = gameHeroArtworkState.value
    lateinit var gameLogoArtworkState: State<Map<String, String>>
    val gameLogoArtwork: Map<String, String>
        get() = gameLogoArtworkState.value
    lateinit var focusedHomeItemState: MutableState<FocusedHomeItem?>
    var focusedHomeItem: FocusedHomeItem?
        get() = focusedHomeItemState.value
        set(value) { focusedHomeItemState.value = value }
    lateinit var xMenuWidgetIdState: MutableState<String?>
    var xMenuWidgetId: String?
        get() = xMenuWidgetIdState.value
        set(value) { xMenuWidgetIdState.value = value }
    lateinit var appHomeLookState: State<Map<String, String>>
    val appHomeLook: Map<String, String>
        get() = appHomeLookState.value
    lateinit var appHeroArtworkState: State<Map<String, String>>
    val appHeroArtwork: Map<String, String>
        get() = appHeroArtworkState.value
    lateinit var appLogoArtworkState: State<Map<String, String>>
    val appLogoArtwork: Map<String, String>
        get() = appLogoArtworkState.value
    lateinit var homeViewportWidthDpState: MutableState<Float>
    var homeViewportWidthDp: Float
        get() = homeViewportWidthDpState.value
        set(value) { homeViewportWidthDpState.value = value }
    lateinit var uiScaleState: State<Float>
    val uiScale: Float
        get() = uiScaleState.value
    lateinit var homeViewportHeightDpState: MutableState<Float>
    var homeViewportHeightDp: Float
        get() = homeViewportHeightDpState.value
        set(value) { homeViewportHeightDpState.value = value }
    lateinit var statsStripVisibleState: State<Boolean>
    val statsStripVisible: Boolean
        get() = statsStripVisibleState.value
    lateinit var statSizesState: State<Map<String, TileSize>>
    val statSizes: Map<String, TileSize>
        get() = statSizesState.value
    lateinit var hiddenStatsState: State<Set<String>>
    val hiddenStats: Set<String>
        get() = hiddenStatsState.value
    lateinit var statOrderState: State<List<String>>
    val statOrder: List<String>
        get() = statOrderState.value
    lateinit var driveModeVisibleState: State<Boolean>
    val driveModeVisible: Boolean
        get() = driveModeVisibleState.value
    lateinit var driveModeAtTopState: State<Boolean>
    val driveModeAtTop: Boolean
        get() = driveModeAtTopState.value
    lateinit var driveModeSizeState: State<TileSize>
    val driveModeSize: TileSize
        get() = driveModeSizeState.value
    lateinit var dockClearanceState: State<Dp>
    val dockClearance: Dp
        get() = dockClearanceState.value
    lateinit var updateStateState: State<AppUpdate.UpdateState>
    val updateState: AppUpdate.UpdateState
        get() = updateStateState.value
    lateinit var driveModeCompactState: State<Boolean>
    val driveModeCompact: Boolean
        get() = driveModeCompactState.value
    lateinit var installedAppsState: MutableState<List<InstalledApp>>
    var installedApps: List<InstalledApp>
        get() = installedAppsState.value
        set(value) { installedAppsState.value = value }
    lateinit var batterySamplesState: State<List<BatterySample>>
    val batterySamples: List<BatterySample>
        get() = batterySamplesState.value
    lateinit var milestoneComebackGamesState: State<Set<String>>
    val milestoneComebackGames: Set<String>
        get() = milestoneComebackGamesState.value
    lateinit var statGridColsState: State<Map<String, Int>>
    val statGridCols: Map<String, Int>
        get() = statGridColsState.value
    lateinit var ctModeState: MutableState<ClusterTune.DriveMode?>
    var ctMode: ClusterTune.DriveMode?
        get() = ctModeState.value
        set(value) { ctModeState.value = value }
    lateinit var capturesCountState: MutableState<Int?>
    var capturesCount: Int?
        get() = capturesCountState.value
        set(value) { capturesCountState.value = value }
    lateinit var gameIconArtworkState: State<Map<String, String>>
    val gameIconArtwork: Map<String, String>
        get() = gameIconArtworkState.value
    lateinit var quickSettingsTogglesState: State<List<String>>
    val quickSettingsToggles: List<String>
        get() = quickSettingsTogglesState.value
    lateinit var dockPositionState: State<DockPosition>
    val dockPosition: DockPosition
        get() = dockPositionState.value
    lateinit var quickTogglesPickerTickState: MutableIntState
    var quickTogglesPickerTick: Int
        get() = quickTogglesPickerTickState.intValue
        set(value) { quickTogglesPickerTickState.intValue = value }
    lateinit var lastHomeTileIdState: MutableState<String?>
    var lastHomeTileId: String?
        get() = lastHomeTileIdState.value
        set(value) { lastHomeTileIdState.value = value }
    lateinit var homeDetailRequestState: MutableState<GameEntry?>
    var homeDetailRequest: GameEntry?
        get() = homeDetailRequestState.value
        set(value) { homeDetailRequestState.value = value }
    lateinit var lastEditFrameFocusState: MutableState<FocusRequester?>
    var lastEditFrameFocus: FocusRequester?
        get() = lastEditFrameFocusState.value
        set(value) { lastEditFrameFocusState.value = value }
    lateinit var pendingPhotoRetargetIdState: MutableState<String?>
    var pendingPhotoRetargetId: String?
        get() = pendingPhotoRetargetIdState.value
        set(value) { pendingPhotoRetargetIdState.value = value }
    lateinit var pendingPhotoPlacementState: MutableState<HomePlacement?>
    var pendingPhotoPlacement: HomePlacement?
        get() = pendingPhotoPlacementState.value
        set(value) { pendingPhotoPlacementState.value = value }
    lateinit var favoriteAppPackagesState: State<Set<String>>
    val favoriteAppPackages: Set<String>
        get() = favoriteAppPackagesState.value
    lateinit var favoriteGameIdsState: State<Set<String>>
    val favoriteGameIds: Set<String>
        get() = favoriteGameIdsState.value
    lateinit var beatenGameIdsState: State<Set<String>>
    val beatenGameIds: Set<String>
        get() = beatenGameIdsState.value
    lateinit var milestoneTrackingStartMsState: State<Long>
    val milestoneTrackingStartMs: Long
        get() = milestoneTrackingStartMsState.value
    lateinit var romFoldersState: State<Map<String, List<String>>>
    val romFolders: Map<String, List<String>>
        get() = romFoldersState.value
    lateinit var parentRomFolderState: State<String?>
    val parentRomFolder: String?
        get() = parentRomFolderState.value
    lateinit var romStorageWaitingState: MutableState<Boolean>
    var romStorageWaiting: Boolean
        get() = romStorageWaitingState.value
        set(value) { romStorageWaitingState.value = value }
    lateinit var parentMatchedSystemsState: State<Set<String>>
    val parentMatchedSystems: Set<String>
        get() = parentMatchedSystemsState.value
    lateinit var gamesGridColumnsState: State<Int>
    val gamesGridColumns: Int
        get() = gamesGridColumnsState.value
    lateinit var gameSpineArtworkState: State<Map<String, String>>
    val gameSpineArtwork: Map<String, String>
        get() = gameSpineArtworkState.value
    lateinit var droidDeckFolderState: State<String?>
    val droidDeckFolder: String?
        get() = droidDeckFolderState.value
    lateinit var consoleLabelPositionState: State<ConsoleLabelPosition>
    val consoleLabelPosition: ConsoleLabelPosition
        get() = consoleLabelPositionState.value
    lateinit var showGameCountsState: State<Boolean>
    val showGameCounts: Boolean
        get() = showGameCountsState.value
    lateinit var consoleTileSpansState: State<Map<String, Int>>
    val consoleTileSpans: Map<String, Int>
        get() = consoleTileSpansState.value
    lateinit var consoleGamesLayoutState: State<GamesViewMode>
    val consoleGamesLayout: GamesViewMode
        get() = consoleGamesLayoutState.value
    lateinit var libraryViewModeState: State<GamesViewMode>
    val libraryViewMode: GamesViewMode
        get() = libraryViewModeState.value
    lateinit var consoleGamesArtSizeState: State<ConsoleGridArtSize>
    val consoleGamesArtSize: ConsoleGridArtSize
        get() = consoleGamesArtSizeState.value
    lateinit var playlistsState: State<List<Playlist>>
    val playlists: List<Playlist>
        get() = playlistsState.value
    lateinit var gameFirstSeenState: State<Map<String, Long>>
    val gameFirstSeen: Map<String, Long>
        get() = gameFirstSeenState.value
    lateinit var userNameState: State<String>
    val userName: String
        get() = userNameState.value
    lateinit var pendingFolderSystemState: MutableState<GameSystem?>
    var pendingFolderSystem: GameSystem?
        get() = pendingFolderSystemState.value
        set(value) { pendingFolderSystemState.value = value }
    lateinit var rescanRetryJobState: MutableState<Job?>
    var rescanRetryJob: Job?
        get() = rescanRetryJobState.value
        set(value) { rescanRetryJobState.value = value }
    lateinit var scanningState: MutableState<Boolean>
    var scanning: Boolean
        get() = scanningState.value
        set(value) { scanningState.value = value }
    lateinit var downloadsConsoleState: MutableState<GameSystem?>
    var downloadsConsole: GameSystem?
        get() = downloadsConsoleState.value
        set(value) { downloadsConsoleState.value = value }
    lateinit var pendingArtworkGameState: MutableState<GameEntry?>
    var pendingArtworkGame: GameEntry?
        get() = pendingArtworkGameState.value
        set(value) { pendingArtworkGameState.value = value }
    lateinit var needsApiKeyPromptState: MutableState<Boolean>
    var needsApiKeyPrompt: Boolean
        get() = needsApiKeyPromptState.value
        set(value) { needsApiKeyPromptState.value = value }
    lateinit var scrapeOutcomesState: MutableState<Map<String, SteamGridDb.ScrapeOutcome>>
    var scrapeOutcomes: Map<String, SteamGridDb.ScrapeOutcome>
        get() = scrapeOutcomesState.value
        set(value) { scrapeOutcomesState.value = value }
    lateinit var pendingArtworkSystemState: MutableState<GameSystem?>
    var pendingArtworkSystem: GameSystem?
        get() = pendingArtworkSystemState.value
        set(value) { pendingArtworkSystemState.value = value }
    lateinit var libraryCoverDetailOpenState: MutableState<Boolean>
    var libraryCoverDetailOpen: Boolean
        get() = libraryCoverDetailOpenState.value
        set(value) { libraryCoverDetailOpenState.value = value }
    lateinit var librarySubTabState: MutableState<LibrarySubTab>
    var librarySubTab: LibrarySubTab
        get() = librarySubTabState.value
        set(value) { librarySubTabState.value = value }
    lateinit var libraryPlaylistsViewState: MutableState<Boolean>
    var libraryPlaylistsView: Boolean
        get() = libraryPlaylistsViewState.value
        set(value) { libraryPlaylistsViewState.value = value }
    lateinit var drawerLayoutState: State<DrawerLayout>
    val drawerLayout: DrawerLayout
        get() = drawerLayoutState.value
    lateinit var controllerTypeState: State<ControllerType>
    val controllerType: ControllerType
        get() = controllerTypeState.value
    lateinit var settingsReturnFromSubScreenState: MutableState<Boolean>
    var settingsReturnFromSubScreen: Boolean
        get() = settingsReturnFromSubScreenState.value
        set(value) { settingsReturnFromSubScreenState.value = value }
    lateinit var dockSizeState: State<DockSize>
    val dockSize: DockSize
        get() = dockSizeState.value
    lateinit var dockShowLabelsState: State<Boolean>
    val dockShowLabels: Boolean
        get() = dockShowLabelsState.value
    lateinit var batteryDisplayState: State<BatteryDisplayMode>
    val batteryDisplay: BatteryDisplayMode
        get() = batteryDisplayState.value
    lateinit var clock24HourState: State<Boolean>
    val clock24Hour: Boolean
        get() = clock24HourState.value
    lateinit var lockBackgroundState: State<HomeBackground>
    val lockBackground: HomeBackground
        get() = lockBackgroundState.value
    lateinit var focusOutlineArgbState: State<Int?>
    val focusOutlineArgb: Int?
        get() = focusOutlineArgbState.value
    lateinit var gamesWidgetStyleState: State<GamesWidgetStyle>
    val gamesWidgetStyle: GamesWidgetStyle
        get() = gamesWidgetStyleState.value
    lateinit var focusOutlineThicknessState: State<Float>
    val focusOutlineThickness: Float
        get() = focusOutlineThicknessState.value
    lateinit var steamGridDbKeyValidState: State<Boolean?>
    val steamGridDbKeyValid: Boolean?
        get() = steamGridDbKeyValidState.value
    lateinit var metadataCredsState: State<MetadataCredentials>
    val metadataCreds: MetadataCredentials
        get() = metadataCredsState.value
    lateinit var metadataScrapeStatusState: MutableState<String?>
    var metadataScrapeStatus: String?
        get() = metadataScrapeStatusState.value
        set(value) { metadataScrapeStatusState.value = value }
    lateinit var metadataScrapingState: MutableState<Boolean>
    var metadataScraping: Boolean
        get() = metadataScrapingState.value
        set(value) { metadataScrapingState.value = value }
    lateinit var steamId64State: State<String>
    val steamId64: String
        get() = steamId64State.value
    lateinit var steamDisplayNameState: State<String>
    val steamDisplayName: String
        get() = steamDisplayNameState.value
    lateinit var discordClientIdState: State<String>
    val discordClientId: String
        get() = discordClientIdState.value
    lateinit var lockScreenEnabledState: State<Boolean>
    val lockScreenEnabled: Boolean
        get() = lockScreenEnabledState.value
    lateinit var toastOverlayEnabledState: State<Boolean>
    val toastOverlayEnabled: Boolean
        get() = toastOverlayEnabledState.value
    lateinit var lockScreenWidgetsState: State<List<HomeWidget>>
    val lockScreenWidgets: List<HomeWidget>
        get() = lockScreenWidgetsState.value
    lateinit var dockOpacityState: State<Float>
    val dockOpacity: Float
        get() = dockOpacityState.value
    lateinit var solidTilesState: State<Boolean>
    val solidTiles: Boolean
        get() = solidTilesState.value
    lateinit var showControllerHintsState: State<Boolean>
    val showControllerHints: Boolean
        get() = showControllerHintsState.value
    lateinit var importedPcGamesState: State<List<ImportedPcGame>>
    val importedPcGames: List<ImportedPcGame>
        get() = importedPcGamesState.value
    lateinit var updateAutoDownloadState: MutableState<Boolean>
    var updateAutoDownload: Boolean
        get() = updateAutoDownloadState.value
        set(value) { updateAutoDownloadState.value = value }
    lateinit var steamGridDbKeyValidationJobState: MutableState<Job?>
    var steamGridDbKeyValidationJob: Job?
        get() = steamGridDbKeyValidationJobState.value
        set(value) { steamGridDbKeyValidationJobState.value = value }
    lateinit var metadataScrapeProgressState: MutableState<String?>
    var metadataScrapeProgress: String?
        get() = metadataScrapeProgressState.value
        set(value) { metadataScrapeProgressState.value = value }
    lateinit var consoleHeroArtworkState: State<Map<String, String>>
    val consoleHeroArtwork: Map<String, String>
        get() = consoleHeroArtworkState.value
    lateinit var consoleLogoArtworkState: State<Map<String, String>>
    val consoleLogoArtwork: Map<String, String>
        get() = consoleLogoArtworkState.value
    lateinit var scrapingArtworkState: MutableState<Boolean>
    var scrapingArtwork: Boolean
        get() = scrapingArtworkState.value
        set(value) { scrapingArtworkState.value = value }
    lateinit var scrapeProgressState: MutableState<String?>
    var scrapeProgress: String?
        get() = scrapeProgressState.value
        set(value) { scrapeProgressState.value = value }
    lateinit var scrapeStatusState: MutableState<String?>
    var scrapeStatus: String?
        get() = scrapeStatusState.value
        set(value) { scrapeStatusState.value = value }
    lateinit var parentMatchedFoldersState: State<Map<String, String>>
    val parentMatchedFolders: Map<String, String>
        get() = parentMatchedFoldersState.value
    lateinit var pendingFolderReplaceState: MutableState<Pair<GameSystem, String>?>
    var pendingFolderReplace: Pair<GameSystem, String>?
        get() = pendingFolderReplaceState.value
        set(value) { pendingFolderReplaceState.value = value }
    lateinit var artworkBrowserTargetState: MutableState<ArtworkBrowserTarget?>
    var artworkBrowserTarget: ArtworkBrowserTarget?
        get() = artworkBrowserTargetState.value
        set(value) { artworkBrowserTargetState.value = value }
    lateinit var stripFocusedState: MutableState<Boolean>
    var stripFocused: Boolean
        get() = stripFocusedState.value
        set(value) { stripFocusedState.value = value }
    lateinit var pendingConfigFolderState: MutableState<String?>
    var pendingConfigFolder: String?
        get() = pendingConfigFolderState.value
        set(value) { pendingConfigFolderState.value = value }
    lateinit var appArtworkState: State<Map<String, String>>
    val appArtwork: Map<String, String>
        get() = appArtworkState.value
    lateinit var setupCompletedState: State<Boolean>
    val setupCompleted: Boolean
        get() = setupCompletedState.value
    lateinit var hiddenGameIdsState: State<Set<String>>
    val hiddenGameIds: Set<String>
        get() = hiddenGameIdsState.value
    lateinit var xWidgetPanelItemState: MutableState<FocusedHomeItem?>
    var xWidgetPanelItem: FocusedHomeItem?
        get() = xWidgetPanelItemState.value
        set(value) { xWidgetPanelItemState.value = value }
    lateinit var retargetAchievementWidgetState: MutableState<HomeWidget?>
    var retargetAchievementWidget: HomeWidget?
        get() = retargetAchievementWidgetState.value
        set(value) { retargetAchievementWidgetState.value = value }
    lateinit var editUpNextWidgetState: MutableState<HomeWidget?>
    var editUpNextWidget: HomeWidget?
        get() = editUpNextWidgetState.value
        set(value) { editUpNextWidgetState.value = value }
    lateinit var pendingPhotoSizeState: MutableState<TileSize>
    var pendingPhotoSize: TileSize
        get() = pendingPhotoSizeState.value
        set(value) { pendingPhotoSizeState.value = value }
    lateinit var languageCodeState: State<String>
    val languageCode: String
        get() = languageCodeState.value
    lateinit var accentState: MutableState<Color>
    var accent: Color
        get() = accentState.value
        set(value) { accentState.value = value }
    lateinit var scopeState: MutableState<CoroutineScope>
    var scope: CoroutineScope
        get() = scopeState.value
        set(value) { scopeState.value = value }
    lateinit var repositoryState: MutableState<LauncherRepository>
    var repository: LauncherRepository
        get() = repositoryState.value
        set(value) { repositoryState.value = value }
    lateinit var resumeUiState: MutableState<ResumeUiState>
    var resumeUi: ResumeUiState
        get() = resumeUiState.value
        set(value) { resumeUiState.value = value }
    lateinit var overlayUiState: MutableState<LauncherOverlayUi>
    var overlayUi: LauncherOverlayUi
        get() = overlayUiState.value
        set(value) { overlayUiState.value = value }
    lateinit var socialPanelOpenState: MutableState<Boolean>
    var socialPanelOpen: Boolean
        get() = socialPanelOpenState.value
        set(value) { socialPanelOpenState.value = value }
    lateinit var homeDirectionHandlersState: MutableState<MutableMap<Int, (FocusDirection) -> Boolean>>
    var homeDirectionHandlers: MutableMap<Int, (FocusDirection) -> Boolean>
        get() = homeDirectionHandlersState.value
        set(value) { homeDirectionHandlersState.value = value }
    lateinit var homeEntryClaimsState: MutableState<MutableMap<Int, () -> Boolean>>
    var homeEntryClaims: MutableMap<Int, () -> Boolean>
        get() = homeEntryClaimsState.value
        set(value) { homeEntryClaimsState.value = value }
    lateinit var screenEntryClaimsState: MutableState<MutableMap<Screen, () -> Boolean>>
    var screenEntryClaims: MutableMap<Screen, () -> Boolean>
        get() = screenEntryClaimsState.value
        set(value) { screenEntryClaimsState.value = value }
    lateinit var contextState: MutableState<android.content.Context>
    var context: android.content.Context
        get() = contextState.value
        set(value) { contextState.value = value }
    lateinit var stripFocusRequesterState: MutableState<FocusRequester>
    var stripFocusRequester: FocusRequester
        get() = stripFocusRequesterState.value
        set(value) { stripFocusRequesterState.value = value }
    lateinit var libraryContentFocusRequesterState: MutableState<FocusRequester>
    var libraryContentFocusRequester: FocusRequester
        get() = libraryContentFocusRequesterState.value
        set(value) { libraryContentFocusRequesterState.value = value }
    lateinit var appsContentFocusRequesterState: MutableState<FocusRequester>
    var appsContentFocusRequester: FocusRequester
        get() = appsContentFocusRequesterState.value
        set(value) { appsContentFocusRequesterState.value = value }
    lateinit var settingsContentFocusRequesterState: MutableState<FocusRequester>
    var settingsContentFocusRequester: FocusRequester
        get() = settingsContentFocusRequesterState.value
        set(value) { settingsContentFocusRequesterState.value = value }
    lateinit var homeContentFocusRequesterState: MutableState<FocusRequester>
    var homeContentFocusRequester: FocusRequester
        get() = homeContentFocusRequesterState.value
        set(value) { homeContentFocusRequesterState.value = value }
    lateinit var homeFocusRequesterState: MutableState<FocusRequester>
    var homeFocusRequester: FocusRequester
        get() = homeFocusRequesterState.value
        set(value) { homeFocusRequesterState.value = value }
    lateinit var coverDetailBackdropState: MutableState<CoverDetailBackdropState>
    var coverDetailBackdrop: CoverDetailBackdropState
        get() = coverDetailBackdropState.value
        set(value) { coverDetailBackdropState.value = value }
    lateinit var themeFullLayoutState: MutableState<Boolean>
    var themeFullLayout: Boolean
        get() = themeFullLayoutState.value
        set(value) { themeFullLayoutState.value = value }
    lateinit var fullLayoutShellState: MutableState<Boolean>
    var fullLayoutShell: Boolean
        get() = fullLayoutShellState.value
        set(value) { fullLayoutShellState.value = value }
    lateinit var visibleGamesState: MutableState<List<GameEntry>>
    var visibleGames: List<GameEntry>
        get() = visibleGamesState.value
        set(value) { visibleGamesState.value = value }
    lateinit var playtimeState: MutableState<Map<String, PlaytimeEntry>>
    var playtime: Map<String, PlaytimeEntry>
        get() = playtimeState.value
        set(value) { playtimeState.value = value }
    lateinit var gameArtworkState: MutableState<Map<String, String>>
    var gameArtwork: Map<String, String>
        get() = gameArtworkState.value
        set(value) { gameArtworkState.value = value }
    lateinit var jumpBackInGameState: MutableState<GameEntry?>
    var jumpBackInGame: GameEntry?
        get() = jumpBackInGameState.value
        set(value) { jumpBackInGameState.value = value }
    lateinit var jumpBackInRankedState: MutableState<List<GameEntry>>
    var jumpBackInRanked: List<GameEntry>
        get() = jumpBackInRankedState.value
        set(value) { jumpBackInRankedState.value = value }
    lateinit var driveRestoreState: MutableState<DriveModeRestore>
    var driveRestore: DriveModeRestore
        get() = driveRestoreState.value
        set(value) { driveRestoreState.value = value }
    lateinit var resumeMotionReducedState: MutableState<Boolean>
    var resumeMotionReduced: Boolean
        get() = resumeMotionReducedState.value
        set(value) { resumeMotionReducedState.value = value }
    lateinit var scannedGamesState: MutableState<List<GameEntry>>
    var scannedGames: List<GameEntry>
        get() = scannedGamesState.value
        set(value) { scannedGamesState.value = value }
    lateinit var gameArtworkPickerState: MutableState<ManagedActivityResultLauncher<Array<String>, android.net.Uri?>>
    var gameArtworkPicker: ManagedActivityResultLauncher<Array<String>, android.net.Uri?>
        get() = gameArtworkPickerState.value
        set(value) { gameArtworkPickerState.value = value }
    lateinit var consoleArtworkPickerState: MutableState<ManagedActivityResultLauncher<Array<String>, android.net.Uri?>>
    var consoleArtworkPicker: ManagedActivityResultLauncher<Array<String>, android.net.Uri?>
        get() = consoleArtworkPickerState.value
        set(value) { consoleArtworkPickerState.value = value }
    lateinit var folderPickerState: MutableState<ManagedActivityResultLauncher<android.net.Uri?, android.net.Uri?>>
    var folderPicker: ManagedActivityResultLauncher<android.net.Uri?, android.net.Uri?>
        get() = folderPickerState.value
        set(value) { folderPickerState.value = value }
    lateinit var droidDeckPackageState: MutableState<String?>
    var droidDeckPackage: String?
        get() = droidDeckPackageState.value
        set(value) { droidDeckPackageState.value = value }
    lateinit var driveModeUiState: MutableState<DriveModeUi>
    var driveModeUi: DriveModeUi
        get() = driveModeUiState.value
        set(value) { driveModeUiState.value = value }
    lateinit var editChromeFocusState: MutableState<FocusRequester>
    var editChromeFocus: FocusRequester
        get() = editChromeFocusState.value
        set(value) { editChromeFocusState.value = value }
    lateinit var onRemoveWidgetState: MutableState<(HomeWidget) -> Unit>
    var onRemoveWidget: (HomeWidget) -> Unit
        get() = onRemoveWidgetState.value
        set(value) { onRemoveWidgetState.value = value }
    lateinit var onRemovePinnedState: MutableState<(PinnedItem) -> Unit>
    var onRemovePinned: (PinnedItem) -> Unit
        get() = onRemovePinnedState.value
        set(value) { onRemovePinnedState.value = value }
    lateinit var mediaPermissionLauncherState: MutableState<ManagedActivityResultLauncher<Array<String>, Map<String, Boolean>>>
    var mediaPermissionLauncher: ManagedActivityResultLauncher<Array<String>, Map<String, Boolean>>
        get() = mediaPermissionLauncherState.value
        set(value) { mediaPermissionLauncherState.value = value }
    lateinit var photoPickerState: MutableState<ManagedActivityResultLauncher<Array<String>, android.net.Uri?>>
    var photoPicker: ManagedActivityResultLauncher<Array<String>, android.net.Uri?>
        get() = photoPickerState.value
        set(value) { photoPickerState.value = value }
    lateinit var milestoneStatesState: MutableState<List<Milestones.State>>
    var milestoneStates: List<Milestones.State>
        get() = milestoneStatesState.value
        set(value) { milestoneStatesState.value = value }
    lateinit var onRemoveStatState: MutableState<(String) -> Unit>
    var onRemoveStat: (String) -> Unit
        get() = onRemoveStatState.value
        set(value) { onRemoveStatState.value = value }
    lateinit var onRemoveDriveModeState: MutableState<() -> Unit>
    var onRemoveDriveMode: () -> Unit
        get() = onRemoveDriveModeState.value
        set(value) { onRemoveDriveModeState.value = value }
    lateinit var homeEditFallbacksState: MutableState<MutableMap<Int, () -> Boolean>>
    var homeEditFallbacks: MutableMap<Int, () -> Boolean>
        get() = homeEditFallbacksState.value
        set(value) { homeEditFallbacksState.value = value }
    lateinit var yPressRequestsState: MutableState<MutableStateFlow<Int>>
    var yPressRequests: MutableStateFlow<Int>
        get() = yPressRequestsState.value
        set(value) { yPressRequestsState.value = value }
    lateinit var hiddenGamesState: MutableState<List<GameEntry>>
    var hiddenGames: List<GameEntry>
        get() = hiddenGamesState.value
        set(value) { hiddenGamesState.value = value }
    lateinit var parentFolderPickerState: MutableState<ManagedActivityResultLauncher<android.net.Uri?, android.net.Uri?>>
    var parentFolderPicker: ManagedActivityResultLauncher<android.net.Uri?, android.net.Uri?>
        get() = parentFolderPickerState.value
        set(value) { parentFolderPickerState.value = value }
    lateinit var droidDeckFolderPickerState: MutableState<ManagedActivityResultLauncher<android.net.Uri?, android.net.Uri?>>
    var droidDeckFolderPicker: ManagedActivityResultLauncher<android.net.Uri?, android.net.Uri?>
        get() = droidDeckFolderPickerState.value
        set(value) { droidDeckFolderPickerState.value = value }
    lateinit var capturesPermissionLauncherState: MutableState<ManagedActivityResultLauncher<Array<String>, Map<String, Boolean>>>
    var capturesPermissionLauncher: ManagedActivityResultLauncher<Array<String>, Map<String, Boolean>>
        get() = capturesPermissionLauncherState.value
        set(value) { capturesPermissionLauncherState.value = value }
    lateinit var detailBottomClearanceState: MutableState<Dp>
    var detailBottomClearance: Dp
        get() = detailBottomClearanceState.value
        set(value) { detailBottomClearanceState.value = value }
    lateinit var xPressRequestsState: MutableState<MutableStateFlow<Int>>
    var xPressRequests: MutableStateFlow<Int>
        get() = xPressRequestsState.value
        set(value) { xPressRequestsState.value = value }
    lateinit var backgroundPickerState: MutableState<ManagedActivityResultLauncher<Array<String>, android.net.Uri?>>
    var backgroundPicker: ManagedActivityResultLauncher<Array<String>, android.net.Uri?>
        get() = backgroundPickerState.value
        set(value) { backgroundPickerState.value = value }
    lateinit var gifPickerState: MutableState<ManagedActivityResultLauncher<Array<String>, android.net.Uri?>>
    var gifPicker: ManagedActivityResultLauncher<Array<String>, android.net.Uri?>
        get() = gifPickerState.value
        set(value) { gifPickerState.value = value }
    lateinit var focusOutlineStyleState: MutableState<FocusOutlineStyle>
    var focusOutlineStyle: FocusOutlineStyle
        get() = focusOutlineStyleState.value
        set(value) { focusOutlineStyleState.value = value }
    lateinit var onLockScreenChangedState: MutableState<(Boolean) -> Unit>
    var onLockScreenChanged: (Boolean) -> Unit
        get() = onLockScreenChangedState.value
        set(value) { onLockScreenChangedState.value = value }
    lateinit var onToastOverlayChangedState: MutableState<(Boolean) -> Unit>
    var onToastOverlayChanged: (Boolean) -> Unit
        get() = onToastOverlayChangedState.value
        set(value) { onToastOverlayChangedState.value = value }
    lateinit var overlayGrantedState: MutableState<Boolean>
    var overlayGranted: Boolean
        get() = overlayGrantedState.value
        set(value) { overlayGrantedState.value = value }
    lateinit var notificationAccessGrantedState: MutableState<Boolean>
    var notificationAccessGranted: Boolean
        get() = notificationAccessGrantedState.value
        set(value) { notificationAccessGrantedState.value = value }
    lateinit var onNotificationsOpenChangedState: MutableState<(Boolean) -> Unit>
    var onNotificationsOpenChanged: (Boolean) -> Unit
        get() = onNotificationsOpenChangedState.value
        set(value) { onNotificationsOpenChangedState.value = value }
    lateinit var compatFolderPickerState: MutableState<ManagedActivityResultLauncher<android.net.Uri?, android.net.Uri?>>
    var compatFolderPicker: ManagedActivityResultLauncher<android.net.Uri?, android.net.Uri?>
        get() = compatFolderPickerState.value
        set(value) { compatFolderPickerState.value = value }
    lateinit var bluetoothPermissionLauncherState: MutableState<ManagedActivityResultLauncher<String, Boolean>>
    var bluetoothPermissionLauncher: ManagedActivityResultLauncher<String, Boolean>
        get() = bluetoothPermissionLauncherState.value
        set(value) { bluetoothPermissionLauncherState.value = value }
    lateinit var homeRoleLauncherState: MutableState<ManagedActivityResultLauncher<android.content.Intent, ActivityResult>>
    var homeRoleLauncher: ManagedActivityResultLauncher<android.content.Intent, ActivityResult>
        get() = homeRoleLauncherState.value
        set(value) { homeRoleLauncherState.value = value }

    // Actions stay on the holder so a section calls the latest launcher
    // function without capturing the locals those functions close over.
    lateinit var cancelDiveImpl: () -> Unit
    fun cancelDive(): Unit = cancelDiveImpl()
    lateinit var closeSocialImpl: () -> Unit
    fun closeSocial(): Unit = closeSocialImpl()
    lateinit var cancelUncommittedCrossPageCarryImpl: () -> Unit
    fun cancelUncommittedCrossPageCarry(): Unit = cancelUncommittedCrossPageCarryImpl()
    lateinit var exitHomeEditImpl: () -> Unit
    fun exitHomeEdit(): Unit = exitHomeEditImpl()
    lateinit var pickUpWidgetImpl: (HomeWidget) -> Unit
    fun pickUpWidget(widget: HomeWidget): Unit = pickUpWidgetImpl(widget)
    lateinit var pickUpPinnedImpl: (PinnedItem) -> Unit
    fun pickUpPinned(item: PinnedItem): Unit = pickUpPinnedImpl(item)
    lateinit var pickUpStatImpl: (String) -> Unit
    fun pickUpStat(statKey: String): Unit = pickUpStatImpl(statKey)
    lateinit var pickUpDriveModeImpl: () -> Unit
    fun pickUpDriveMode(): Unit = pickUpDriveModeImpl()
    lateinit var statToWidgetImpl: (String, Int, Int) -> Unit
    fun statToWidget(statKey: String, gridCol: Int, gridRow: Int): Unit = statToWidgetImpl(statKey, gridCol, gridRow)
    lateinit var widgetEscapeAboveImpl: (HomeWidget) -> Unit
    fun widgetEscapeAbove(widget: HomeWidget): Unit = widgetEscapeAboveImpl(widget)
    lateinit var goHomeImpl: () -> Unit
    fun goHome(): Unit = goHomeImpl()
    lateinit var openToastTargetImpl: (RiftToastEvent) -> Unit
    fun openToastTarget(event: RiftToastEvent): Unit = openToastTargetImpl(event)
    lateinit var cycleTabImpl: (Int) -> Unit
    fun cycleTab(direction: Int): Unit = cycleTabImpl(direction)
    lateinit var pokeDockImpl: () -> Unit
    fun pokeDock(): Unit = pokeDockImpl()
    lateinit var claimHomeEntryImpl: (Int) -> Boolean
    fun claimHomeEntry(page: Int): Boolean = claimHomeEntryImpl(page)
    lateinit var doRescanImpl: () -> Unit
    fun doRescan(): Unit = doRescanImpl()
    lateinit var requestBluetoothPermissionImpl: () -> Unit
    fun requestBluetoothPermission(): Unit = requestBluetoothPermissionImpl()
    lateinit var requestMediaPermissionImpl: () -> Unit
    fun requestMediaPermission(): Unit = requestMediaPermissionImpl()
    lateinit var requestHomeRoleImpl: () -> Unit
    fun requestHomeRole(): Unit = requestHomeRoleImpl()
    lateinit var pickFolderImpl: (GameSystem) -> Unit
    fun pickFolder(system: GameSystem): Unit = pickFolderImpl(system)
    lateinit var pickFolderToReplaceImpl: (GameSystem, String) -> Unit
    fun pickFolderToReplace(system: GameSystem, oldUri: String): Unit = pickFolderToReplaceImpl(system, oldUri)
    lateinit var pickCompatFolderImpl: (String) -> Unit
    fun pickCompatFolder(kind: String): Unit = pickCompatFolderImpl(kind)
    lateinit var pickPhotoImpl: (TileSize, HomePlacement?) -> Unit
    fun pickPhoto(size: TileSize = TileSize(1f, 192f), placement: HomePlacement? = null): Unit = pickPhotoImpl(size, placement)
    lateinit var changePhotoImpl: (HomeWidget) -> Unit
    fun changePhoto(widget: HomeWidget): Unit = changePhotoImpl(widget)
    lateinit var pickBackgroundImageImpl: () -> Unit
    fun pickBackgroundImage(): Unit = pickBackgroundImageImpl()
    lateinit var pickGameArtworkImpl: (GameEntry) -> Unit
    fun pickGameArtwork(game: GameEntry): Unit = pickGameArtworkImpl(game)
    lateinit var pickConsoleArtworkImpl: (GameSystem) -> Unit
    fun pickConsoleArtwork(system: GameSystem): Unit = pickConsoleArtworkImpl(system)
    lateinit var pickBackgroundGifImpl: () -> Unit
    fun pickBackgroundGif(): Unit = pickBackgroundGifImpl()
    lateinit var openDroidDeckImpl: () -> Unit
    fun openDroidDeck(): Unit = openDroidDeckImpl()
    lateinit var openMachlatorImpl: () -> Unit
    fun openMachlator(): Unit = openMachlatorImpl()
    lateinit var testApiKeyImpl: (String, (SteamGridDb.KeyCheck) -> Unit) -> Unit
    fun testApiKey(key: String, onResult: (SteamGridDb.KeyCheck) -> Unit): Unit = testApiKeyImpl(key, onResult)
    lateinit var onSteamGridDbKeyChangedImpl: (String) -> Unit
    fun onSteamGridDbKeyChanged(key: String): Unit = onSteamGridDbKeyChangedImpl(key)
    lateinit var onDiscordClientIdChangedImpl: (String) -> Unit
    fun onDiscordClientIdChanged(id: String): Unit = onDiscordClientIdChangedImpl(id)
    lateinit var fetchMetadataForImpl: (GameEntry, Boolean) -> Unit
    fun fetchMetadataFor(game: GameEntry, force: Boolean = false): Unit = fetchMetadataForImpl(game, force)
    lateinit var scrapeAllMetadataImpl: () -> Unit
    fun scrapeAllMetadata(): Unit = scrapeAllMetadataImpl()
    lateinit var scrapeGameImpl: (GameEntry) -> Unit
    fun scrapeGame(game: GameEntry): Unit = scrapeGameImpl(game)
    lateinit var scrapeConsoleImpl: (GameSystem) -> Unit
    fun scrapeConsole(system: GameSystem): Unit = scrapeConsoleImpl(system)
    lateinit var scrapeAllArtworkImpl: () -> Unit
    fun scrapeAllArtwork(): Unit = scrapeAllArtworkImpl()
    lateinit var clearDownloadedArtworkImpl: () -> Unit
    fun clearDownloadedArtwork(): Unit = clearDownloadedArtworkImpl()
    lateinit var launchDroidDeckGameImpl: (String, String, String?, String) -> Boolean
    fun launchDroidDeckGame(ddPkg: String, id: String, source: String?, key: String): Boolean = launchDroidDeckGameImpl(ddPkg, id, source, key)
    lateinit var frontEndPackageImpl: (String) -> String?
    fun frontEndPackage(name: String): String? = frontEndPackageImpl(name)
    lateinit var emulatorForGameImpl: (GameEntry) -> String
    fun emulatorForGame(game: GameEntry): String = emulatorForGameImpl(game)
    lateinit var launchPackageImpl: (String, String?) -> Unit
    fun launchPackage(packageName: String, trackAs: String? = "app:$packageName"): Unit = launchPackageImpl(packageName, trackAs)
    lateinit var launchGameImpl: (GameEntry) -> Unit
    fun launchGame(game: GameEntry): Unit = launchGameImpl(game)
    lateinit var openAppInfoImpl: (String) -> Unit
    fun openAppInfo(packageName: String): Unit = openAppInfoImpl(packageName)
    lateinit var uninstallAppImpl: (String) -> Unit
    fun uninstallApp(packageName: String): Unit = uninstallAppImpl(packageName)
    lateinit var openGameFileImpl: (GameEntry) -> Unit
    fun openGameFile(game: GameEntry): Unit = openGameFileImpl(game)
    lateinit var openEmulatorInfoImpl: (GameEntry) -> Unit
    fun openEmulatorInfo(game: GameEntry): Unit = openEmulatorInfoImpl(game)
    lateinit var openSystemSettingsImpl: (String, String) -> Unit
    fun openSystemSettings(action: String, fallbackLabel: String): Unit = openSystemSettingsImpl(action, fallbackLabel)
    lateinit var addClockWidgetImpl: (TileSize, HomePlacement?) -> Unit
    fun addClockWidget(size: TileSize = TileSize(1f, 192f), placement: HomePlacement? = null): Unit = addClockWidgetImpl(size, placement)
    lateinit var addGameWidgetImpl: (GameEntry, TileSize, HomePlacement?) -> Unit
    fun addGameWidget(game: GameEntry, size: TileSize = tileSizeForCells(2, 2), placement: HomePlacement? = null): Unit = addGameWidgetImpl(game, size, placement)
    lateinit var addAppWidgetImpl: (InstalledApp, TileSize, HomePlacement?) -> Unit
    fun addAppWidget(app: InstalledApp, size: TileSize = TileSize(1f, 192f), placement: HomePlacement? = null): Unit = addAppWidgetImpl(app, size, placement)
    lateinit var addPlaytimeWidgetImpl: (TileSize, HomePlacement?) -> Unit
    fun addPlaytimeWidget(size: TileSize = TileSize(1f, 192f), placement: HomePlacement? = null): Unit = addPlaytimeWidgetImpl(size, placement)
    lateinit var addDriveModesWidgetImpl: (TileSize, HomePlacement?) -> Unit
    fun addDriveModesWidget(size: TileSize = tileSizeForCells(8, 2), placement: HomePlacement? = null): Unit = addDriveModesWidgetImpl(size, placement)
    lateinit var addQuickSettingsWidgetImpl: (TileSize, HomePlacement?) -> Unit
    fun addQuickSettingsWidget(size: TileSize = TileSize(1f, 192f), placement: HomePlacement? = null): Unit = addQuickSettingsWidgetImpl(size, placement)
    lateinit var addHeroWidgetImpl: (GameEntry, TileSize, HomePlacement?) -> Unit
    fun addHeroWidget(game: GameEntry, size: TileSize = TileSize(1f, 192f), placement: HomePlacement? = null): Unit = addHeroWidgetImpl(game, size, placement)
    lateinit var addJumpBackInWidgetImpl: (TileSize, HomePlacement?) -> Unit
    fun addJumpBackInWidget(size: TileSize = TileSize(1f, 192f), placement: HomePlacement? = null): Unit = addJumpBackInWidgetImpl(size, placement)
    lateinit var addFavoritesWidgetImpl: (TileSize, HomePlacement?) -> Unit
    fun addFavoritesWidget(size: TileSize = tileSizeForCells(8, 3), placement: HomePlacement? = null): Unit = addFavoritesWidgetImpl(size, placement)
    lateinit var addAchievementPointsWidgetImpl: (TileSize, HomePlacement?, String) -> Unit
    fun addAchievementPointsWidget(size: TileSize = tileSizeForCells(6, 2), placement: HomePlacement? = null, target: String = ""): Unit = addAchievementPointsWidgetImpl(size, placement, target)
    lateinit var addAchievementGameWidgetImpl: (GameEntry, TileSize, HomePlacement?, Boolean) -> Unit
    fun addAchievementGameWidget(game: GameEntry, size: TileSize = tileSizeForCells(4, 2), placement: HomePlacement? = null, milestones: Boolean = false): Unit = addAchievementGameWidgetImpl(game, size, placement, milestones)
    lateinit var addStorageWidgetImpl: (TileSize, HomePlacement?) -> Unit
    fun addStorageWidget(size: TileSize = tileSizeForCells(8, 2), placement: HomePlacement? = null): Unit = addStorageWidgetImpl(size, placement)
    lateinit var addUpdatesWidgetImpl: (TileSize, HomePlacement?) -> Unit
    fun addUpdatesWidget(size: TileSize = tileSizeForCells(4, 2), placement: HomePlacement? = null): Unit = addUpdatesWidgetImpl(size, placement)
    lateinit var addBatteryForecastWidgetImpl: (TileSize, HomePlacement?) -> Unit
    fun addBatteryForecastWidget(size: TileSize = tileSizeForCells(4, 2), placement: HomePlacement? = null): Unit = addBatteryForecastWidgetImpl(size, placement)
    lateinit var addTodaySessionWidgetImpl: (TileSize, HomePlacement?) -> Unit
    fun addTodaySessionWidget(size: TileSize = tileSizeForCells(4, 2), placement: HomePlacement? = null): Unit = addTodaySessionWidgetImpl(size, placement)
    lateinit var addThermalsWidgetImpl: (TileSize, HomePlacement?) -> Unit
    fun addThermalsWidget(size: TileSize = tileSizeForCells(8, 2), placement: HomePlacement? = null): Unit = addThermalsWidgetImpl(size, placement)
    lateinit var addQuickTogglesWidgetImpl: (TileSize, HomePlacement?) -> Unit
    fun addQuickTogglesWidget(size: TileSize = tileSizeForCells(8, 2), placement: HomePlacement? = null): Unit = addQuickTogglesWidgetImpl(size, placement)
    lateinit var addRecentCapturesWidgetImpl: (TileSize, HomePlacement?) -> Unit
    fun addRecentCapturesWidget(size: TileSize = tileSizeForCells(8, 2), placement: HomePlacement? = null): Unit = addRecentCapturesWidgetImpl(size, placement)
    lateinit var addRaNextUnlockWidgetImpl: (TileSize, HomePlacement?, String) -> Unit
    fun addRaNextUnlockWidget(size: TileSize = tileSizeForCells(8, 2), placement: HomePlacement? = null, target: String = ""): Unit = addRaNextUnlockWidgetImpl(size, placement, target)
    lateinit var addUpNextWidgetImpl: (List<String>, TileSize, HomePlacement?) -> Unit
    fun addUpNextWidget(gameIds: List<String>, size: TileSize = tileSizeForCells(8, 2), placement: HomePlacement? = null): Unit = addUpNextWidgetImpl(gameIds, size, placement)
    lateinit var addPickForMeWidgetImpl: (TileSize, HomePlacement?) -> Unit
    fun addPickForMeWidget(size: TileSize = tileSizeForCells(4, 2), placement: HomePlacement? = null): Unit = addPickForMeWidgetImpl(size, placement)
    lateinit var addFreeThisWeekWidgetImpl: (TileSize, HomePlacement?) -> Unit
    fun addFreeThisWeekWidget(size: TileSize = tileSizeForCells(8, 2), placement: HomePlacement? = null): Unit = addFreeThisWeekWidgetImpl(size, placement)
    lateinit var openAchievementsFromWidgetImpl: (String?) -> Unit
    fun openAchievementsFromWidget(gameId: String?): Unit = openAchievementsFromWidgetImpl(gameId)
    lateinit var checkUpdatesFromWidgetImpl: () -> Unit
    fun checkUpdatesFromWidget(): Unit = checkUpdatesFromWidgetImpl()
    lateinit var addHomePageImpl: (HomePageKind) -> Unit
    fun addHomePage(kind: HomePageKind): Unit = addHomePageImpl(kind)
    lateinit var deleteHomePageImpl: (Int) -> Unit
    fun deleteHomePage(index: Int): Unit = deleteHomePageImpl(index)
    lateinit var onDataFolderPickedImpl: (Uri?) -> Unit
    fun onDataFolderPicked(uri: Uri?): Unit = onDataFolderPickedImpl(uri)
    lateinit var scrapeSpineForImpl: suspend (GameEntry) -> Boolean
    suspend fun scrapeSpineFor(game: GameEntry): Boolean = scrapeSpineForImpl(game)
}
