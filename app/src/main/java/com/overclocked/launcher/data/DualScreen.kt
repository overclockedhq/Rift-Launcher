package com.overclocked.launcher.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 0.6.0 dual screen (AYN Thor and other two-display handhelds).
 * The Settings > System > Displays toggle, persisted locally.
 * Off by default, so single-screen devices behave exactly as before.
 */
object DualScreenPrefs {
    /**
     * Ship gate (0.5.8 split, Chris Dec 17): dual-screen code stays
     * merged but unreachable until Thor testers polish it. While
     * false, [init] forces the Dual screen + preview toggles off
     * (persisted test-build values included), [set]/[setPreview]
     * no-op, and Settings hides the Displays entries. 0.6.0 ships
     * dual-screen by flipping this one flag.
     */
    const val DUAL_SCREEN_SHIPPED = true

    private const val PREFS = "rift_dual_screen"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_SWAPPED = "swapped"
    private const val KEY_PREVIEW = "single_preview"
    private const val KEY_BOTTOM = "bottom_mode"
    private const val KEY_DIRECTOR = "director"
    private const val KEY_STATUS_BOTTOM = "status_bar_bottom"
    private val _bottomMode = MutableStateFlow(DualBottomMode.CONTROL)
    /** What fills the bottom screen when the current view has nothing for it. Control panel by default. */
    val bottomMode: StateFlow<DualBottomMode> = _bottomMode.asStateFlow()
    private val _director = MutableStateFlow(false)
    /** Director mode: the hover hero renders as a scaled "as if running" preview. Off by default. */
    val director: StateFlow<Boolean> = _director.asStateFlow()
    private val _statusBarOnBottom = MutableStateFlow(false)
    /**
     * Dual screen: which physical screen shows Rift's status bar. False (default) = top screen,
     * true = bottom screen. Independent of the Dual screen switch and of Swap screens
     * (it is tied to the physical screen, so swapping content never moves the bar).
     */
    val statusBarOnBottom: StateFlow<Boolean> = _statusBarOnBottom.asStateFlow()
    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()
    private val _swapped = MutableStateFlow(false)
    /** Swap screens: map / hero art on the bottom display, lists on top. Off by default. */
    val swapped: StateFlow<Boolean> = _swapped.asStateFlow()
    private val _preview = MutableStateFlow(false)
    /** Testing aid: simulate the dual-screen split on a single-screen device. Off by default. */
    val preview: StateFlow<Boolean> = _preview.asStateFlow()
    private val _previewBottom = MutableStateFlow(false)
    /** Preview: false shows the simulated top view, true the simulated bottom view. */
    val previewBottom: StateFlow<Boolean> = _previewBottom.asStateFlow()
    @Volatile private var loaded = false

    fun init(context: Context) {
        if (loaded) return
        loaded = true
        if (DUAL_SCREEN_SHIPPED) {
            _enabled.value = context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_ENABLED, false)
            _preview.value = context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_PREVIEW, false)
        } else {
            // Gated (0.5.8): never resurrect dual-screen from a
            // test build's persisted toggles. The stored values
            // stay untouched, so flipping the flag in 0.6.0
            // restores the tester's choices.
            _enabled.value = false
            _preview.value = false
            _previewBottom.value = false
        }
        _swapped.value = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_SWAPPED, false)
        val sp = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _bottomMode.value = sp.getString(KEY_BOTTOM, null)
            ?.let { n -> DualBottomMode.entries.firstOrNull { it.name == n } } ?: DualBottomMode.CONTROL
        _director.value = sp.getBoolean(KEY_DIRECTOR, false)
        _statusBarOnBottom.value = sp.getBoolean(KEY_STATUS_BOTTOM, false)
    }

    fun setBottomMode(context: Context, mode: DualBottomMode) {
        init(context)
        _bottomMode.value = mode
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_BOTTOM, mode.name).apply()
    }

    fun setDirector(context: Context, on: Boolean) {
        init(context)
        _director.value = on
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_DIRECTOR, on).apply()
    }

    fun setStatusBarOnBottom(context: Context, on: Boolean) {
        init(context)
        _statusBarOnBottom.value = on
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_STATUS_BOTTOM, on).apply()
    }

    fun setSwapped(context: Context, on: Boolean) {
        init(context)
        _swapped.value = on
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SWAPPED, on).apply()
    }

    fun setPreview(context: Context, on: Boolean) {
        if (!DUAL_SCREEN_SHIPPED) return
        init(context)
        _preview.value = on
        _previewBottom.value = false
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_PREVIEW, on).apply()
    }

    /** Preview: flip between the simulated top and bottom views. */
    fun flipPreview() { if (DUAL_SCREEN_SHIPPED) _previewBottom.value = !_previewBottom.value }

    fun set(context: Context, on: Boolean) {
        if (!DUAL_SCREEN_SHIPPED) return
        loaded = true
        _enabled.value = on
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, on).apply()
    }
}

