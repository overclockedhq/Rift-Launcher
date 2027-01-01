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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * Binds launcher state onto [LauncherUi] in small chunks.
 * New features belong in their own section holder, not as more bindings here.
 */
@Composable
internal fun bindLauncherStates0(
    ui: LauncherUi,
    homePagesState: State<List<HomePage>>,
    homeWidgetsState: State<List<HomeWidget>>,
    pinnedItemsState: State<List<PinnedItem>>,
    homeEditingState: MutableState<Boolean>,
    crossPageCarryState: MutableState<CrossPageCarry?>,
    currentHomePageState: MutableState<Int>,
    pickedUpWidgetIdState: MutableState<String?>,
    pickedUpPinnedState: MutableState<String?>,
    pickedUpStatState: MutableState<String?>,
    pickedUpDriveModeState: MutableState<Boolean>,
    continuousHorizontalTargetState: MutableState<Triple<Float, Float, Int>?>,
    screenState: MutableState<Screen>,
    fullLayoutSettingsDeepState: MutableState<Boolean>,
    artworkReturnToState: MutableState<Screen>,
    platformsReturnToState: MutableState<Screen>,
    socialReturnToState: MutableState<Screen>,
    fullLayoutPaneState: MutableState<FullLayoutPane>,
    fullLayoutOverlayState: MutableState<Boolean>,
    fullLayoutConsoleState: MutableState<GameSystem?>,
    fullLayoutDetailGameState: MutableState<GameEntry?>,
    emulatorPickerGameState: MutableState<GameEntry?>,
    statDetailState: MutableState<String?>,
    quickSettingsOpenState: MutableState<Boolean>,
    addWidgetPickerOpenState: MutableState<Boolean>,
    dockAutoHideState: State<DockAutoHide>,
    homeLayoutModeState: State<HomeLayoutMode>,
    dockVisibleState: MutableState<Boolean>,
    lastInteractionMsState: MutableState<Long>,
    homeContentHasFocusState: MutableState<Boolean>,
    dockHasFocusState: MutableState<Boolean>,
    restoreDockFocusHomeState: MutableState<Boolean>,
    libraryContentHasFocusState: MutableState<Boolean>,
    appsContentHasFocusState: MutableState<Boolean>,
    settingsContentHasFocusState: MutableState<Boolean>,
    socialTabState: MutableState<SocialTab>,
    achievementsFocusGameIdState: MutableState<String?>,
    librarySubTabRequestState: MutableState<LibrarySubTab?>,
    settingsInitialPageState: MutableState<String?>,
    updatePageRequestState: MutableState<Int>,
    updatePromptState: MutableState<Pair<String, Int?>?>
) {
    ui.homePagesState = homePagesState
    ui.homeWidgetsState = homeWidgetsState
    ui.pinnedItemsState = pinnedItemsState
    ui.homeEditingState = homeEditingState
    ui.crossPageCarryState = crossPageCarryState
    ui.currentHomePageState = currentHomePageState
    ui.pickedUpWidgetIdState = pickedUpWidgetIdState
    ui.pickedUpPinnedState = pickedUpPinnedState
    ui.pickedUpStatState = pickedUpStatState
    ui.pickedUpDriveModeState = pickedUpDriveModeState
    ui.continuousHorizontalTargetState = continuousHorizontalTargetState
    ui.screenState = screenState
    ui.fullLayoutSettingsDeepState = fullLayoutSettingsDeepState
    ui.artworkReturnToState = artworkReturnToState
    ui.platformsReturnToState = platformsReturnToState
    ui.socialReturnToState = socialReturnToState
    ui.fullLayoutPaneState = fullLayoutPaneState
    ui.fullLayoutOverlayState = fullLayoutOverlayState
    ui.fullLayoutConsoleState = fullLayoutConsoleState
    ui.fullLayoutDetailGameState = fullLayoutDetailGameState
    ui.emulatorPickerGameState = emulatorPickerGameState
    ui.statDetailState = statDetailState
    ui.quickSettingsOpenState = quickSettingsOpenState
    ui.addWidgetPickerOpenState = addWidgetPickerOpenState
    ui.dockAutoHideState = dockAutoHideState
    ui.homeLayoutModeState = homeLayoutModeState
    ui.dockVisibleState = dockVisibleState
    ui.lastInteractionMsState = lastInteractionMsState
    ui.homeContentHasFocusState = homeContentHasFocusState
    ui.dockHasFocusState = dockHasFocusState
    ui.restoreDockFocusHomeState = restoreDockFocusHomeState
    ui.libraryContentHasFocusState = libraryContentHasFocusState
    ui.appsContentHasFocusState = appsContentHasFocusState
    ui.settingsContentHasFocusState = settingsContentHasFocusState
    ui.socialTabState = socialTabState
    ui.achievementsFocusGameIdState = achievementsFocusGameIdState
    ui.librarySubTabRequestState = librarySubTabRequestState
    ui.settingsInitialPageState = settingsInitialPageState
    ui.updatePageRequestState = updatePageRequestState
    ui.updatePromptState = updatePromptState
}

