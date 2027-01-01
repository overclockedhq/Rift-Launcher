package com.overclocked.launcher

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import com.overclocked.launcher.data.FinishedPlaySession
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.HomeWidget
import com.overclocked.launcher.ui.components.LibraryNav

/**
 * Overlay and detail state for [LauncherApp].
 *
 * The MaterialTheme content lambda used to capture every one of these
 * values separately. After the widget-detail and library work landed,
 * that capture list passed the JVM limit of 255 method argument slots
 * and the launcher died on the first frame with ClassFormatError.
 * The lambda now captures this one holder instead.
 */
internal class LauncherOverlayUi {
    lateinit var statDetailState: MutableState<String?>
    lateinit var libraryNavState: MutableState<LibraryNav>
    lateinit var statDetailFromWidgetState: MutableState<Boolean>
    lateinit var detailReturnIdState: MutableState<String?>
    lateinit var finishedPlaySessionsState: State<List<FinishedPlaySession>>
    lateinit var allGamesLibraryViewState: State<String>
    lateinit var emulatorPickerGameState: MutableState<GameEntry?>
    lateinit var addPcGameOpenState: MutableState<Boolean>
    lateinit var quickSettingsOpenState: MutableState<Boolean>
    lateinit var notificationsShownState: MutableState<Boolean>
    lateinit var detailWidgetIdState: MutableState<String?>
    lateinit var playlistPickerGameState: MutableState<GameEntry?>
    lateinit var artworkBrowserTargetState: MutableState<ArtworkBrowserTarget?>
    lateinit var fitEditorTargetState: MutableState<ArtworkFitTarget?>
    lateinit var retargetHeroWidgetState: MutableState<HomeWidget?>
    lateinit var needsApiKeyPromptState: MutableState<Boolean>
    lateinit var pendingRemovalState: MutableState<PendingRemoval?>
    lateinit var libraryModalOpenState: MutableState<Boolean>
    lateinit var ctShowOpenState: MutableState<Boolean>
    lateinit var homeLayoutMenuOpenState: MutableState<Boolean>
    lateinit var xWidgetPanelOpenState: MutableState<Boolean>
    lateinit var xMenuTargetState: MutableState<XMenuTarget?>
    lateinit var xStatKeyState: MutableState<String?>
    lateinit var xDriveModeOpenState: MutableState<Boolean>
    lateinit var pagesOverviewOpenState: MutableState<Boolean>
    lateinit var addPageDialogOpenState: MutableState<Boolean>
    lateinit var deletePageConfirmState: MutableState<Int?>
    lateinit var setupOpenState: MutableState<Boolean>
    lateinit var libraryGameDetailOpenState: MutableState<Boolean>
    lateinit var updatePromptState: MutableState<Pair<String, Int?>?>

    var statDetail: String?
        get() = statDetailState.value
        set(value) { statDetailState.value = value }
    var libraryNav: LibraryNav
        get() = libraryNavState.value
        set(value) { libraryNavState.value = value }
    var statDetailFromWidget: Boolean
        get() = statDetailFromWidgetState.value
        set(value) { statDetailFromWidgetState.value = value }
    var detailReturnId: String?
        get() = detailReturnIdState.value
        set(value) { detailReturnIdState.value = value }
    val finishedPlaySessions: List<FinishedPlaySession>
        get() = finishedPlaySessionsState.value
    val allGamesLibraryView: String
        get() = allGamesLibraryViewState.value
    var emulatorPickerGame: GameEntry?
        get() = emulatorPickerGameState.value
        set(value) { emulatorPickerGameState.value = value }
    var addPcGameOpen: Boolean
        get() = addPcGameOpenState.value
        set(value) { addPcGameOpenState.value = value }
    var quickSettingsOpen: Boolean
        get() = quickSettingsOpenState.value
        set(value) { quickSettingsOpenState.value = value }
    var notificationsShown: Boolean
        get() = notificationsShownState.value
        set(value) { notificationsShownState.value = value }
    var detailWidgetId: String?
        get() = detailWidgetIdState.value
        set(value) { detailWidgetIdState.value = value }
    var playlistPickerGame: GameEntry?
        get() = playlistPickerGameState.value
        set(value) { playlistPickerGameState.value = value }
    var artworkBrowserTarget: ArtworkBrowserTarget?
        get() = artworkBrowserTargetState.value
        set(value) { artworkBrowserTargetState.value = value }
    var fitEditorTarget: ArtworkFitTarget?
        get() = fitEditorTargetState.value
        set(value) { fitEditorTargetState.value = value }
    var retargetHeroWidget: HomeWidget?
        get() = retargetHeroWidgetState.value
        set(value) { retargetHeroWidgetState.value = value }
    var needsApiKeyPrompt: Boolean
        get() = needsApiKeyPromptState.value
        set(value) { needsApiKeyPromptState.value = value }
    var pendingRemoval: PendingRemoval?
        get() = pendingRemovalState.value
        set(value) { pendingRemovalState.value = value }
    var libraryModalOpen: Boolean
        get() = libraryModalOpenState.value
        set(value) { libraryModalOpenState.value = value }
    var ctShowOpen: Boolean
        get() = ctShowOpenState.value
        set(value) { ctShowOpenState.value = value }
    var homeLayoutMenuOpen: Boolean
        get() = homeLayoutMenuOpenState.value
        set(value) { homeLayoutMenuOpenState.value = value }
    var xWidgetPanelOpen: Boolean
        get() = xWidgetPanelOpenState.value
        set(value) { xWidgetPanelOpenState.value = value }
    var xMenuTarget: XMenuTarget?
        get() = xMenuTargetState.value
        set(value) { xMenuTargetState.value = value }
    var xStatKey: String?
        get() = xStatKeyState.value
        set(value) { xStatKeyState.value = value }
    var xDriveModeOpen: Boolean
        get() = xDriveModeOpenState.value
        set(value) { xDriveModeOpenState.value = value }
    var pagesOverviewOpen: Boolean
        get() = pagesOverviewOpenState.value
        set(value) { pagesOverviewOpenState.value = value }
    var addPageDialogOpen: Boolean
        get() = addPageDialogOpenState.value
        set(value) { addPageDialogOpenState.value = value }
    var deletePageConfirm: Int?
        get() = deletePageConfirmState.value
        set(value) { deletePageConfirmState.value = value }
    var setupOpen: Boolean
        get() = setupOpenState.value
        set(value) { setupOpenState.value = value }
    var libraryGameDetailOpen: Boolean
        get() = libraryGameDetailOpenState.value
        set(value) { libraryGameDetailOpenState.value = value }
    var updatePrompt: Pair<String, Int?>?
        get() = updatePromptState.value
        set(value) { updatePromptState.value = value }
}