/** The bottom screen's fallback content (Settings > Displays > Bottom screen). */
enum class DualBottomMode(val label: String) { CONTROL("Control panel"), APPS("Apps"), HOME("Home"), DISCORD("Social") }

/** The game under controller focus, mirrored as a hero view on the other screen. */
data class DualHero(
    val id: String,
    val title: String,
    val platform: String,
    val heroArtPath: String? = null,
    val boxArtPath: String? = null,
    val logoArtPath: String? = null,
    val playtimeMinutes: Int = 0,
    val lastPlayedEpochMs: Long = 0,
    /** RetroAchievements completion, or null when the game has no matched set. */
    val achievementPercent: Int? = null,
)

/** What the bottom screen is showing. */
sealed interface DualScene {
    data object Idle : DualScene
    /** One game's RetroAchievements set: hero on top, list on the bottom. */
    data class Achievements(
        val gameTitle: String,
        val progress: RetroAchievements.RaGameProgress,
        val heroArtPath: String?,
        val boxArtPath: String?,
    ) : DualScene
    /**
     * Dual-screen Achievements browse: the default Achievements library stays on the
     * main screen (wallpaper, tabs, status, dock). The other screen lists the focused
     * game's achievements. Swap screens can move the library to the bottom display;
     * the main screen still keeps the default chrome and navigation.
     */
    data class AchievementsLibrary(
        val selected: Achievements?,
        /** True after A / click opens the selected game: the companion side shows its artwork. */
        val opened: Boolean = false,
    ) : DualScene

    /** The Milestone Map on top, reward / chase / tier list on the bottom. */
    data class MilestonesScene(val states: List<Milestones.State>) : DualScene
    /**
     * Dual-screen Milestones browse: the default Milestones library stays on the
     * main screen (wallpaper, tabs, status, dock). The other screen lists the focused
     * game's milestones. Swap screens can move the library to the bottom display;
     * the main screen still keeps the default chrome and navigation.
     */
    data class MilestonesListScene(
        val states: List<Milestones.State>,
        /** Focused / picked game title, shown on the companion list header. */
        val gameTitle: String? = null,
        /** Focused / picked milestone id, highlighted on the companion list. */
        val highlightId: String? = null,
    ) : DualScene
    /** One game's milestones on dual screen: hero pre-screen on main, that game's milestones on secondary. */
    data class MilestoneGame(
        val gameTitle: String,
        val states: List<Milestones.State>,
        val heroArtPath: String?,
        val boxArtPath: String?,
    ) : DualScene