@Composable
internal fun bindLauncherStates1(
    ui: LauncherUi,
    customizationState: State<RiftCustomizationState>,
    reduceEffectsState: State<Boolean>,
    emulatorChoicesState: State<Map<String, String>>,
    consoleDefaultEmulatorsState: State<Map<String, String>>,
    gameMetadataState: State<Map<String, GameMetadata>>,
    enhancedEnabledState: State<Boolean>,
    gameDriveModesState: State<Map<String, ClusterTune.DriveMode>>,
    consoleDriveModesState: State<Map<String, ClusterTune.DriveMode>>,
    gameFanModesState: State<Map<String, GameFanMode>>,
    accentArgbState: State<Int>,
    appGameOverridesState: State<Map<String, Boolean>>,
    resumeOptOutsState: State<Set<String>>,
    riftThemeState: State<RiftThemePack>,
    homeBackgroundState: State<HomeBackground>,
    scrapeTypesOffState: State<Set<String>>,
    steamGridDbKeyState: State<String>,
    scrapePlatformsState: State<Set<String>>,
    scrapeRegionState: State<SteamGridDb.ArtworkRegion>,
    dataFolderUriState: State<String?>,
    gameArtworkFitState: State<Map<String, ArtworkFit>>,
    consoleArtworkState: State<Map<String, String>>,
    consoleArtworkFitState: State<Map<String, ArtworkFit>>,
    tileOpacityState: State<Float>,
    gameHomeLookState: State<Map<String, String>>,
    gameHeroArtworkState: State<Map<String, String>>,
    gameLogoArtworkState: State<Map<String, String>>,
    focusedHomeItemState: MutableState<FocusedHomeItem?>,
    xMenuWidgetIdState: MutableState<String?>,
    appHomeLookState: State<Map<String, String>>,
    appHeroArtworkState: State<Map<String, String>>,
    appLogoArtworkState: State<Map<String, String>>,
    homeViewportWidthDpState: MutableState<Float>,
    uiScaleState: State<Float>,
    homeViewportHeightDpState: MutableState<Float>,
    statsStripVisibleState: State<Boolean>,
    statSizesState: State<Map<String, TileSize>>,
    hiddenStatsState: State<Set<String>>,
    statOrderState: State<List<String>>,
    driveModeVisibleState: State<Boolean>,
    driveModeAtTopState: State<Boolean>
) {
    ui.customizationState = customizationState
    ui.reduceEffectsState = reduceEffectsState
    ui.emulatorChoicesState = emulatorChoicesState
    ui.consoleDefaultEmulatorsState = consoleDefaultEmulatorsState
    ui.gameMetadataState = gameMetadataState
    ui.enhancedEnabledState = enhancedEnabledState
    ui.gameDriveModesState = gameDriveModesState
    ui.consoleDriveModesState = consoleDriveModesState
    ui.gameFanModesState = gameFanModesState
    ui.accentArgbState = accentArgbState
    ui.appGameOverridesState = appGameOverridesState
    ui.resumeOptOutsState = resumeOptOutsState
    ui.riftThemeState = riftThemeState
    ui.homeBackgroundState = homeBackgroundState
    ui.scrapeTypesOffState = scrapeTypesOffState
    ui.steamGridDbKeyState = steamGridDbKeyState
    ui.scrapePlatformsState = scrapePlatformsState
    ui.scrapeRegionState = scrapeRegionState
    ui.dataFolderUriState = dataFolderUriState
    ui.gameArtworkFitState = gameArtworkFitState
    ui.consoleArtworkState = consoleArtworkState
    ui.consoleArtworkFitState = consoleArtworkFitState
    ui.tileOpacityState = tileOpacityState
    ui.gameHomeLookState = gameHomeLookState
    ui.gameHeroArtworkState = gameHeroArtworkState
    ui.gameLogoArtworkState = gameLogoArtworkState
    ui.focusedHomeItemState = focusedHomeItemState
    ui.xMenuWidgetIdState = xMenuWidgetIdState
    ui.appHomeLookState = appHomeLookState
    ui.appHeroArtworkState = appHeroArtworkState
    ui.appLogoArtworkState = appLogoArtworkState
    ui.homeViewportWidthDpState = homeViewportWidthDpState
    ui.uiScaleState = uiScaleState
    ui.homeViewportHeightDpState = homeViewportHeightDpState
    ui.statsStripVisibleState = statsStripVisibleState
    ui.statSizesState = statSizesState
    ui.hiddenStatsState = hiddenStatsState
    ui.statOrderState = statOrderState
    ui.driveModeVisibleState = driveModeVisibleState
    ui.driveModeAtTopState = driveModeAtTopState
}

@Composable
internal fun bindLauncherStates2(
    ui: LauncherUi,
    driveModeSizeState: State<TileSize>,
    dockClearanceState: State<Dp>,
    updateStateState: State<AppUpdate.UpdateState>,
    driveModeCompactState: State<Boolean>,
    installedAppsState: MutableState<List<InstalledApp>>,
    batterySamplesState: State<List<BatterySample>>,
    milestoneComebackGamesState: State<Set<String>>,
    statGridColsState: State<Map<String, Int>>,
    ctModeState: MutableState<ClusterTune.DriveMode?>,
    capturesCountState: MutableState<Int?>,
    gameIconArtworkState: State<Map<String, String>>,
    quickSettingsTogglesState: State<List<String>>,
    dockPositionState: State<DockPosition>,
    quickTogglesPickerTickState: MutableIntState,
    lastHomeTileIdState: MutableState<String?>,
    homeDetailRequestState: MutableState<GameEntry?>,
    lastEditFrameFocusState: MutableState<FocusRequester?>,
    pendingPhotoRetargetIdState: MutableState<String?>,
    pendingPhotoPlacementState: MutableState<HomePlacement?>,
    favoriteAppPackagesState: State<Set<String>>,
    favoriteGameIdsState: State<Set<String>>,
    beatenGameIdsState: State<Set<String>>,
    milestoneTrackingStartMsState: State<Long>,
    romFoldersState: State<Map<String, List<String>>>,
    parentRomFolderState: State<String?>,
    romStorageWaitingState: MutableState<Boolean>,
    parentMatchedSystemsState: State<Set<String>>,
    gamesGridColumnsState: State<Int>,
    gameSpineArtworkState: State<Map<String, String>>,
    droidDeckFolderState: State<String?>,
    consoleLabelPositionState: State<ConsoleLabelPosition>,
    showGameCountsState: State<Boolean>,
    consoleTileSpansState: State<Map<String, Int>>,
    consoleGamesLayoutState: State<GamesViewMode>,
    libraryViewModeState: State<GamesViewMode>,
    consoleGamesArtSizeState: State<ConsoleGridArtSize>,
    playlistsState: State<List<Playlist>>,
    gameFirstSeenState: State<Map<String, Long>>,
    userNameState: State<String>,
    pendingFolderSystemState: MutableState<GameSystem?>
) {
    ui.driveModeSizeState = driveModeSizeState
    ui.dockClearanceState = dockClearanceState
    ui.updateStateState = updateStateState
    ui.driveModeCompactState = driveModeCompactState
    ui.installedAppsState = installedAppsState
    ui.batterySamplesState = batterySamplesState
    ui.milestoneComebackGamesState = milestoneComebackGamesState
    ui.statGridColsState = statGridColsState
    ui.ctModeState = ctModeState
    ui.capturesCountState = capturesCountState
    ui.gameIconArtworkState = gameIconArtworkState
    ui.quickSettingsTogglesState = quickSettingsTogglesState
    ui.dockPositionState = dockPositionState
    ui.quickTogglesPickerTickState = quickTogglesPickerTickState
    ui.lastHomeTileIdState = lastHomeTileIdState
    ui.homeDetailRequestState = homeDetailRequestState
    ui.lastEditFrameFocusState = lastEditFrameFocusState
    ui.pendingPhotoRetargetIdState = pendingPhotoRetargetIdState
    ui.pendingPhotoPlacementState = pendingPhotoPlacementState
    ui.favoriteAppPackagesState = favoriteAppPackagesState
    ui.favoriteGameIdsState = favoriteGameIdsState
    ui.beatenGameIdsState = beatenGameIdsState
    ui.milestoneTrackingStartMsState = milestoneTrackingStartMsState
    ui.romFoldersState = romFoldersState
    ui.parentRomFolderState = parentRomFolderState
    ui.romStorageWaitingState = romStorageWaitingState
    ui.parentMatchedSystemsState = parentMatchedSystemsState
    ui.gamesGridColumnsState = gamesGridColumnsState
    ui.gameSpineArtworkState = gameSpineArtworkState
    ui.droidDeckFolderState = droidDeckFolderState
    ui.consoleLabelPositionState = consoleLabelPositionState
    ui.showGameCountsState = showGameCountsState
    ui.consoleTileSpansState = consoleTileSpansState
    ui.consoleGamesLayoutState = consoleGamesLayoutState
    ui.libraryViewModeState = libraryViewModeState
    ui.consoleGamesArtSizeState = consoleGamesArtSizeState
    ui.playlistsState = playlistsState
    ui.gameFirstSeenState = gameFirstSeenState
    ui.userNameState = userNameState
    ui.pendingFolderSystemState = pendingFolderSystemState
}