    /**
     * 0.6.0 new-view splits (approved dual-screen concept): the top screen keeps the
     * live 0.5.9 view, the other screen shows that view's companion panel.
     */
    data class ConsolePicker(
        val system: GameSystem,
        val name: String,
        val shortName: String,
        val emulatorLabel: String,
        val gamesCount: Int,
        val playtimeMinutes: Int,
        val lastPlayedText: String,
        val artworkPath: String?,
        val samples: List<DualHero>,
        val onOpen: () -> Unit,
        val onOptions: () -> Unit,
    ) : DualScene
    data class ConsoleDetail(
        val system: GameSystem,
        val name: String,
        val shortName: String,
        val emulatorLabel: String,
        val gamesCount: Int,
        val foldersLabel: String,
        val profileLabel: String,
        val profileValue: String,
        val tileSpan: Int,
        val focused: DualHero?,
        val focusedBeaten: Boolean,
        val onPlay: (String) -> Unit,
        val onShelfShift: (String) -> Unit,
        val onToggleBeaten: (String) -> Unit,
        val onHide: (String) -> Unit,
        val onSetup: () -> Unit,
    ) : DualScene
    data class PlaylistRack(
        val key: String,
        val title: String,
        val tag: String,
        val description: String,
        val games: List<DualHero>,
        val featureId: String?,
        val tint: Long,
        val openLabel: String,
        val onOpen: () -> Unit,
        val onPlay: (String) -> Unit,
        /** Rack entry kind: "collection", "surprise" or "new" (the Add new playlist cover). */
        val kind: String = "collection",
    ) : DualScene
    data class PlaylistBinder(
        val key: String,
        val title: String,
        val focused: DualHero?,
        val beaten: Boolean,
        val rating: Double?,
        val onPlay: (String) -> Unit,
        val onShelfShift: (String) -> Unit,
        val onToggleBeaten: (String) -> Unit,
        val onHide: (String) -> Unit,
        /** Next milestone for the focused game ("Night Owl next"), or null when unknown. */
        val milestoneLine: String? = null,
    ) : DualScene
    data class ShelfShiftDetail(
        val game: DualHero,
        val beaten: Boolean,
        val hidden: Boolean,
        val resumable: Boolean,
        val emulatorLabel: String,
        val rating: Double?,
        val milestoneLine: String?,
        val onPlay: () -> Unit,
        val onToggleBeaten: () -> Unit,
        val onHide: () -> Unit,
        val onDetails: () -> Unit,
    ) : DualScene
}

/** True for the 0.6.0 new-view scenes whose top is the live launcher UI. */
fun DualScene.isNewViewScene(): Boolean = when (this) {
    is DualScene.ConsolePicker, is DualScene.ConsoleDetail, is DualScene.PlaylistRack,
    is DualScene.PlaylistBinder, is DualScene.ShelfShiftDetail -> true
    else -> false
}

/**
 * True when the simulated top view should leave the real launcher UI visible.
 * Achievements and Milestones library scenes keep the default top chrome so
 * Games / Milestones / Achievements stay reachable.
 */
fun DualScene.keepsLiveTopUi(): Boolean =
    this == DualScene.Idle || isNewViewScene() ||
        this is DualScene.AchievementsLibrary || this is DualScene.MilestonesListScene

/** Shared state between the top (main) display and the bottom Presentation. */
object DualScreenBus {
    private val _active = MutableStateFlow(false)
    /** True only while the bottom-screen Presentation is showing. */
    val active: StateFlow<Boolean> = _active.asStateFlow()
    private val _scene = MutableStateFlow<DualScene>(DualScene.Idle)
    val scene: StateFlow<DualScene> = _scene.asStateFlow()

    fun setActive(on: Boolean) { _active.value = on }
    private val _simulating = MutableStateFlow(false)
    /** True while the single-screen preview stands in for a real second display. */
    val simulating: StateFlow<Boolean> = _simulating.asStateFlow()
    fun setSimulating(on: Boolean) { _simulating.value = on }
    fun show(scene: DualScene) { _scene.value = scene }
    /** Clears [scene] only if it is still the one on screen. */
    fun clear(scene: DualScene) { if (_scene.value == scene) _scene.value = DualScene.Idle }
    fun clearIf(predicate: (DualScene) -> Boolean) { if (predicate(_scene.value)) _scene.value = DualScene.Idle }

    // New-view scene stack: surfaces underneath (picker under console detail, rack
    // under binder, detail under Shelf Shift) stay composed, so each surface claims
    // the scene while it is on top and releases it on exit; the scene underneath is
    // restored instead of falling back to Idle.
    private val sceneClaims = LinkedHashMap<Any, DualScene>()

    @Synchronized
    fun claim(owner: Any, scene: DualScene) {
        val wasTop = sceneClaims.keys.lastOrNull() === owner
        val existed = sceneClaims.containsKey(owner)
        sceneClaims[owner] = scene
        if (!existed || wasTop) _scene.value = scene
    }

    @Synchronized
    fun release(owner: Any) {
        val owned = sceneClaims[owner] ?: return
        val wasTop = sceneClaims.keys.lastOrNull() === owner
        sceneClaims.remove(owner)
        if (wasTop && _scene.value == owned) {
            _scene.value = sceneClaims.values.lastOrNull() ?: DualScene.Idle
        }
    }

    /** Inputs for the Achievements library overview when Swap screens puts it on the bottom display. */
    data class AchievementsLibraryInputs(
        val games: List<com.overclocked.launcher.data.GameEntry>,
        val gameArtwork: Map<String, String>,
        val gameHeroArtwork: Map<String, String>,
        val gameLogoArtwork: Map<String, String>,
        val playtime: Map<String, com.overclocked.launcher.data.PlaytimeEntry>,
    )
    private val _achievementsLibrary = MutableStateFlow<AchievementsLibraryInputs?>(null)
    val achievementsLibrary: StateFlow<AchievementsLibraryInputs?> = _achievementsLibrary.asStateFlow()
    fun setAchievementsLibrary(inputs: AchievementsLibraryInputs?) { _achievementsLibrary.value = inputs }

    private val _achSort = MutableStateFlow<String?>(null)
    /** Shared Achievements sort (enum name) so the mirrored library follows the same sort. */
    val achSort: StateFlow<String?> = _achSort.asStateFlow()
    fun setAchSort(name: String?) { _achSort.value = name }
    private val _achSelectedId = MutableStateFlow<String?>(null)
    /** Game picked with A on the Achievements library while dual screen is on. */
    val achSelectedId: StateFlow<String?> = _achSelectedId.asStateFlow()
    fun setAchSelected(id: String?) { _achSelectedId.value = id }
    private val _achOpenedId = MutableStateFlow<String?>(null)
    /** Game opened with A / click on dual-screen Achievements; the other screen shows its artwork. */
    val achOpenedId: StateFlow<String?> = _achOpenedId.asStateFlow()
    fun setAchOpened(id: String?) { _achOpenedId.value = id }

    /** Inputs for the Milestones list mirrored onto the bottom display when Swap screens is on. */
    data class MilestonesListInputs(
        val playtime: Map<String, com.overclocked.launcher.data.PlaytimeEntry>,
        val games: List<com.overclocked.launcher.data.GameEntry>,
        val beatenGameIds: Set<String>,
        val gameArtwork: Map<String, String>,
        val gameHeroArtwork: Map<String, String>,
        val gameLogoArtwork: Map<String, String>,
        val milestoneStates: List<Milestones.State>?,
        val capturesCount: Int?,
        val comebackGameIds: Set<String>,
        val gameFirstSeen: Map<String, Long>,
        val trackingStartMs: Long,
    )
    private val _milestonesList = MutableStateFlow<MilestonesListInputs?>(null)
    val milestonesList: StateFlow<MilestonesListInputs?> = _milestonesList.asStateFlow()
    fun setMilestonesList(inputs: MilestonesListInputs?) { _milestonesList.value = inputs }

    private val _msSort = MutableStateFlow<String?>(null)
    /** Shared Milestones sort (enum name) so the mirrored list follows the same sort. */
    val msSort: StateFlow<String?> = _msSort.asStateFlow()
    fun setMsSort(name: String?) { _msSort.value = name }
    private val _msFocusGameId = MutableStateFlow<String?>(null)
    /** Game focused or picked on the dual-screen Milestones list; the map follows it. */
    val msFocusGameId: StateFlow<String?> = _msFocusGameId.asStateFlow()
    fun setMsFocusGame(id: String?) { _msFocusGameId.value = id }
    private val _msFocusMilestoneId = MutableStateFlow<String?>(null)
    /** Milestone tile focused on the dual-screen Milestones list; highlighted on the map. */
    val msFocusMilestoneId: StateFlow<String?> = _msFocusMilestoneId.asStateFlow()
    fun setMsFocusMilestone(id: String?) { _msFocusMilestoneId.value = id }
    private val _msSummaryFocused = MutableStateFlow(false)
    /** True while the Milestones summary bar holds focus; the other screen shows the map. */
    val msSummaryFocused: StateFlow<Boolean> = _msSummaryFocused.asStateFlow()
    fun setMsSummaryFocused(on: Boolean) { _msSummaryFocused.value = on }