@Composable
internal fun bindLauncherStates3(
    ui: LauncherUi,
    rescanRetryJobState: MutableState<Job?>,
    scanningState: MutableState<Boolean>,
    downloadsConsoleState: MutableState<GameSystem?>,
    pendingArtworkGameState: MutableState<GameEntry?>,
    needsApiKeyPromptState: MutableState<Boolean>,
    scrapeOutcomesState: MutableState<Map<String, SteamGridDb.ScrapeOutcome>>,
    pendingArtworkSystemState: MutableState<GameSystem?>,
    libraryCoverDetailOpenState: MutableState<Boolean>,
    librarySubTabState: MutableState<LibrarySubTab>,
    libraryPlaylistsViewState: MutableState<Boolean>,
    drawerLayoutState: State<DrawerLayout>,
    controllerTypeState: State<ControllerType>,
    settingsReturnFromSubScreenState: MutableState<Boolean>,
    dockSizeState: State<DockSize>,
    dockShowLabelsState: State<Boolean>,
    batteryDisplayState: State<BatteryDisplayMode>,
    clock24HourState: State<Boolean>,
    lockBackgroundState: State<HomeBackground>,
    focusOutlineArgbState: State<Int?>,
    gamesWidgetStyleState: State<GamesWidgetStyle>,
    focusOutlineThicknessState: State<Float>,
    steamGridDbKeyValidState: State<Boolean?>,
    metadataCredsState: State<MetadataCredentials>,
    metadataScrapeStatusState: MutableState<String?>,
    metadataScrapingState: MutableState<Boolean>,
    steamId64State: State<String>,
    steamDisplayNameState: State<String>,
    discordClientIdState: State<String>,
    lockScreenEnabledState: State<Boolean>,
    toastOverlayEnabledState: State<Boolean>,
    lockScreenWidgetsState: State<List<HomeWidget>>,
    dockOpacityState: State<Float>,
    solidTilesState: State<Boolean>,
    showControllerHintsState: State<Boolean>,
    importedPcGamesState: State<List<ImportedPcGame>>,
    updateAutoDownloadState: MutableState<Boolean>,
    steamGridDbKeyValidationJobState: MutableState<Job?>,
    metadataScrapeProgressState: MutableState<String?>,
    consoleHeroArtworkState: State<Map<String, String>>,
    consoleLogoArtworkState: State<Map<String, String>>
) {
    ui.rescanRetryJobState = rescanRetryJobState
    ui.scanningState = scanningState
    ui.downloadsConsoleState = downloadsConsoleState
    ui.pendingArtworkGameState = pendingArtworkGameState
    ui.needsApiKeyPromptState = needsApiKeyPromptState
    ui.scrapeOutcomesState = scrapeOutcomesState
    ui.pendingArtworkSystemState = pendingArtworkSystemState
    ui.libraryCoverDetailOpenState = libraryCoverDetailOpenState
    ui.librarySubTabState = librarySubTabState
    ui.libraryPlaylistsViewState = libraryPlaylistsViewState
    ui.drawerLayoutState = drawerLayoutState
    ui.controllerTypeState = controllerTypeState
    ui.settingsReturnFromSubScreenState = settingsReturnFromSubScreenState
    ui.dockSizeState = dockSizeState
    ui.dockShowLabelsState = dockShowLabelsState
    ui.batteryDisplayState = batteryDisplayState
    ui.clock24HourState = clock24HourState
    ui.lockBackgroundState = lockBackgroundState
    ui.focusOutlineArgbState = focusOutlineArgbState
    ui.gamesWidgetStyleState = gamesWidgetStyleState
    ui.focusOutlineThicknessState = focusOutlineThicknessState
    ui.steamGridDbKeyValidState = steamGridDbKeyValidState
    ui.metadataCredsState = metadataCredsState
    ui.metadataScrapeStatusState = metadataScrapeStatusState
    ui.metadataScrapingState = metadataScrapingState
    ui.steamId64State = steamId64State
    ui.steamDisplayNameState = steamDisplayNameState
    ui.discordClientIdState = discordClientIdState
    ui.lockScreenEnabledState = lockScreenEnabledState
    ui.toastOverlayEnabledState = toastOverlayEnabledState
    ui.lockScreenWidgetsState = lockScreenWidgetsState
    ui.dockOpacityState = dockOpacityState
    ui.solidTilesState = solidTilesState
    ui.showControllerHintsState = showControllerHintsState
    ui.importedPcGamesState = importedPcGamesState
    ui.updateAutoDownloadState = updateAutoDownloadState
    ui.steamGridDbKeyValidationJobState = steamGridDbKeyValidationJobState
    ui.metadataScrapeProgressState = metadataScrapeProgressState
    ui.consoleHeroArtworkState = consoleHeroArtworkState
    ui.consoleLogoArtworkState = consoleLogoArtworkState
}