    /** Cover Flow dual-screen companion: compact game detail for the focused cover. */
    data class CoverFlowDetail(
        val game: com.overclocked.launcher.data.GameEntry,
        val emulatorLabel: String,
        val favorite: Boolean,
        val beaten: Boolean,
        val playtimeMinutes: Int,
        val lastPlayedEpochMs: Long,
        val heroArtPath: String?,
        val boxArtPath: String?,
        val metadata: com.overclocked.launcher.data.GameMetadata?,
        val playtimeEntry: com.overclocked.launcher.data.PlaytimeEntry?,
        val playlists: List<com.overclocked.launcher.data.Playlist>,
    )
    private val _coverFlowDetail = MutableStateFlow<CoverFlowDetail?>(null)
    val coverFlowDetail: StateFlow<CoverFlowDetail?> = _coverFlowDetail.asStateFlow()
    fun setCoverFlowDetail(detail: CoverFlowDetail?) { _coverFlowDetail.value = detail }
    @Volatile var coverFlowLaunch: ((String) -> Unit)? = null
    @Volatile var coverFlowFavorite: ((String) -> Unit)? = null
    @Volatile var coverFlowBeaten: ((String) -> Unit)? = null
    @Volatile var coverFlowPlaylist: ((String) -> Unit)? = null
    @Volatile var coverFlowEmulator: ((String) -> Unit)? = null
    @Volatile var coverFlowFetchMetadata: ((String) -> Unit)? = null
    @Volatile var coverFlowMenu: ((String) -> Unit)? = null

    private val _hover = MutableStateFlow<DualHero?>(null)
    /** Hover hero: the focused game while browsing Games, Home or Achievements. */
    val hover: StateFlow<DualHero?> = _hover.asStateFlow()
    private val _recent = MutableStateFlow<List<DualHero>>(emptyList())
    /** Games recently under focus, newest first (the Home shelf on the bottom screen). */
    val recent: StateFlow<List<DualHero>> = _recent.asStateFlow()
    fun hover(hero: DualHero) {
        if (_hover.value == hero) return
        _hover.value = hero
        _recent.value = (listOf(hero) + _recent.value.filter { it.id != hero.id }).take(12)
    }
    /** Clears the hover hero only if it is still [id] (or any, when null). */
    fun clearHover(id: String? = null) { if (id == null || _hover.value?.id == id) _hover.value = null }

    private val _gameCycling = MutableStateFlow(false)
    /**
     * True while a dual-screen game view (Achievements or Milestones) is open.
     * LB / RB then cycle games instead of switching tabs; cleared on B / exit.
     */
    val gameCycling: StateFlow<Boolean> = _gameCycling.asStateFlow()
    fun setGameCycling(on: Boolean) { _gameCycling.value = on }
    /** Step to the previous (-1) or next (+1) game; set by the open game view. */
    @Volatile var cycleGame: ((Int) -> Unit)? = null
    /** Routes an LB / RB press to the open game view. Returns true when consumed. */
    fun handleCycleKey(step: Int): Boolean {
        if (!_gameCycling.value) return false
        cycleGame?.invoke(step)
        return true
    }

    private val _focusBottom = MutableStateFlow(false)
    /** Which screen owns controller focus. The other screen mirrors the selection. */
    val focusBottom: StateFlow<Boolean> = _focusBottom.asStateFlow()
    fun setFocusBottom(on: Boolean) { _focusBottom.value = on }
    fun toggleFocus() { _focusBottom.value = !_focusBottom.value }

    /** Launches a game by id (set by the launcher host; quick-actions rail and Home shelf use it). */
    @Volatile var launchGame: ((String) -> Unit)? = null

    /**
     * Compact bottom Control Center paging. Set while that panel is on the
     * physical bottom screen; L1 / R1 call [compactControlPage] with -1 / +1.
     */
    var compactControlActive: Boolean
        get() = com.overclocked.launcher.controlcenter.OverlayDualBus.compactControlActive
        set(value) { com.overclocked.launcher.controlcenter.OverlayDualBus.compactControlActive = value }
    var compactControlPage: ((Int) -> Unit)?
        get() = com.overclocked.launcher.controlcenter.OverlayDualBus.compactControlPage
        set(value) { com.overclocked.launcher.controlcenter.OverlayDualBus.compactControlPage = value }
    var bottomControlKeys: ((android.view.KeyEvent) -> Boolean)?
        get() = com.overclocked.launcher.controlcenter.OverlayDualBus.bottomControlKeys
        set(value) { com.overclocked.launcher.controlcenter.OverlayDualBus.bottomControlKeys = value }
}