@Composable
internal fun bindLauncherStates4(
    ui: LauncherUi,
    scrapingArtworkState: MutableState<Boolean>,
    scrapeProgressState: MutableState<String?>,
    scrapeStatusState: MutableState<String?>,
    parentMatchedFoldersState: State<Map<String, String>>,
    pendingFolderReplaceState: MutableState<Pair<GameSystem, String>?>,
    artworkBrowserTargetState: MutableState<ArtworkBrowserTarget?>,
    stripFocusedState: MutableState<Boolean>,
    pendingConfigFolderState: MutableState<String?>,
    appArtworkState: State<Map<String, String>>,
    setupCompletedState: State<Boolean>,
    hiddenGameIdsState: State<Set<String>>,
    xWidgetPanelItemState: MutableState<FocusedHomeItem?>,
    retargetAchievementWidgetState: MutableState<HomeWidget?>,
    editUpNextWidgetState: MutableState<HomeWidget?>,
    pendingPhotoSizeState: MutableState<TileSize>,
    languageCodeState: State<String>
) {
    ui.scrapingArtworkState = scrapingArtworkState
    ui.scrapeProgressState = scrapeProgressState
    ui.scrapeStatusState = scrapeStatusState
    ui.parentMatchedFoldersState = parentMatchedFoldersState
    ui.pendingFolderReplaceState = pendingFolderReplaceState
    ui.artworkBrowserTargetState = artworkBrowserTargetState
    ui.stripFocusedState = stripFocusedState
    ui.pendingConfigFolderState = pendingConfigFolderState
    ui.appArtworkState = appArtworkState
    ui.setupCompletedState = setupCompletedState
    ui.hiddenGameIdsState = hiddenGameIdsState
    ui.xWidgetPanelItemState = xWidgetPanelItemState
    ui.retargetAchievementWidgetState = retargetAchievementWidgetState
    ui.editUpNextWidgetState = editUpNextWidgetState
    ui.pendingPhotoSizeState = pendingPhotoSizeState
    ui.languageCodeState = languageCodeState
}

@Composable
internal fun bindLauncherMirrors0(
    ui: LauncherUi,
    accent: Color,
    scope: CoroutineScope,
    repository: LauncherRepository,
    resumeUi: ResumeUiState,
    overlayUi: LauncherOverlayUi,
    socialPanelOpen: Boolean,
    homeDirectionHandlers: MutableMap<Int, (FocusDirection) -> Boolean>,
    homeEntryClaims: MutableMap<Int, () -> Boolean>,
    screenEntryClaims: MutableMap<Screen, () -> Boolean>,
    context: android.content.Context,
    stripFocusRequester: FocusRequester,
    libraryContentFocusRequester: FocusRequester,
    appsContentFocusRequester: FocusRequester,
    settingsContentFocusRequester: FocusRequester,
    homeContentFocusRequester: FocusRequester,
    homeFocusRequester: FocusRequester,
    coverDetailBackdrop: CoverDetailBackdropState,
    themeFullLayout: Boolean,
    fullLayoutShell: Boolean,
    visibleGames: List<GameEntry>
) {
    val accentMirror = remember { androidx.compose.runtime.mutableStateOf(accent) }
    accentMirror.value = accent
    ui.accentState = accentMirror
    val scopeMirror = remember { androidx.compose.runtime.mutableStateOf(scope) }
    scopeMirror.value = scope
    ui.scopeState = scopeMirror
    val repositoryMirror = remember { androidx.compose.runtime.mutableStateOf(repository) }
    repositoryMirror.value = repository
    ui.repositoryState = repositoryMirror
    val resumeUiMirror = remember { androidx.compose.runtime.mutableStateOf(resumeUi) }
    resumeUiMirror.value = resumeUi
    ui.resumeUiState = resumeUiMirror
    val overlayUiMirror = remember { androidx.compose.runtime.mutableStateOf(overlayUi) }
    overlayUiMirror.value = overlayUi
    ui.overlayUiState = overlayUiMirror
    val socialPanelOpenMirror = remember { androidx.compose.runtime.mutableStateOf(socialPanelOpen) }
    socialPanelOpenMirror.value = socialPanelOpen
    ui.socialPanelOpenState = socialPanelOpenMirror
    val homeDirectionHandlersMirror = remember { androidx.compose.runtime.mutableStateOf(homeDirectionHandlers) }
    homeDirectionHandlersMirror.value = homeDirectionHandlers
    ui.homeDirectionHandlersState = homeDirectionHandlersMirror
    val homeEntryClaimsMirror = remember { androidx.compose.runtime.mutableStateOf(homeEntryClaims) }
    homeEntryClaimsMirror.value = homeEntryClaims
    ui.homeEntryClaimsState = homeEntryClaimsMirror
    val screenEntryClaimsMirror = remember { androidx.compose.runtime.mutableStateOf(screenEntryClaims) }
    screenEntryClaimsMirror.value = screenEntryClaims
    ui.screenEntryClaimsState = screenEntryClaimsMirror
    val contextMirror = remember { androidx.compose.runtime.mutableStateOf(context) }
    contextMirror.value = context
    ui.contextState = contextMirror
    val stripFocusRequesterMirror = remember { androidx.compose.runtime.mutableStateOf(stripFocusRequester) }
    stripFocusRequesterMirror.value = stripFocusRequester
    ui.stripFocusRequesterState = stripFocusRequesterMirror
    val libraryContentFocusRequesterMirror = remember { androidx.compose.runtime.mutableStateOf(libraryContentFocusRequester) }
    libraryContentFocusRequesterMirror.value = libraryContentFocusRequester
    ui.libraryContentFocusRequesterState = libraryContentFocusRequesterMirror
    val appsContentFocusRequesterMirror = remember { androidx.compose.runtime.mutableStateOf(appsContentFocusRequester) }
    appsContentFocusRequesterMirror.value = appsContentFocusRequester
    ui.appsContentFocusRequesterState = appsContentFocusRequesterMirror
    val settingsContentFocusRequesterMirror = remember { androidx.compose.runtime.mutableStateOf(settingsContentFocusRequester) }
    settingsContentFocusRequesterMirror.value = settingsContentFocusRequester
    ui.settingsContentFocusRequesterState = settingsContentFocusRequesterMirror
    val homeContentFocusRequesterMirror = remember { androidx.compose.runtime.mutableStateOf(homeContentFocusRequester) }
    homeContentFocusRequesterMirror.value = homeContentFocusRequester
    ui.homeContentFocusRequesterState = homeContentFocusRequesterMirror
    val homeFocusRequesterMirror = remember { androidx.compose.runtime.mutableStateOf(homeFocusRequester) }
    homeFocusRequesterMirror.value = homeFocusRequester
    ui.homeFocusRequesterState = homeFocusRequesterMirror
    val coverDetailBackdropMirror = remember { androidx.compose.runtime.mutableStateOf(coverDetailBackdrop) }
    coverDetailBackdropMirror.value = coverDetailBackdrop
    ui.coverDetailBackdropState = coverDetailBackdropMirror
    val themeFullLayoutMirror = remember { androidx.compose.runtime.mutableStateOf(themeFullLayout) }
    themeFullLayoutMirror.value = themeFullLayout
    ui.themeFullLayoutState = themeFullLayoutMirror
    val fullLayoutShellMirror = remember { androidx.compose.runtime.mutableStateOf(fullLayoutShell) }
    fullLayoutShellMirror.value = fullLayoutShell
    ui.fullLayoutShellState = fullLayoutShellMirror
    val visibleGamesMirror = remember { androidx.compose.runtime.mutableStateOf(visibleGames) }
    visibleGamesMirror.value = visibleGames
    ui.visibleGamesState = visibleGamesMirror
}

@Composable
internal fun bindLauncherMirrors1(
    ui: LauncherUi,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    jumpBackInGame: GameEntry?,
    jumpBackInRanked: List<GameEntry>,
    driveRestore: DriveModeRestore,
    resumeMotionReduced: Boolean,
    scannedGames: List<GameEntry>,
    gameArtworkPicker: ManagedActivityResultLauncher<Array<String>, android.net.Uri?>,
    consoleArtworkPicker: ManagedActivityResultLauncher<Array<String>, android.net.Uri?>,
    folderPicker: ManagedActivityResultLauncher<android.net.Uri?, android.net.Uri?>,
    droidDeckPackage: String?,
    driveModeUi: DriveModeUi,
    editChromeFocus: FocusRequester,
    onRemoveWidget: (HomeWidget) -> Unit,
    onRemovePinned: (PinnedItem) -> Unit,
    mediaPermissionLauncher: ManagedActivityResultLauncher<Array<String>, Map<String, Boolean>>,
    photoPicker: ManagedActivityResultLauncher<Array<String>, android.net.Uri?>,
    milestoneStates: List<Milestones.State>,
    onRemoveStat: (String) -> Unit,
    onRemoveDriveMode: () -> Unit
) {
    val playtimeMirror = remember { androidx.compose.runtime.mutableStateOf(playtime) }
    playtimeMirror.value = playtime
    ui.playtimeState = playtimeMirror
    val gameArtworkMirror = remember { androidx.compose.runtime.mutableStateOf(gameArtwork) }
    gameArtworkMirror.value = gameArtwork
    ui.gameArtworkState = gameArtworkMirror
    val jumpBackInGameMirror = remember { androidx.compose.runtime.mutableStateOf(jumpBackInGame) }
    jumpBackInGameMirror.value = jumpBackInGame
    ui.jumpBackInGameState = jumpBackInGameMirror
    val jumpBackInRankedMirror = remember { androidx.compose.runtime.mutableStateOf(jumpBackInRanked) }
    jumpBackInRankedMirror.value = jumpBackInRanked
    ui.jumpBackInRankedState = jumpBackInRankedMirror
    val driveRestoreMirror = remember { androidx.compose.runtime.mutableStateOf(driveRestore) }
    driveRestoreMirror.value = driveRestore
    ui.driveRestoreState = driveRestoreMirror
    val resumeMotionReducedMirror = remember { androidx.compose.runtime.mutableStateOf(resumeMotionReduced) }
    resumeMotionReducedMirror.value = resumeMotionReduced
    ui.resumeMotionReducedState = resumeMotionReducedMirror
    val scannedGamesMirror = remember { androidx.compose.runtime.mutableStateOf(scannedGames) }
    scannedGamesMirror.value = scannedGames
    ui.scannedGamesState = scannedGamesMirror
    val gameArtworkPickerMirror = remember { androidx.compose.runtime.mutableStateOf(gameArtworkPicker) }
    gameArtworkPickerMirror.value = gameArtworkPicker
    ui.gameArtworkPickerState = gameArtworkPickerMirror
    val consoleArtworkPickerMirror = remember { androidx.compose.runtime.mutableStateOf(consoleArtworkPicker) }
    consoleArtworkPickerMirror.value = consoleArtworkPicker
    ui.consoleArtworkPickerState = consoleArtworkPickerMirror
    val folderPickerMirror = remember { androidx.compose.runtime.mutableStateOf(folderPicker) }
    folderPickerMirror.value = folderPicker
    ui.folderPickerState = folderPickerMirror
    val droidDeckPackageMirror = remember { androidx.compose.runtime.mutableStateOf(droidDeckPackage) }
    droidDeckPackageMirror.value = droidDeckPackage
    ui.droidDeckPackageState = droidDeckPackageMirror
    val driveModeUiMirror = remember { androidx.compose.runtime.mutableStateOf(driveModeUi) }
    driveModeUiMirror.value = driveModeUi
    ui.driveModeUiState = driveModeUiMirror
    val editChromeFocusMirror = remember { androidx.compose.runtime.mutableStateOf(editChromeFocus) }
    editChromeFocusMirror.value = editChromeFocus
    ui.editChromeFocusState = editChromeFocusMirror
    val onRemoveWidgetMirror = remember { androidx.compose.runtime.mutableStateOf(onRemoveWidget) }
    onRemoveWidgetMirror.value = onRemoveWidget
    ui.onRemoveWidgetState = onRemoveWidgetMirror
    val onRemovePinnedMirror = remember { androidx.compose.runtime.mutableStateOf(onRemovePinned) }
    onRemovePinnedMirror.value = onRemovePinned
    ui.onRemovePinnedState = onRemovePinnedMirror
    val mediaPermissionLauncherMirror = remember { androidx.compose.runtime.mutableStateOf(mediaPermissionLauncher) }
    mediaPermissionLauncherMirror.value = mediaPermissionLauncher
    ui.mediaPermissionLauncherState = mediaPermissionLauncherMirror
    val photoPickerMirror = remember { androidx.compose.runtime.mutableStateOf(photoPicker) }
    photoPickerMirror.value = photoPicker
    ui.photoPickerState = photoPickerMirror
    val milestoneStatesMirror = remember { androidx.compose.runtime.mutableStateOf(milestoneStates) }
    milestoneStatesMirror.value = milestoneStates
    ui.milestoneStatesState = milestoneStatesMirror
    val onRemoveStatMirror = remember { androidx.compose.runtime.mutableStateOf(onRemoveStat) }
    onRemoveStatMirror.value = onRemoveStat
    ui.onRemoveStatState = onRemoveStatMirror
    val onRemoveDriveModeMirror = remember { androidx.compose.runtime.mutableStateOf(onRemoveDriveMode) }
    onRemoveDriveModeMirror.value = onRemoveDriveMode
    ui.onRemoveDriveModeState = onRemoveDriveModeMirror
}

@Composable
internal fun bindLauncherMirrors2(
    ui: LauncherUi,
    homeEditFallbacks: MutableMap<Int, () -> Boolean>,
    yPressRequests: MutableStateFlow<Int>,
    hiddenGames: List<GameEntry>,
    parentFolderPicker: ManagedActivityResultLauncher<android.net.Uri?, android.net.Uri?>,
    droidDeckFolderPicker: ManagedActivityResultLauncher<android.net.Uri?, android.net.Uri?>,
    capturesPermissionLauncher: ManagedActivityResultLauncher<Array<String>, Map<String, Boolean>>,
    detailBottomClearance: Dp,
    xPressRequests: MutableStateFlow<Int>,
    backgroundPicker: ManagedActivityResultLauncher<Array<String>, android.net.Uri?>,
    gifPicker: ManagedActivityResultLauncher<Array<String>, android.net.Uri?>,
    focusOutlineStyle: FocusOutlineStyle,
    onLockScreenChanged: (Boolean) -> Unit,
    onToastOverlayChanged: (Boolean) -> Unit,
    overlayGranted: Boolean,
    notificationAccessGranted: Boolean,
    onNotificationsOpenChanged: (Boolean) -> Unit,
    compatFolderPicker: ManagedActivityResultLauncher<android.net.Uri?, android.net.Uri?>,
    bluetoothPermissionLauncher: ManagedActivityResultLauncher<String, Boolean>,
    homeRoleLauncher: ManagedActivityResultLauncher<android.content.Intent, ActivityResult>
) {
    val homeEditFallbacksMirror = remember { androidx.compose.runtime.mutableStateOf(homeEditFallbacks) }
    homeEditFallbacksMirror.value = homeEditFallbacks
    ui.homeEditFallbacksState = homeEditFallbacksMirror
    val yPressRequestsMirror = remember { androidx.compose.runtime.mutableStateOf(yPressRequests) }
    yPressRequestsMirror.value = yPressRequests
    ui.yPressRequestsState = yPressRequestsMirror
    val hiddenGamesMirror = remember { androidx.compose.runtime.mutableStateOf(hiddenGames) }
    hiddenGamesMirror.value = hiddenGames
    ui.hiddenGamesState = hiddenGamesMirror
    val parentFolderPickerMirror = remember { androidx.compose.runtime.mutableStateOf(parentFolderPicker) }
    parentFolderPickerMirror.value = parentFolderPicker
    ui.parentFolderPickerState = parentFolderPickerMirror
    val droidDeckFolderPickerMirror = remember { androidx.compose.runtime.mutableStateOf(droidDeckFolderPicker) }
    droidDeckFolderPickerMirror.value = droidDeckFolderPicker
    ui.droidDeckFolderPickerState = droidDeckFolderPickerMirror
    val capturesPermissionLauncherMirror = remember { androidx.compose.runtime.mutableStateOf(capturesPermissionLauncher) }
    capturesPermissionLauncherMirror.value = capturesPermissionLauncher
    ui.capturesPermissionLauncherState = capturesPermissionLauncherMirror
    val detailBottomClearanceMirror = remember { androidx.compose.runtime.mutableStateOf(detailBottomClearance) }
    detailBottomClearanceMirror.value = detailBottomClearance
    ui.detailBottomClearanceState = detailBottomClearanceMirror
    val xPressRequestsMirror = remember { androidx.compose.runtime.mutableStateOf(xPressRequests) }
    xPressRequestsMirror.value = xPressRequests
    ui.xPressRequestsState = xPressRequestsMirror
    val backgroundPickerMirror = remember { androidx.compose.runtime.mutableStateOf(backgroundPicker) }
    backgroundPickerMirror.value = backgroundPicker
    ui.backgroundPickerState = backgroundPickerMirror
    val gifPickerMirror = remember { androidx.compose.runtime.mutableStateOf(gifPicker) }
    gifPickerMirror.value = gifPicker
    ui.gifPickerState = gifPickerMirror
    val focusOutlineStyleMirror = remember { androidx.compose.runtime.mutableStateOf(focusOutlineStyle) }
    focusOutlineStyleMirror.value = focusOutlineStyle
    ui.focusOutlineStyleState = focusOutlineStyleMirror
    val onLockScreenChangedMirror = remember { androidx.compose.runtime.mutableStateOf(onLockScreenChanged) }
    onLockScreenChangedMirror.value = onLockScreenChanged
    ui.onLockScreenChangedState = onLockScreenChangedMirror
    val onToastOverlayChangedMirror = remember { androidx.compose.runtime.mutableStateOf(onToastOverlayChanged) }
    onToastOverlayChangedMirror.value = onToastOverlayChanged
    ui.onToastOverlayChangedState = onToastOverlayChangedMirror
    val overlayGrantedMirror = remember { androidx.compose.runtime.mutableStateOf(overlayGranted) }
    overlayGrantedMirror.value = overlayGranted
    ui.overlayGrantedState = overlayGrantedMirror
    val notificationAccessGrantedMirror = remember { androidx.compose.runtime.mutableStateOf(notificationAccessGranted) }
    notificationAccessGrantedMirror.value = notificationAccessGranted
    ui.notificationAccessGrantedState = notificationAccessGrantedMirror
    val onNotificationsOpenChangedMirror = remember { androidx.compose.runtime.mutableStateOf(onNotificationsOpenChanged) }
    onNotificationsOpenChangedMirror.value = onNotificationsOpenChanged
    ui.onNotificationsOpenChangedState = onNotificationsOpenChangedMirror
    val compatFolderPickerMirror = remember { androidx.compose.runtime.mutableStateOf(compatFolderPicker) }
    compatFolderPickerMirror.value = compatFolderPicker
    ui.compatFolderPickerState = compatFolderPickerMirror
    val bluetoothPermissionLauncherMirror = remember { androidx.compose.runtime.mutableStateOf(bluetoothPermissionLauncher) }
    bluetoothPermissionLauncherMirror.value = bluetoothPermissionLauncher
    ui.bluetoothPermissionLauncherState = bluetoothPermissionLauncherMirror
    val homeRoleLauncherMirror = remember { androidx.compose.runtime.mutableStateOf(homeRoleLauncher) }
    homeRoleLauncherMirror.value = homeRoleLauncher
    ui.homeRoleLauncherState = homeRoleLauncherMirror
}

internal fun bindLauncherActions0(
    ui: LauncherUi,
    cancelDive: () -> Unit,
    closeSocial: () -> Unit,
    cancelUncommittedCrossPageCarry: () -> Unit,
    exitHomeEdit: () -> Unit,
    pickUpWidget: (HomeWidget) -> Unit,
    pickUpPinned: (PinnedItem) -> Unit,
    pickUpStat: (String) -> Unit,
    pickUpDriveMode: () -> Unit,
    statToWidget: (String, Int, Int) -> Unit,
    widgetEscapeAbove: (HomeWidget) -> Unit,
    goHome: () -> Unit,
    openToastTarget: (RiftToastEvent) -> Unit,
    cycleTab: (Int) -> Unit,
    pokeDock: () -> Unit,
    claimHomeEntry: (Int) -> Boolean,
    doRescan: () -> Unit,
    requestBluetoothPermission: () -> Unit,
    requestMediaPermission: () -> Unit,
    requestHomeRole: () -> Unit,
    pickFolder: (GameSystem) -> Unit,
    pickFolderToReplace: (GameSystem, String) -> Unit,
    pickCompatFolder: (String) -> Unit,
    pickPhoto: (TileSize, HomePlacement?) -> Unit,
    changePhoto: (HomeWidget) -> Unit,
    pickBackgroundImage: () -> Unit,
    pickGameArtwork: (GameEntry) -> Unit,
    pickConsoleArtwork: (GameSystem) -> Unit,
    pickBackgroundGif: () -> Unit,
    openDroidDeck: () -> Unit,
    openMachlator: () -> Unit
) {
    ui.cancelDiveImpl = cancelDive
    ui.closeSocialImpl = closeSocial
    ui.cancelUncommittedCrossPageCarryImpl = cancelUncommittedCrossPageCarry
    ui.exitHomeEditImpl = exitHomeEdit
    ui.pickUpWidgetImpl = pickUpWidget
    ui.pickUpPinnedImpl = pickUpPinned
    ui.pickUpStatImpl = pickUpStat
    ui.pickUpDriveModeImpl = pickUpDriveMode
    ui.statToWidgetImpl = statToWidget
    ui.widgetEscapeAboveImpl = widgetEscapeAbove
    ui.goHomeImpl = goHome
    ui.openToastTargetImpl = openToastTarget
    ui.cycleTabImpl = cycleTab
    ui.pokeDockImpl = pokeDock
    ui.claimHomeEntryImpl = claimHomeEntry
    ui.doRescanImpl = doRescan
    ui.requestBluetoothPermissionImpl = requestBluetoothPermission
    ui.requestMediaPermissionImpl = requestMediaPermission
    ui.requestHomeRoleImpl = requestHomeRole
    ui.pickFolderImpl = pickFolder
    ui.pickFolderToReplaceImpl = pickFolderToReplace
    ui.pickCompatFolderImpl = pickCompatFolder
    ui.pickPhotoImpl = pickPhoto
    ui.changePhotoImpl = changePhoto
    ui.pickBackgroundImageImpl = pickBackgroundImage
    ui.pickGameArtworkImpl = pickGameArtwork
    ui.pickConsoleArtworkImpl = pickConsoleArtwork
    ui.pickBackgroundGifImpl = pickBackgroundGif
    ui.openDroidDeckImpl = openDroidDeck
    ui.openMachlatorImpl = openMachlator
}

internal fun bindLauncherActions1(
    ui: LauncherUi,
    testApiKey: (String, (SteamGridDb.KeyCheck) -> Unit) -> Unit,
    onSteamGridDbKeyChanged: (String) -> Unit,
    onDiscordClientIdChanged: (String) -> Unit,
    fetchMetadataFor: (GameEntry, Boolean) -> Unit,
    scrapeAllMetadata: () -> Unit,
    scrapeGame: (GameEntry) -> Unit,
    scrapeConsole: (GameSystem) -> Unit,
    scrapeAllArtwork: () -> Unit,
    clearDownloadedArtwork: () -> Unit,
    launchDroidDeckGame: (String, String, String?, String) -> Boolean,
    frontEndPackage: (String) -> String?,
    emulatorForGame: (GameEntry) -> String,
    launchPackage: (String, String?) -> Unit,
    launchGame: (GameEntry) -> Unit,
    openAppInfo: (String) -> Unit,
    uninstallApp: (String) -> Unit,
    openGameFile: (GameEntry) -> Unit,
    openEmulatorInfo: (GameEntry) -> Unit,
    openSystemSettings: (String, String) -> Unit,
    addClockWidget: (TileSize, HomePlacement?) -> Unit,
    addGameWidget: (GameEntry, TileSize, HomePlacement?) -> Unit,
    addAppWidget: (InstalledApp, TileSize, HomePlacement?) -> Unit,
    addPlaytimeWidget: (TileSize, HomePlacement?) -> Unit,
    addDriveModesWidget: (TileSize, HomePlacement?) -> Unit,
    addQuickSettingsWidget: (TileSize, HomePlacement?) -> Unit,
    addHeroWidget: (GameEntry, TileSize, HomePlacement?) -> Unit,
    addJumpBackInWidget: (TileSize, HomePlacement?) -> Unit,
    addFavoritesWidget: (TileSize, HomePlacement?) -> Unit,
    addAchievementPointsWidget: (TileSize, HomePlacement?, String) -> Unit,
    addAchievementGameWidget: (GameEntry, TileSize, HomePlacement?, Boolean) -> Unit
) {
    ui.testApiKeyImpl = testApiKey
    ui.onSteamGridDbKeyChangedImpl = onSteamGridDbKeyChanged
    ui.onDiscordClientIdChangedImpl = onDiscordClientIdChanged
    ui.fetchMetadataForImpl = fetchMetadataFor
    ui.scrapeAllMetadataImpl = scrapeAllMetadata
    ui.scrapeGameImpl = scrapeGame
    ui.scrapeConsoleImpl = scrapeConsole
    ui.scrapeAllArtworkImpl = scrapeAllArtwork
    ui.clearDownloadedArtworkImpl = clearDownloadedArtwork
    ui.launchDroidDeckGameImpl = launchDroidDeckGame
    ui.frontEndPackageImpl = frontEndPackage
    ui.emulatorForGameImpl = emulatorForGame
    ui.launchPackageImpl = launchPackage
    ui.launchGameImpl = launchGame
    ui.openAppInfoImpl = openAppInfo
    ui.uninstallAppImpl = uninstallApp
    ui.openGameFileImpl = openGameFile
    ui.openEmulatorInfoImpl = openEmulatorInfo
    ui.openSystemSettingsImpl = openSystemSettings
    ui.addClockWidgetImpl = addClockWidget
    ui.addGameWidgetImpl = addGameWidget
    ui.addAppWidgetImpl = addAppWidget
    ui.addPlaytimeWidgetImpl = addPlaytimeWidget
    ui.addDriveModesWidgetImpl = addDriveModesWidget
    ui.addQuickSettingsWidgetImpl = addQuickSettingsWidget
    ui.addHeroWidgetImpl = addHeroWidget
    ui.addJumpBackInWidgetImpl = addJumpBackInWidget
    ui.addFavoritesWidgetImpl = addFavoritesWidget
    ui.addAchievementPointsWidgetImpl = addAchievementPointsWidget
    ui.addAchievementGameWidgetImpl = addAchievementGameWidget
}

internal fun bindLauncherActions2(
    ui: LauncherUi,
    addStorageWidget: (TileSize, HomePlacement?) -> Unit,
    addUpdatesWidget: (TileSize, HomePlacement?) -> Unit,
    addBatteryForecastWidget: (TileSize, HomePlacement?) -> Unit,
    addTodaySessionWidget: (TileSize, HomePlacement?) -> Unit,
    addThermalsWidget: (TileSize, HomePlacement?) -> Unit,
    addQuickTogglesWidget: (TileSize, HomePlacement?) -> Unit,
    addRecentCapturesWidget: (TileSize, HomePlacement?) -> Unit,
    addRaNextUnlockWidget: (TileSize, HomePlacement?, String) -> Unit,
    addUpNextWidget: (List<String>, TileSize, HomePlacement?) -> Unit,
    addPickForMeWidget: (TileSize, HomePlacement?) -> Unit,
    addFreeThisWeekWidget: (TileSize, HomePlacement?) -> Unit,
    openAchievementsFromWidget: (String?) -> Unit,
    checkUpdatesFromWidget: () -> Unit,
    addHomePage: (HomePageKind) -> Unit,
    deleteHomePage: (Int) -> Unit,
    onDataFolderPicked: (Uri?) -> Unit,
    scrapeSpineFor: suspend (GameEntry) -> Boolean
) {
    ui.addStorageWidgetImpl = addStorageWidget
    ui.addUpdatesWidgetImpl = addUpdatesWidget
    ui.addBatteryForecastWidgetImpl = addBatteryForecastWidget
    ui.addTodaySessionWidgetImpl = addTodaySessionWidget
    ui.addThermalsWidgetImpl = addThermalsWidget
    ui.addQuickTogglesWidgetImpl = addQuickTogglesWidget
    ui.addRecentCapturesWidgetImpl = addRecentCapturesWidget
    ui.addRaNextUnlockWidgetImpl = addRaNextUnlockWidget
    ui.addUpNextWidgetImpl = addUpNextWidget
    ui.addPickForMeWidgetImpl = addPickForMeWidget
    ui.addFreeThisWeekWidgetImpl = addFreeThisWeekWidget
    ui.openAchievementsFromWidgetImpl = openAchievementsFromWidget
    ui.checkUpdatesFromWidgetImpl = checkUpdatesFromWidget
    ui.addHomePageImpl = addHomePage
    ui.deleteHomePageImpl = deleteHomePage
    ui.onDataFolderPickedImpl = onDataFolderPicked
    ui.scrapeSpineForImpl = scrapeSpineFor
}
