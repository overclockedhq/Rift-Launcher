package com.overclocked.launcher.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.provider.DocumentsContract
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.compose.ui.graphics.asImageBitmap
import com.overclocked.launcher.clustertune.ClusterTune
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

val Context.launcherDataStore: DataStore<Preferences> by preferencesDataStore(name = "overclocked_launcher")

/** A launchable installed app, as shown in the drawer. */
data class InstalledApp(
    val packageName: String,
    val label: String,
    val category: AppCategory,
    /** The app's real icon, loaded via PackageManager (null if it could not be read). */
    val icon: androidx.compose.ui.graphics.ImageBitmap? = null,
    /** v0.3.3: auto-detected "is a game" (Play category GAME / isGame flag / Steam-PC front-ends). */
    val autoGame: Boolean = false
)

/** v0.3.4: package names of the Steam / PC front-ends the Steam folder can use. */
object PcFrontEnds {
    const val GAMENATIVE = "app.gamenative"
    val GAMEHUB = listOf("com.xiaoji.egggame", "gamehub.lite", "com.xiaoji.egggame.realme", "com.xiaoji.egggame.redmagic")
    const val WINLATOR = "com.winlator"
}

fun isPcFrontEnd(pkg: String): Boolean {
    val p = pkg.lowercase()
    return p == PcFrontEnds.GAMENATIVE || p in PcFrontEnds.GAMEHUB || p.startsWith(PcFrontEnds.WINLATOR) ||
        listOf("gamenative", "gamehub", "winlator", "droiddeck").any { it in p }
}

/** v0.3.3: effective Game-vs-App class of an app: the user's override wins, else auto-detection. */
fun InstalledApp.isGame(overrides: Map<String, Boolean>): Boolean = overrides[packageName] ?: autoGame

/**
 * v0.3.3: playtime that counts GAMES only. ROM entries ("game:") always
 * count; an Android app ("app:pkg") only counts while it is classified as a game.
 */
fun gamesOnlyPlaytime(
    playtime: Map<String, PlaytimeEntry>,
    apps: List<InstalledApp>,
    overrides: Map<String, Boolean>
): Map<String, PlaytimeEntry> {
    val gamePkgs = apps.filter { it.isGame(overrides) }.map { it.packageName }.toSet()
    return playtime.filterKeys { key ->
        !key.startsWith("app:") || key.removePrefix("app:").let { it in gamePkgs || overrides[it] == true }
    }
}

/** Drawer category filters. */
enum class AppCategory(val label: String) {
    ALL("All"),
    EMULATORS("Emulators"),
    GAMES("Game Apps"),
    MEDIA("Media"),
    TOOLS("Tools"),
    OTHER("Other")
}

/**
 * Where a new home widget lands, chosen in the add-widget picker's
 * placement preview: the new tile's grid cell plus the final cell of
 * every existing tile after the preview's live reflow pushed tiles
 * down to make room (widgets by id, pinned apps by package name).
 * Applied together on confirm; cancelling the picker writes nothing,
 * so the original layout is restored exactly.
 */
data class HomePlacement(
    val col: Int,
    val row: Int,
    val shiftedWidgets: Map<String, Pair<Int, Int>> = emptyMap(),
    val shiftedPinned: Map<String, Pair<Int, Int>> = emptyMap(),
    /**
     * Scroll right (continuous canvas): the page the ghost's left
     * edge sits in, derived from its global column. -1 = use the
     * widget's own page (Pages / Scroll down adds). When
     * [continuous] is set, [col] is the page-local column and the
     * shifted maps carry GLOBAL columns (page * 6 + local), so a
     * shifted tile may land on a neighbouring page.
     */
    val page: Int = -1,
    val continuous: Boolean = false
)

/**
 * Everything the launcher persists, backed by DataStore Preferences:
 * home style, pinned home-screen items, per-game emulator choice,
 * UI scale, accent color, user name, Showroom device, dock size/position,
 * linked ROM folders + scan results, and per-game drive modes.
 */
class LauncherRepository(private val context: Context) {

    companion object {
        /**
         * Default accent — Rift coral #E05A4E (Chris, Dec 19,
         * 2026: fresh installs default to coral). Only used
         * when no accent pref is stored; a saved accent always
         * wins (see [accentArgb]).
         */
        const val DEFAULT_ACCENT_ARGB: Int = 0xFFE05A4E.toInt()

        /**
         * Fresh-install Jump Back In seed height: 288dp = 3
         * grid rows, the Large footprint (hero + Also-recent
         * 2x2 rail) at the full 6-column width. Seed path
         * only — existing layouts keep their JBI size.
         */
        // Square-grid units (Note 16): 4 rows tall. The old Large
        // seed was 3 rows of 96dp (288dp); 4 square rows at the
        // reference cell (~86dp) keep the same physical height,
        // so the hero + 2x2 rail shows out of the box.
        const val JUMP_BACK_IN_SEED_HEIGHT_DP = 384f
        // Dec 16 settings redo: the floor drops from 0.8 (89% shown)
        // to 0.765 (85% shown) so the inline UI-size slider covers
        // the mockup's 85% stop and its 88% quick stop. Stored values
        // are all >= 0.8, so no existing setting moves.
        const val MIN_UI_SCALE = 0.765f
        const val MAX_UI_SCALE = 1.2f
        /**
         * Standard UI scale (v0.1.2): 90% is the default and the baseline
         * ("technically 100%") — the best fit for the screen. The slider
         * shows scale relative to this: 0.9 renders as 100%.
         */
        const val DEFAULT_UI_SCALE = 0.9f

        /** Focus-ring thickness bounds in dp (Dec 16 settings redo). */
        const val MIN_FOCUS_OUTLINE_THICKNESS = 1f
        const val MAX_FOCUS_OUTLINE_THICKNESS = 6f
        const val DEFAULT_FOCUS_OUTLINE_THICKNESS = 3f
    }

    private val json = Json { ignoreUnknownKeys = true }

    /** Wrong-typed or unreadable prefs must not crash launcher startup. */
    private fun <T> Preferences.safeGet(key: Preferences.Key<T>): T? =
        runCatching { this[key] }.getOrNull()

    private val homeStyleKey = stringPreferencesKey("home_style")
    private val pinnedItemsKey = stringPreferencesKey("pinned_items_json")
    private val homeWidgetsKey = stringPreferencesKey("home_widgets_json")
    // 0.5.5 home pages: layout mode + added pages (page 0 = original home).
    private val homeLayoutModeKey = stringPreferencesKey("home_layout_mode")
    private val homePagesKey = stringPreferencesKey("home_pages_json")
    private val emulatorChoicesKey = stringPreferencesKey("emulator_choices_json")
    private val uiScaleKey = floatPreferencesKey("ui_scale")
    private val accentArgbKey = intPreferencesKey("accent_color_argb")
    private val userNameKey = stringPreferencesKey("user_name")
    // Kept only so migrateRemoveDeviceVisual() can delete the
    // stored value; nothing reads the device pick any more.
    private val showroomDeviceKey = stringPreferencesKey("showroom_device")
    private val dockSizeKey = stringPreferencesKey("dock_size")
    private val dockPositionKey = stringPreferencesKey("dock_position")
    private val romFoldersKey = stringPreferencesKey("rom_folders_json")
    private val parentRomFolderKey = stringPreferencesKey("parent_rom_folder")
    private val parentMatchedSystemsKey = stringPreferencesKey("parent_matched_systems_json")
    private val gamesGridColumnsKey = intPreferencesKey("games_grid_columns")
    private val appCategoryOverridesKey = stringPreferencesKey("app_category_overrides_json")
    private val appGameOverridesKey = stringPreferencesKey("app_game_overrides_json")
    private val gamesWidgetStyleKey = stringPreferencesKey("games_widget_style")
    private val manualPcGamesKey = stringPreferencesKey("manual_pc_games_json")
    // v0.4.0: DroidDeck sync folder (SAF tree) and the games read from it.
    private val droidDeckFolderKey = stringPreferencesKey("droiddeck_folder_uri")
    private val importedPcGamesKey = stringPreferencesKey("imported_pc_games_json")
    private val scannedGamesKey = stringPreferencesKey("scanned_games_json")
    private val hiddenGamesKey = stringPreferencesKey("hidden_games_json")
    // v0.2.3, bug 48: favorites flag (mirror of the hidden-games pattern).
    private val favoriteGamesKey = stringPreferencesKey("favorite_games_json")
    private val favoriteAppsKey = stringPreferencesKey("favorite_apps_json")
    private val playtimeKey = stringPreferencesKey("playtime_json")
    private val activeSessionKey = stringPreferencesKey("active_play_session_json")
    private val resumeOptOutsKey = stringPreferencesKey("resume_opt_outs_json")
    private val enhancedAccessKey = booleanPreferencesKey("enhanced_access_enabled")
    private val homeBackgroundKey = stringPreferencesKey("home_background_json")
    /** B70: the lock-screen background override (null = lock follows home). */
    private val lockBackgroundKey = stringPreferencesKey("lock_background_override_json")
    private val gameDriveModesKey = stringPreferencesKey("game_drive_modes_json")
    /** v0.4.5 (wave 1): per-game fan mode (GameFanMode name), absent = follow global. */
    private val gameFanModesKey = stringPreferencesKey("game_fan_modes_json")
    /** v0.4.5 (wave 1): game ids manually marked as beaten. */
    private val beatenGamesKey = stringPreferencesKey("beaten_games_json")
    /** v0.4.5 (wave 1): user-created playlists. */
    private val playlistsKey = stringPreferencesKey("playlists_json")
    /** v0.4.5 (wave 1): game id → epoch ms the game was first seen in a scan (Recently Added). */
    private val gameFirstSeenKey = stringPreferencesKey("game_first_seen_json")
    /** 0.6.0 milestones: local-day play ledger (epoch-day → DayLedger). */
    private val dayLedgerKey = stringPreferencesKey("milestone_day_ledger_json")
    /** 0.6.0 milestones: persisted session-event milestone ids. */
    private val milestoneEventsKey = stringPreferencesKey("milestone_event_flags_json")
    /** 0.6.0 milestones: game ids that earned Comeback Kid. */
    private val comebackGamesKey = stringPreferencesKey("milestone_comeback_games_json")
    /** 0.6.0 milestones: season indexes played in (0 winter … 3 autumn). */
    private val milestoneSeasonsKey = stringPreferencesKey("milestone_seasons_json")
    /** 0.6.0 milestones: cumulative Night Owl / Early Bird window minutes. */
    private val milestoneWindowMinutesKey = stringPreferencesKey("milestone_window_minutes_json")
    /** 0.6.0 milestones: game ids with user-picked custom art (Cover Artist). */
    private val customArtGamesKey = stringPreferencesKey("custom_art_games_json")
    /** 0.6.0 milestones: when milestone tracking started (Backlog Breaker clock floor). */
    private val milestoneTrackingStartKey = longPreferencesKey("milestone_tracking_start_ms")
    private val statsStripVisibleKey = booleanPreferencesKey("stats_strip_visible")
    private val fullScreenKey = booleanPreferencesKey("full_screen")
    private val hiddenStatsKey = stringPreferencesKey("hidden_stats_json")
    private val statSizesKey = stringPreferencesKey("stat_sizes_json")
    private val statOrderKey = stringPreferencesKey("stat_order_json")
    private val driveModeCompactKey = booleanPreferencesKey("drive_mode_compact")
    private val driveModeVisibleKey = booleanPreferencesKey("drive_mode_visible")
    private val drawerLayoutKey = stringPreferencesKey("drawer_layout")
    private val controllerTypeKey = stringPreferencesKey("controller_type")
    private val driveModeSizeKey = stringPreferencesKey("drive_mode_size_json")
    private val consoleDefaultEmulatorsKey = stringPreferencesKey("console_default_emulators_json")
    private val consoleDriveModesKey = stringPreferencesKey("console_drive_modes_json")
    private val batterySamplesKey = stringPreferencesKey("battery_samples_json")
    private val finishedSessionsKey = stringPreferencesKey("finished_play_sessions_json")
    private val allGamesLibraryViewKey = stringPreferencesKey("all_games_library_view")
    // v0.1.5 keys.
    private val dockAutoHideKey = stringPreferencesKey("dock_auto_hide")
    // v0.1.6 keys.
    private val dockOpacityKey = floatPreferencesKey("dock_opacity")
    private val tileOpacityKey = floatPreferencesKey("tile_opacity")
    private val solidTilesKey = booleanPreferencesKey("solid_tiles")
    private val clock24HourKey = booleanPreferencesKey("clock_24_hour")
    private val reduceEffectsKey = booleanPreferencesKey("reduce_effects")
    private val showControllerHintsKey = booleanPreferencesKey("show_controller_hints")
    private val steamGridDbApiKey = stringPreferencesKey("steamgriddb_api_key")
    // v0.4.3: Steam friends (the user's own SteamID64) and the
    // Discord app's client ID (OAuth2 linking for the Social SDK).
    // v0.4.5/B48: the Web API key is gone — the token login
    // (SteamAuth) holds the session encrypted instead.
    private val steamId64Key = stringPreferencesKey("steam_id64")
    private val steamDisplayNameKey = stringPreferencesKey("steam_display_name")
    private val discordClientIdKey = stringPreferencesKey("discord_client_id")
    private val gameArtworkKey = stringPreferencesKey("game_artwork_json")
    private val appArtworkKey = stringPreferencesKey("app_artwork_json")
    private val appHeroArtworkKey = stringPreferencesKey("app_hero_artwork_json")
    private val appLogoArtworkKey = stringPreferencesKey("app_logo_artwork_json")
    private val appHomeLookKey = stringPreferencesKey("app_home_look_json")
    private val consoleArtworkKey = stringPreferencesKey("console_artwork_json")
    // v0.2.3, bug 41: Hero / Logo slots (Icon stays gameArtwork/consoleArtwork).
    private val gameHeroArtworkKey = stringPreferencesKey("game_hero_artwork_json")
    private val gameLogoArtworkKey = stringPreferencesKey("game_logo_artwork_json")
    private val gameIconArtworkKey = stringPreferencesKey("game_icon_artwork_json")
    private val gameSpineArtworkKey = stringPreferencesKey("game_spine_artwork_json")
    private val scrapeTypesOffKey = stringPreferencesKey("scrape_artwork_types_off_json")
    /** v0.4.0 (31): how each pinned home game is shown: COVER, HERO or LOGO. Home only. */
    private val gameHomeLookKey = stringPreferencesKey("game_home_look_json")
    private val consoleHeroArtworkKey = stringPreferencesKey("console_hero_artwork_json")
    private val consoleLogoArtworkKey = stringPreferencesKey("console_logo_artwork_json")
    private val quickSettingsTogglesKey = stringPreferencesKey("quick_settings_toggles_json")
    private val heroSizeKey = stringPreferencesKey("hero_size_json")
    private val heroBelowWidgetsKey = booleanPreferencesKey("hero_below_widgets")
    private val essentialClockSizeKey = stringPreferencesKey("essential_clock_size_json")
    private val essentialClockBelowTilesKey = booleanPreferencesKey("essential_clock_below_tiles")
    private val keepScreenOnKey = booleanPreferencesKey("keep_screen_on")
    // v0.1.6 keys.
    private val setupCompletedKey = booleanPreferencesKey("setup_completed")
    private val steamGridDbKeyValidKey = stringPreferencesKey("steamgriddb_key_valid")
    private val batteryTileMigratedKey = booleanPreferencesKey("battery_tile_migrated")
    private val driveModeWidgetMigratedKey = booleanPreferencesKey("drive_mode_widget_migrated_031")
    private val scrapeRegionKey = stringPreferencesKey("scrape_region")
    private val scrapePlatformsKey = stringPreferencesKey("scrape_platforms_json")
    private val gameMetadataKey = stringPreferencesKey("game_metadata_json")
    private val parentUnlinkedSystemsKey = stringPreferencesKey("parent_unlinked_systems_json")
    private val parentMatchedFoldersKey = stringPreferencesKey("parent_matched_folders_json")
    // v0.1.8 keys.
    private val focusOutlineArgbKey = intPreferencesKey("focus_outline_argb")
    private val focusOutlineStyleKey = stringPreferencesKey("focus_outline_style")
    // Dec 16 settings redo: focus-ring thickness in dp (1..6, default 3).
    private val focusOutlineThicknessKey = floatPreferencesKey("focus_outline_thickness")
    private val dataFolderUriKey = stringPreferencesKey("data_folder_uri")
    private val languageCodeKey = stringPreferencesKey("language_code")
    private val gameArtworkFitKey = stringPreferencesKey("game_artwork_fit_json")
    private val consoleArtworkFitKey = stringPreferencesKey("console_artwork_fit_json")
    private val driveModeAtTopKey = booleanPreferencesKey("drive_mode_at_top")
    // v0.1.9 keys.
    private val consoleLabelPositionKey = stringPreferencesKey("console_label_position")
    private val showGameCountsKey = booleanPreferencesKey("show_game_counts")
    private val consoleGamesArtSizeKey = stringPreferencesKey("console_games_art_size")
    private val statGridColsKey = stringPreferencesKey("stat_grid_cols_json")
    private val freePlacementMigratedKey = booleanPreferencesKey("free_placement_migrated")
    // v0.2.0: the 15-box grid is replaced by the standard 6-column
    // Android grid — see migrateStandardGrid(). The old grid15 flag
    // is retired with it.
    private val standardGridMigratedKey = booleanPreferencesKey("standard_grid_migrated")
    // 0.5.9 system PR (Note 16): the 6-column / 96dp-row grid
    // becomes 12 columns of true square cells — see
    // migrateSquareGrid(). Versioned so the mapping runs once.
    private val squareGridMigratedKey = booleanPreferencesKey("square_grid_migrated_v1")
    // v0.1.12: home styles become widgets — see
    // migrateHomeStylesToWidgets().
    private val homeStyleWidgetsMigratedKey = booleanPreferencesKey("home_style_widgets_migrated")
    // Device widget removal: stored DEVICE_VISUAL widgets are
    // dropped and their grid gap closed — see
    // migrateRemoveDeviceVisual().
    private val deviceVisualRemovedMigratedKey = booleanPreferencesKey("device_visual_removed_migrated")
    // Plain Battery widget removal (Dec 19, 2026): stored
    // STAT/battery widgets become BATTERY_FORECAST in place —
    // see migrateRemoveBatteryStatWidget().
    private val batteryStatRemovedMigratedKey = booleanPreferencesKey("battery_stat_removed_migrated")
    private val consoleTileSpansKey = stringPreferencesKey("console_tile_spans_json")
    private val consoleGamesLayoutKey = stringPreferencesKey("console_games_layout")
    private val libraryViewModeKey = stringPreferencesKey("library_view_mode")
    // B72 (Wave 2): the six metadata sources' optional logins/keys,
    // one JSON blob (see MetadataCredentials). All optional — the
    // aggregator skips any source whose fields are blank.
    private val metadataCredentialsKey = stringPreferencesKey("metadata_credentials_json")
    // v0.1.13: custom lock screen — off by default (a bad build must
    // never lock the user out of their own device). The widgets are
    // the same [HomeWidget] model as the home screen, ordered by
    // position; the lock screen renders them in a plain vertical
    // list, ignoring grid position/size.
    private val lockScreenEnabledKey = booleanPreferencesKey("lock_screen_enabled")
    // 0.5.7: toasts over other apps (system overlay). On by
    // default (Chris, Dec 14: headline feature — opt out, not in);
    // the grant it needs is the same "Display over other apps"
    // the lock screen and Control Center overlay already use.
    private val toastOverlayEnabledKey = booleanPreferencesKey("toast_overlay_enabled")
    private val lockScreenWidgetsKey = stringPreferencesKey("lock_screen_widgets_json")
    private val lockScreenPrivacyKey = booleanPreferencesKey("lock_screen_privacy")
    // v0.2.0, item 8: how the battery shows in the status bar.
    private val batteryDisplayKey = stringPreferencesKey("battery_display")
    // v0.2.0, item 9: whether the dock shows labels under its icons,
    // independent of the dock size.
    private val dockShowLabelsKey = booleanPreferencesKey("dock_show_labels")
    // v0.4.2: in-app update checking (GitHub releases, once a day).
    private val autoUpdateCheckKey = booleanPreferencesKey("auto_update_check")
    private val updateLastCheckedAtKey = longPreferencesKey("update_last_checked_at")
    private val updateLastSeenTagKey = stringPreferencesKey("update_last_seen_tag")
    private val updateLastSeenAssetUpdatedAtKey = stringPreferencesKey("update_last_seen_asset_updated_at")
    private val updateLastSeenVersionCodeKey = intPreferencesKey("update_last_seen_version_code")
    // 0.5.2: full-screen update prompt nag control ("Later" snooze).
    private val updatePromptDismissedVersionCodeKey = intPreferencesKey("update_prompt_dismissed_version_code")
    private val updatePromptSnoozedUntilKey = longPreferencesKey("update_prompt_snoozed_until")
    // 0.5.7: GitHub budget-era update cache (ETag, last good
    // release asset + notes, tag-first prompt dismissal).
    private val updateLastEtagKey = stringPreferencesKey("update_last_etag")
    private val updateCachedApkUrlKey = stringPreferencesKey("update_cached_apk_url")
    private val updateCachedApkNameKey = stringPreferencesKey("update_cached_apk_name")
    private val updateCachedApkSizeKey = longPreferencesKey("update_cached_apk_size")
    private val updateCachedNotesBodyKey = stringPreferencesKey("update_cached_notes_body")
    private val updateCachedPublishedAtKey = stringPreferencesKey("update_cached_published_at")
    private val updatePromptDismissedTagKey = stringPreferencesKey("update_prompt_dismissed_tag")
    private val notificationPermissionAskedKey = booleanPreferencesKey("notification_permission_asked")
    private val riftFolderPromptShownKey = booleanPreferencesKey("rift_folder_prompt_shown")
    // 0.6.0: one-time Nexus invite after updating. Fresh installs
    // that finish the setup wizard mark this shown so the popup
    // never appears for them.
    private val nexusOnboardingShownKey = booleanPreferencesKey("nexus_onboarding_shown")

    /**
     * v0.1.4 size migration: tile sizes used to be stepped S / M / L
     * strings; they are now continuous [TileSize] objects. Old JSON
     * still decodes — through the legacy shapes, mapped per tile kind
     * — so upgrading never drops the user's pinned items or widgets.
     * The next save of the list writes the new format.
     */
    private fun decodePinnedItems(raw: String?): List<PinnedItem> {
        if (raw == null) return emptyList()
        runCatching { json.decodeFromString<List<PinnedItem>>(raw) }.getOrNull()
            ?.let { return it }
        return runCatching { json.decodeFromString<List<PinnedItemLegacy>>(raw) }.getOrNull()
            ?.map { legacy ->
                PinnedItem(legacy.packageName, legacy.label, legacy.position, legacy.size.toPinnedSize())
            } ?: emptyList()
    }

    private fun decodeHomeWidgets(raw: String?): List<HomeWidget> =
        decodeHomeWidgetsJson(raw, json)

    private fun decodeStatSizes(raw: String?): Map<String, TileSize> {
        if (raw == null) return emptyMap()
        runCatching { json.decodeFromString<Map<String, TileSize>>(raw) }.getOrNull()
            ?.let { return it }
        return runCatching { json.decodeFromString<Map<String, String>>(raw) }.getOrNull()
            ?.mapNotNull { (key, sizeName) ->
                runCatching { LegacyTileSize.valueOf(sizeName) }.getOrNull()
                    ?.let { key to it.toStatSize() }
            }?.toMap() ?: emptyMap()
    }

    val homeStyle: Flow<HomeStyle> = context.launcherDataStore.data.map { prefs ->
        prefs[homeStyleKey]?.let { runCatching { HomeStyle.valueOf(it) }.getOrNull() }
            ?: HomeStyle.SHOWROOM
    }

    val pinnedItems: Flow<List<PinnedItem>> = context.launcherDataStore.data.map { prefs ->
        decodePinnedItems(prefs[pinnedItemsKey])
    }

    /** User-added home-screen widgets / pins (v0.1.2): clock, photo, game, app. */
    val homeWidgets: Flow<List<HomeWidget>> = context.launcherDataStore.data.map { prefs ->
        decodeHomeWidgets(prefs[homeWidgetsKey])
    }

    /** 0.5.5: home layout mode. Absent = SCROLL_DOWN (today's home). */
    val homeLayoutMode: Flow<HomeLayoutMode> = context.launcherDataStore.data.map { prefs ->
        prefs[homeLayoutModeKey]?.let { runCatching { HomeLayoutMode.valueOf(it) }.getOrNull() }
            ?: HomeLayoutMode.SCROLL_DOWN
    }

    /**
     * 0.5.5: home pages. Absent/corrupt = just the original Home page,
     * so an existing layout migrates intact as page 0.
     */
    val homePages: Flow<List<HomePage>> = context.launcherDataStore.data.map { prefs ->
        val stored = prefs[homePagesKey]?.let { raw ->
            runCatching { json.decodeFromString<List<HomePage>>(raw) }.getOrNull()
        }.orEmpty()
        if (stored.isEmpty()) listOf(HomePage("home", "Home", HomePageKind.HOME)) else stored
    }

    suspend fun setHomeLayoutMode(mode: HomeLayoutMode) {
        context.launcherDataStore.edit { it[homeLayoutModeKey] = mode.name }
    }

    /** Append a page to the right; returns its index. */
    suspend fun addHomePage(kind: HomePageKind): Int {
        val pages = homePages.first().toMutableList()
        val name = when (kind) {
            HomePageKind.ACHIEVEMENTS -> "Achievements"
            HomePageKind.WIDGETS -> "Widgets"
            else -> "Page ${pages.size + 1}"
        }
        pages += HomePage("page-${System.currentTimeMillis()}", name, kind)
        context.launcherDataStore.edit { it[homePagesKey] = json.encodeToString(pages) }
        return pages.lastIndex
    }

    /**
     * Delete an added page (never page 0): its tiles go with it and
     * later pages shift one step left, tiles included.
     */
    suspend fun deleteHomePage(index: Int) {
        if (index <= 0) return
        val pages = homePages.first().toMutableList()
        if (index >= pages.size) return
        pages.removeAt(index)
        setHomeWidgets(
            homeWidgets.first()
                .filterNot { it.page == index }
                .map { if (it.page > index) it.copy(page = it.page - 1) else it }
        )
        setPinnedItems(
            pinnedItems.first()
                .filterNot { it.page == index }
                .map { if (it.page > index) it.copy(page = it.page - 1) else it }
        )
        context.launcherDataStore.edit { it[homePagesKey] = json.encodeToString(pages) }
    }

    /** Bulk-add template tiles (cells/page already set by the caller). */
    suspend fun addHomeWidgets(widgets: List<HomeWidget>) {
        if (widgets.isEmpty()) return
        val current = homeWidgets.first().toMutableList()
        widgets.forEach { widget ->
            if (current.none { it.id == widget.id }) {
                current += widget.copy(position = current.size)
            }
        }
        setHomeWidgets(current)
    }

    val emulatorChoices: Flow<Map<String, String>> = context.launcherDataStore.data.map { prefs ->
        prefs[emulatorChoicesKey]?.let {
            runCatching { json.decodeFromString<Map<String, String>>(it) }.getOrNull()
        } ?: emptyMap()
    }

    /** Global UI scale, 0.8–1.2 (0.9 = 100% standard, v0.1.2). */
    val uiScale: Flow<Float> = context.launcherDataStore.data.map { prefs ->
        (prefs[uiScaleKey] ?: DEFAULT_UI_SCALE).coerceIn(MIN_UI_SCALE, MAX_UI_SCALE)
    }

    /** Accent color as an ARGB int. */
    val accentArgb: Flow<Int> = context.launcherDataStore.data.map { prefs ->
        prefs[accentArgbKey] ?: DEFAULT_ACCENT_ARGB
    }

    /** Accent color as set by the user, or null when never chosen (the
     * metrics overlay falls back to coral #E05C5C instead of the pink
     * code default — v0.4.2). */
    val accentArgbOrNull: Flow<Int?> = context.launcherDataStore.data.map { prefs ->
        prefs[accentArgbKey]
    }

    /** The user's profile name for the home-screen greeting ("Hello, [name]"). */
    val userName: Flow<String> = context.launcherDataStore.data.map { prefs ->
        prefs[userNameKey] ?: ""
    }

    /** Bottom dock size — Standard is the default (v0.1.2). */
    val dockSize: Flow<DockSize> = context.launcherDataStore.data.map { prefs ->
        prefs[dockSizeKey]?.let { runCatching { DockSize.valueOf(it) }.getOrNull() }
            ?: DockSize.STANDARD
    }

    /** Bottom dock horizontal position — Left is the default (v0.1.2, was Center). */
    val dockPosition: Flow<DockPosition> = context.launcherDataStore.data.map { prefs ->
        prefs[dockPositionKey]?.let { runCatching { DockPosition.valueOf(it) }.getOrNull() }
            ?: DockPosition.LEFT
    }

    /** How the battery shows in the status bar (v0.2.0, item 8). */
    val batteryDisplay: Flow<BatteryDisplayMode> = context.launcherDataStore.data.map { prefs ->
        prefs[batteryDisplayKey]?.let { runCatching { BatteryDisplayMode.valueOf(it) }.getOrNull() }
            ?: BatteryDisplayMode.ICON_AND_PERCENT
    }

    /** Whether the dock shows labels under its icons (v0.2.0, item 9). */
    val dockShowLabels: Flow<Boolean> = context.launcherDataStore.data.map { prefs ->
        prefs[dockShowLabelsKey] ?: true
    }

    /**
     * Linked ROM folders (v0.1.6): system name → the SAF tree URI
     * strings for that system, in link order. A platform can draw
     * games from MORE than one folder — e.g. some GameCube ROMs on
     * internal storage and the rest on the SD card — and a folder can
     * live anywhere the system folder picker can reach (internal,
     * SD card, external SSD), not only inside the parent ROM folder.
     * PC is never here — PC games launch through DroidDeck, not ROM
     * folders. Parent-matched folders also live in this map (see
     * [syncParentFolderMatches]); [parentMatchedSystems] says which
     * entries the parent contributed.
     *
     * Stored shape is system → list. Old installs stored system →
     * one URI string; that decodes into a single-item list, so
     * upgrading never drops a linked folder.
     */
    val romFolders: Flow<Map<String, List<String>>> =
        context.launcherDataStore.data.map { prefs ->
            prefs[romFoldersKey]?.let { raw ->
                runCatching { json.decodeFromString<Map<String, List<String>>>(raw) }.getOrNull()
                    ?: runCatching { json.decodeFromString<Map<String, String>>(raw) }.getOrNull()
                        ?.mapValues { (_, uri) -> listOf(uri) }
            } ?: emptyMap()
        }

    /**
     * One big parent ROM folder (v0.1.2): a single folder with a subfolder
     * per system. Its subfolders are matched to systems by name and their
     * folders land in [romFolders] (see [syncParentFolderMatches]).
     * Null when no parent folder is linked.
     */
    val parentRomFolder: Flow<String?> = context.launcherDataStore.data.map { prefs ->
        prefs[parentRomFolderKey]
    }

    /** Systems whose folder came from the parent folder (so a rescan can keep them in sync). */
    val parentMatchedSystems: Flow<Set<String>> = context.launcherDataStore.data.map { prefs ->
        prefs[parentMatchedSystemsKey]?.let {
            runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
        }?.toSet() ?: emptySet()
    }

    /** Games-tab grid columns, 3–8 (default 7). */
    val gamesGridColumns: Flow<Int> = context.launcherDataStore.data.map { prefs ->
        (prefs[gamesGridColumnsKey] ?: 7).coerceIn(3, 8)
    }

    /**
     * Manual per-app category overrides (v0.1.2): package name → category.
     * Auto-categorization is the default; an override wins until cleared.
     */
    val appCategoryOverrides: Flow<Map<String, AppCategory>> =
        context.launcherDataStore.data.map { prefs ->
            prefs[appCategoryOverridesKey]?.let {
                runCatching { json.decodeFromString<Map<String, String>>(it) }.getOrNull()
            }?.mapNotNull { (pkg, catName) ->
                runCatching { AppCategory.valueOf(catName) }.getOrNull()
                    ?.let { pkg to it }
            }?.toMap() ?: emptyMap()
        }

    /** Last scan results, so the library survives restarts without rescanning. */
    val scannedGames: Flow<List<GameEntry>> = context.launcherDataStore.data.map { prefs ->
        prefs[scannedGamesKey]?.let {
            runCatching { json.decodeFromString<List<GameEntry>>(it) }.getOrNull()
        } ?: emptyList()
    }

    /** Game ids the user hid from the library (long-press → Hide). Hidden games can be unhidden. */
    val hiddenGameIds: Flow<Set<String>> = context.launcherDataStore.data.map { prefs ->
        prefs[hiddenGamesKey]?.let {
            runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
        }?.toSet() ?: emptySet()
    }

    /**
     * Accumulated playtime per game/app (v0.1.2): target key
     * (`"game:<id>"` / `"app:<package>"`) → totals. Shown in the Games
     * tab, the game launch sheet, and the playtime home widget.
     */
    val playtime: Flow<Map<String, PlaytimeEntry>> = context.launcherDataStore.data.map { prefs ->
        prefs[playtimeKey]?.let {
            runCatching { json.decodeFromString<Map<String, PlaytimeEntry>>(it) }.getOrNull()
        } ?: emptyMap()
    }

    /** Rift Resume: the in-progress play session as a flow (null = none). */
    val activeSession: Flow<PlaySession?> = context.launcherDataStore.data.map { prefs ->
        prefs[activeSessionKey]?.let {
            runCatching { json.decodeFromString<PlaySession>(it) }.getOrNull()
        }
    }

    /**
     * Rift Resume: per-emulator resume opt-outs ("pkg|gameClass"),
     * learned from cold-start detections where the task was alive
     * but the frontend came forward instead of the game.
     */
    val resumeOptOuts: Flow<Set<String>> = context.launcherDataStore.data.map { prefs ->
        prefs[resumeOptOutsKey]?.let {
            runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
        }?.toSet() ?: emptySet()
    }

    suspend fun addResumeOptOut(key: String) {
        val current = resumeOptOuts.first() + key
        context.launcherDataStore.edit { it[resumeOptOutsKey] = json.encodeToString(current.toList()) }
    }

    /**
     * Rift Resume Tier 1: enhanced device access consent
     * (Settings → System → Device access). Default OFF; only
     * set after the consent dialog. Gates the root-helper
     * task-level resume; Tier 2 runs regardless.
     */
    val enhancedAccessEnabled: Flow<Boolean> = context.launcherDataStore.data.map { prefs ->
        prefs[enhancedAccessKey] ?: false
    }

    suspend fun setEnhancedAccessEnabled(enabled: Boolean) {
        context.launcherDataStore.edit { it[enhancedAccessKey] = enabled }
    }

    /** v0.3.3: per-app Game-vs-App override (package to isGame). Absent means auto-detect. */
    val appGameOverrides: Flow<Map<String, Boolean>> = context.launcherDataStore.data.map { prefs ->
        prefs[appGameOverridesKey]?.let {
            runCatching { json.decodeFromString<Map<String, Boolean>>(it) }.getOrNull()
        } ?: emptyMap()
    }

    suspend fun setAppGameOverride(packageName: String, isGame: Boolean?) {
        val current = appGameOverrides.first().toMutableMap()
        if (isGame == null) current.remove(packageName) else current[packageName] = isGame
        context.launcherDataStore.edit { it[appGameOverridesKey] = json.encodeToString(current) }
    }

    /** v0.3.4: PC games the user added by hand to the Steam / PC folder. */
    val manualPcGames: Flow<List<ManualPcGame>> = context.launcherDataStore.data.map { prefs ->
        prefs[manualPcGamesKey]?.let {
            runCatching { json.decodeFromString<List<ManualPcGame>>(it) }.getOrNull()
        } ?: emptyList()
    }

    suspend fun addManualPcGame(title: String, steamAppId: String?) {
        val current = manualPcGames.first().toMutableList()
        current += ManualPcGame(
            id = "PC:m:" + java.util.UUID.randomUUID().toString().take(8),
            title = title.trim(),
            steamAppId = steamAppId?.trim()?.takeIf { it.isNotEmpty() }
        )
        context.launcherDataStore.edit { it[manualPcGamesKey] = json.encodeToString(current) }
    }

    suspend fun removeManualPcGame(id: String) {
        val current = manualPcGames.first().filterNot { it.id == id }
        context.launcherDataStore.edit { it[manualPcGamesKey] = json.encodeToString(current) }
    }

    /** v0.4.0: the DroidDeck sync folder picked in Settings (SAF tree URI), or null. */
    val droidDeckFolder: Flow<String?> = context.launcherDataStore.data.map { it[droidDeckFolderKey] }

    suspend fun setDroidDeckFolder(uri: String?) {
        context.launcherDataStore.edit {
            if (uri == null) { it.remove(droidDeckFolderKey); it.remove(importedPcGamesKey) } else it[droidDeckFolderKey] = uri
        }
    }

    /** v0.4.0: games last read from the DroidDeck folder (kept so the library shows them before a rescan). */
    val importedPcGames: Flow<List<ImportedPcGame>> = context.launcherDataStore.data.map { prefs ->
        prefs[importedPcGamesKey]?.let {
            runCatching { json.decodeFromString<List<ImportedPcGame>>(it) }.getOrNull()
        } ?: emptyList()
    }

    /**
     * v0.4.0: read DroidDeck's *.steam (and .epic / .gog / ...) files from the
     * picked folder and its images/ subfolder. Saves and returns the list.
     * Returns null (and keeps the old list) when the folder can't be read, e.g.
     * the permission was revoked, so a failed scan never empties the library.
     */
    suspend fun scanDroidDeckFolder(): List<ImportedPcGame>? = withContext(Dispatchers.IO) {
        val tree = droidDeckFolder.first() ?: return@withContext null
        val result = runCatching {
            val treeUri = Uri.parse(tree)
            data class Doc(val id: String, val name: String, val mime: String)
            fun list(parentId: String): List<Doc> {
                val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
                val out = ArrayList<Doc>()
                context.contentResolver.query(
                    children,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE
                    ), null, null, null
                )?.use { c ->
                    while (c.moveToNext()) out += Doc(c.getString(0) ?: continue, c.getString(1) ?: "", c.getString(2) ?: "")
                } ?: error("folder not readable")
                return out
            }
            val rootId = DocumentsContract.getTreeDocumentId(treeUri)
            val top = list(rootId)
            val images = HashMap<String, String>()
            top.firstOrNull { it.mime == DocumentsContract.Document.MIME_TYPE_DIR && it.name.equals("images", true) }?.let { dir ->
                runCatching { list(dir.id) }.getOrDefault(emptyList()).forEach { d ->
                    val ext = d.name.substringAfterLast('.', "").lowercase()
                    if (ext in SteamImport.IMAGE_EXTENSIONS) {
                        images[d.name.substringBeforeLast('.').lowercase()] =
                            DocumentsContract.buildDocumentUriUsingTree(treeUri, d.id).toString()
                    }
                }
            }
            top.filter { it.mime != DocumentsContract.Document.MIME_TYPE_DIR && SteamImport.isGameFile(it.name) }
                .mapNotNull { d ->
                    val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, d.id)
                    val text = runCatching {
                        context.contentResolver.openInputStream(uri)?.use { s -> String(s.readBytes().take(4096).toByteArray()) }
                    }.getOrNull() ?: return@mapNotNull null
                    SteamImport.parse(d.name, text)?.let { g -> g.copy(imageUri = SteamImport.matchImage(g, images)) }
                }
                .sortedBy { it.title.lowercase() }
        }.getOrNull() ?: return@withContext null
        context.launcherDataStore.edit { it[importedPcGamesKey] = json.encodeToString(result) }
        result
    }

    /**
     * v0.3.4: Steam / PC games published as launcher shortcuts by the PC
     * front-ends (GameNative, GameHub, Winlator, DroidDeck). As the default
     * home app the launcher may read every app's pinned and dynamic
     * shortcuts (LauncherApps). GameNative and GameHub create a pinned
     * shortcut per game ("Add to home screen"), which [PinShortcutActivity]
     * accepts. Empty when the launcher is not the default home app.
     */
    fun shortcutPcGames(): List<GameEntry> = runCatching {
        val la = context.getSystemService(android.content.pm.LauncherApps::class.java)
        if (!la.hasShortcutHostPermission()) return emptyList()
        val q = android.content.pm.LauncherApps.ShortcutQuery().setQueryFlags(
            android.content.pm.LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED or
                android.content.pm.LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC
        )
        (la.getShortcuts(q, android.os.Process.myUserHandle()) ?: emptyList())
            .filter { isPcFrontEnd(it.`package`) }
            .distinctBy { it.`package` + "/" + it.id }
            .map { sc ->
                GameEntry(
                    id = "PC:sc:${sc.`package`}/${sc.id}",
                    title = (sc.shortLabel ?: sc.longLabel ?: sc.id).toString(),
                    system = GameSystem.PC,
                    emulatorOptions = listOf(GameSystem.PC.defaultEmulator) + GameSystem.PC.alternates,
                    launchSpec = "shortcut:${sc.`package`}/${sc.id}"
                )
            }
            .sortedBy { it.title.lowercase() }
    }.getOrDefault(emptyList())

    /** Start a pinned / dynamic front-end shortcut. */
    fun startShortcut(pkg: String, id: String): Boolean = runCatching {
        val la = context.getSystemService(android.content.pm.LauncherApps::class.java)
        la.startShortcut(pkg, id, null, null, android.os.Process.myUserHandle()); true
    }.getOrDefault(false)

    /** v0.3.3: how the home Games widget shows your library (default: box art carousel). */
    val gamesWidgetStyle: Flow<GamesWidgetStyle> = context.launcherDataStore.data.map { prefs ->
        prefs[gamesWidgetStyleKey]?.let { runCatching { GamesWidgetStyle.valueOf(it) }.getOrNull() }
            ?: GamesWidgetStyle.BOX_ART
    }

    suspend fun setGamesWidgetStyle(style: GamesWidgetStyle) {
        context.launcherDataStore.edit { it[gamesWidgetStyleKey] = style.name }
    }

    /** Home background (v0.1.2): a built-in color or a custom image. */
    val homeBackground: Flow<HomeBackground> = context.launcherDataStore.data.map { prefs ->
        prefs[homeBackgroundKey]?.let {
            runCatching { json.decodeFromString<HomeBackground>(it) }.getOrNull()
        }?.migrateStock() ?: HomeBackground()
    }

    /** 0.5.0: asset://bao_backgrounds/<id>.gif (and Late Train) read back as stock://<id>. */
    private fun HomeBackground.migrateStock(): HomeBackground =
        gifUri?.let { uri -> StockWallpapers.normalize(uri).takeIf { it != uri }?.let { copy(gifUri = it) } } ?: this

    /**
     * Lock-screen background override (B70): the background the
     * lock screen shows when it differs from home. Null means the
     * lock screen follows the home background (the pre-B70 behavior
     * — the lock screen always rendered [homeBackground]).
     */
    val lockBackgroundOverride: Flow<HomeBackground?> =
        context.launcherDataStore.data.map { prefs ->
            prefs[lockBackgroundKey]?.let {
                runCatching { json.decodeFromString<HomeBackground>(it) }.getOrNull()
            }?.migrateStock()
        }

    /** Resolved lock-screen background: the override, or home. */
    val lockBackground: Flow<HomeBackground> =
        combine(homeBackground, lockBackgroundOverride) { home, override -> override ?: home }

    /** Save (or clear, when null) the lock-screen background override. */
    suspend fun setLockBackgroundOverride(background: HomeBackground?) {
        context.launcherDataStore.edit {
            if (background == null) it.remove(lockBackgroundKey)
            else it[lockBackgroundKey] = json.encodeToString(background)
        }
    }

    /** Per-game drive mode: game id → DriveMode name. Absent = follow the global mode. */
    val gameDriveModes: Flow<Map<String, ClusterTune.DriveMode>> =
        context.launcherDataStore.data.map { prefs ->
            prefs[gameDriveModesKey]?.let {
                runCatching { json.decodeFromString<Map<String, String>>(it) }.getOrNull()
            }?.mapNotNull { (gameId, modeName) ->
                runCatching { ClusterTune.DriveMode.valueOf(modeName) }.getOrNull()
                    ?.let { gameId to it }
            }?.toMap() ?: emptyMap()
        }

    /**
     * Stats strip visibility (v0.1.3): the battery / storage / games
     * strip is a standard element on all three home styles, shown by
     * default. Long-pressing it on the home screen removes it; it comes
     * back from the add-widgets picker. Persisted, so a removal survives
     * restarts.
     */
    val statsStripVisible: Flow<Boolean> = context.launcherDataStore.data.map { prefs ->
        prefs[statsStripVisibleKey] ?: true
    }

    /**
     * Full-screen home (v0.1.3): when on, the status bar is hidden on
     * the home screen so it takes up more of the space. Other screens
     * keep the status bar. Off by default.
     */
    val fullScreen: Flow<Boolean> = context.launcherDataStore.data.map { prefs ->
        prefs[fullScreenKey] ?: false
    }

    suspend fun setStatsStripVisible(visible: Boolean) {
        context.launcherDataStore.edit { it[statsStripVisibleKey] = visible }
    }

    suspend fun setFullScreen(enabled: Boolean) {
        context.launcherDataStore.edit { it[fullScreenKey] = enabled }
    }

    // ---- v0.1.5 settings ----

    /** Dock auto-hide (v0.1.5): OFF keeps the dock always visible. */
    val dockAutoHide: Flow<DockAutoHide> = context.launcherDataStore.data.map { prefs ->
        prefs[dockAutoHideKey]?.let { runCatching { DockAutoHide.valueOf(it) }.getOrNull() }
            ?: DockAutoHide.OFF
    }

    suspend fun setDockAutoHide(value: DockAutoHide) {
        context.launcherDataStore.edit { it[dockAutoHideKey] = value.name }
    }

    /** Dock transparency (v0.1.6): 1.0 is fully solid, 0.25 the most see-through. */
    val dockOpacity: Flow<Float> = context.launcherDataStore.data.map { prefs ->
        (prefs[dockOpacityKey] ?: 1f).coerceIn(0.25f, 1f)
    }

    suspend fun setDockOpacity(value: Float) {
        context.launcherDataStore.edit { it[dockOpacityKey] = value.coerceIn(0.25f, 1f) }
    }

    /**
     * Tile transparency (v0.1.7, item 9): 1.0 is fully solid, 0.0 fully
     * see-through — the whole range, unlike the dock's 0.25 floor.
     * Applies ONLY to tile backgrounds (home / Games-tab tiles); it is
     * never read by a screen, sheet, dialog or the dock.
     */
    val tileOpacity: Flow<Float> = context.launcherDataStore.data.map { prefs ->
        (prefs[tileOpacityKey] ?: 1f).coerceIn(0f, 1f)
    }

    suspend fun setTileOpacity(value: Float) {
        context.launcherDataStore.edit { it[tileOpacityKey] = value.coerceIn(0f, 1f) }
    }

    /**
     * Solid tiles: when on, tiles render fully opaque (alpha 1.0)
     * and the tile-transparency slider is ignored (its value is
     * kept, so turning this off restores the previous look).
     * Default off — the slider governs, as before.
     */
    val solidTiles: Flow<Boolean> = context.launcherDataStore.data.map { prefs -> prefs[solidTilesKey] ?: false }

    suspend fun setSolidTiles(enabled: Boolean) {
        context.launcherDataStore.edit { it[solidTilesKey] = enabled }
    }

    /** 12-hour clock by default; 24-hour is a Settings toggle (v0.1.5). */
    /** Build 37: solid tiles and no auto-moving rows, for smoother frames on busy screens. */
    val reduceEffects: Flow<Boolean> = context.launcherDataStore.data.map { prefs -> prefs[reduceEffectsKey] ?: false }

    suspend fun setReduceEffects(enabled: Boolean) {
        context.launcherDataStore.edit { it[reduceEffectsKey] = enabled }
    }

    val showControllerHints: Flow<Boolean> = context.launcherDataStore.data.map { prefs -> prefs[showControllerHintsKey] ?: true }

    suspend fun setShowControllerHints(enabled: Boolean) {
        context.launcherDataStore.edit { it[showControllerHintsKey] = enabled }
    }

    // ---- v0.4.2: in-app update checking ----

    /** Stored state of the update checker (DataStore). */
    val updatePrefs: Flow<AppUpdate.UpdatePrefs> = context.launcherDataStore.data.map { prefs ->
        AppUpdate.UpdatePrefs(
            autoCheckEnabled = prefs[autoUpdateCheckKey] ?: true,
            lastCheckedAt = prefs[updateLastCheckedAtKey] ?: 0L,
            lastSeenTag = prefs[updateLastSeenTagKey],
            lastSeenAssetUpdatedAt = prefs[updateLastSeenAssetUpdatedAtKey],
            lastSeenVersionCode = prefs[updateLastSeenVersionCodeKey],
            promptDismissedVersionCode = prefs[updatePromptDismissedVersionCodeKey],
            promptSnoozedUntil = prefs[updatePromptSnoozedUntilKey] ?: 0L,
            lastEtag = prefs[updateLastEtagKey],
            cachedApkUrl = prefs[updateCachedApkUrlKey],
            cachedApkName = prefs[updateCachedApkNameKey],
            cachedApkSize = prefs[updateCachedApkSizeKey] ?: 0L,
            cachedNotesBody = prefs[updateCachedNotesBodyKey],
            cachedPublishedAt = prefs[updateCachedPublishedAtKey],
            promptDismissedTag = prefs[updatePromptDismissedTagKey]
        )
    }

    /**
     * UI state for the Settings Updates section: the stored prefs plus
     * whether the APK for the latest seen build is already cached.
     */
    val updateState: Flow<AppUpdate.UpdateState> = updatePrefs.map { prefs ->
        AppUpdate.UpdateState(
            autoCheckEnabled = prefs.autoCheckEnabled,
            lastCheckedAt = prefs.lastCheckedAt,
            latestTag = prefs.lastSeenTag,
            latestVersionCode = prefs.lastSeenVersionCode,
            apkCached = prefs.lastSeenTag
                ?.let { AppUpdate.cachedApkLocation(context, it) != null } ?: false
        )
    }.flowOn(kotlinx.coroutines.Dispatchers.IO)

    /** True once the POST_NOTIFICATIONS prompt has been shown (asked only once). */
    val notificationPermissionAsked: Flow<Boolean> = context.launcherDataStore.data.map { prefs ->
        prefs[notificationPermissionAskedKey] ?: false
    }

    suspend fun setAutoUpdateCheck(enabled: Boolean) {
        context.launcherDataStore.edit { it[autoUpdateCheckKey] = enabled }
    }

    /** 0.5.0: true once the one-time "Rift Launcher folder" prompt was shown (setup or post-update). */
    val riftFolderPromptShown: Flow<Boolean> = context.launcherDataStore.data.map { prefs ->
        prefs[riftFolderPromptShownKey] ?: false
    }

    suspend fun setRiftFolderPromptShown() {
        context.launcherDataStore.edit { it[riftFolderPromptShownKey] = true }
    }

    /** True once the one-time Nexus invite has been shown or skipped via first-run setup. */
    val nexusOnboardingShown: Flow<Boolean> = context.launcherDataStore.data.map { prefs ->
        prefs[nexusOnboardingShownKey] ?: false
    }

    suspend fun setNexusOnboardingShown() {
        context.launcherDataStore.edit { it[nexusOnboardingShownKey] = true }
    }

    suspend fun setNotificationPermissionAsked() {
        context.launcherDataStore.edit { it[notificationPermissionAskedKey] = true }
    }

    /**
     * Records one update check. Null tag / asset time / versionCode mean
     * "nothing verified yet" — the keys are removed, not stored as null.
     */
    suspend fun recordUpdateCheck(tag: String?, assetUpdatedAt: String?, versionCode: Int?, checkedAt: Long) {
        context.launcherDataStore.edit { prefs ->
            prefs[updateLastCheckedAtKey] = checkedAt
            if (tag != null) prefs[updateLastSeenTagKey] = tag else prefs.remove(updateLastSeenTagKey)
            if (assetUpdatedAt != null) prefs[updateLastSeenAssetUpdatedAtKey] = assetUpdatedAt
            else prefs.remove(updateLastSeenAssetUpdatedAtKey)
            if (versionCode != null) prefs[updateLastSeenVersionCodeKey] = versionCode
            else prefs.remove(updateLastSeenVersionCodeKey)
        }
    }

    /**
     * 0.5.7: caches the last good release answer — ETag for
     * conditional checks, the APK asset for 304/rate-limited
     * checks, and the notes body for the prompt's what's-new.
     * A null [etag] or [notesBody] leaves the stored value alone
     * (the web fallback has neither), except that a changed APK
     * URL with no fresh notes clears the stale notes.
     */
    suspend fun recordUpdateReleaseCache(
        etag: String?,
        apkUrl: String,
        apkName: String,
        apkSize: Long,
        notesBody: String?,
        publishedAt: String? = null,
    ) {
        context.launcherDataStore.edit { prefs ->
            if (etag != null) prefs[updateLastEtagKey] = etag
            val urlChanged = prefs[updateCachedApkUrlKey] != apkUrl
            prefs[updateCachedApkUrlKey] = apkUrl
            prefs[updateCachedApkNameKey] = apkName
            prefs[updateCachedApkSizeKey] = apkSize
            if (notesBody != null) prefs[updateCachedNotesBodyKey] = notesBody
            else if (urlChanged) prefs.remove(updateCachedNotesBodyKey)
            if (publishedAt != null) prefs[updateCachedPublishedAtKey] = publishedAt
            else if (urlChanged) prefs.remove(updateCachedPublishedAtKey)
        }
    }

    /**
     * Records a "Later" dismissal of the full-screen update
     * prompt — the prompt stays away for [tag] until
     * [snoozedUntil] (24h), and a newer tag pops immediately.
     * Tag-first since 0.5.7; [versionCode] is stored when known
     * for continuity with pre-0.5.7 records.
     */
    suspend fun recordUpdatePromptDismissal(tag: String, versionCode: Int?, snoozedUntil: Long) {
        context.launcherDataStore.edit { prefs ->
            prefs[updatePromptDismissedTagKey] = tag
            if (versionCode != null) prefs[updatePromptDismissedVersionCodeKey] = versionCode
            else prefs.remove(updatePromptDismissedVersionCodeKey)
            prefs[updatePromptSnoozedUntilKey] = snoozedUntil
        }
    }

    val clock24Hour: Flow<Boolean> = context.launcherDataStore.data.map { prefs ->
        prefs[clock24HourKey] ?: false
    }

    suspend fun setClock24Hour(enabled: Boolean) {
        context.launcherDataStore.edit { it[clock24HourKey] = enabled }
    }

    /**
     * Custom lock screen (v0.1.13): off by default. The overlay never
     * replaces the system keyguard — it only shows over it and
     * dismisses back into it — so this can never lock the user out;
     * turning it off stops the service and restores the stock lock
     * screen immediately.
     */
    val lockScreenEnabled: Flow<Boolean> = context.launcherDataStore.data.map { prefs ->
        prefs.safeGet(lockScreenEnabledKey) ?: false
    }

    suspend fun setLockScreenEnabled(enabled: Boolean) {
        context.launcherDataStore.edit { it[lockScreenEnabledKey] = enabled }
    }

    /**
     * 0.5.7: signature toasts draw over other apps (games,
     * browsers, video) through the shared overlay service while
     * Rift is in the background. On by default (Chris, Dec 14:
     * headline feature, opt-out); it needs "Display over other
     * apps" — the same grant the lock screen and metrics overlay
     * use, so most users already hold it. Without the grant the
     * toggle still reads On but nothing prompts: toasts keep
     * today's in-Rift-only behavior until the user grants it
     * (Settings → Controls pill row, or tapping On). A stored
     * false — the user turned it off — always wins over the
     * default.
     */
    val toastOverlayEnabled: Flow<Boolean> = context.launcherDataStore.data.map { prefs ->
        prefs[toastOverlayEnabledKey] ?: true
    }

    suspend fun setToastOverlayEnabled(enabled: Boolean) {
        context.launcherDataStore.edit { it[toastOverlayEnabledKey] = enabled }
    }

    /** Widgets the user chose for the lock screen (v0.1.13): same model as home widgets, in display order. Empty = clock + date only. */
    val lockScreenWidgets: Flow<List<HomeWidget>> = context.launcherDataStore.data.map { prefs ->
        decodeHomeWidgets(prefs.safeGet(lockScreenWidgetsKey)).sortedBy { it.position }
    }

    suspend fun setLockScreenWidgets(items: List<HomeWidget>) {
        val ordered = items.mapIndexed { index, widget -> widget.copy(position = index) }
        context.launcherDataStore.edit { it[lockScreenWidgetsKey] = json.encodeToString(ordered) }
    }

    /** Hide notification titles, Nexus details, and personal widgets while locked. */
    val lockScreenPrivacy: Flow<Boolean> = context.launcherDataStore.data.map { prefs ->
        prefs.safeGet(lockScreenPrivacyKey) ?: false
    }

    suspend fun setLockScreenPrivacy(enabled: Boolean) {
        context.launcherDataStore.edit { it[lockScreenPrivacyKey] = enabled }
    }

    /**
     * SteamGridDB API key (v0.1.5): stored in DataStore, never logged
     * and never hardcoded. Empty = no key set; scraping prompts for
     * the key instead of failing silently.
     */
    val steamGridDbKey: Flow<String> = context.launcherDataStore.data.map { prefs ->
        prefs[steamGridDbApiKey] ?: ""
    }

    suspend fun setSteamGridDbKey(key: String) {
        context.launcherDataStore.edit { it[steamGridDbApiKey] = key.trim() }
    }

    /**
     * The user's own SteamID64 (v0.4.3, social panel): a 17-digit id
     * from the QR sign-in (the token's JWT). Stored trimmed; empty =
     * not signed in.
     */
    val steamId64Flow: Flow<String> = context.launcherDataStore.data.map { prefs ->
        prefs[steamId64Key] ?: ""
    }

    suspend fun setSteamId64(id: String) {
        context.launcherDataStore.edit { it[steamId64Key] = id.trim() }
    }

    /**
     * The user's Steam persona name (v0.4.5): cached from
     * GetUserSummaries whenever the friends list loads (or right
     * after QR sign-in). Shown in Settings instead of the raw
     * SteamID64 — the id itself is never displayed. Empty = unknown yet.
     */
    val steamDisplayNameFlow: Flow<String> = context.launcherDataStore.data.map { prefs ->
        prefs[steamDisplayNameKey] ?: ""
    }

    suspend fun setSteamDisplayName(name: String) {
        context.launcherDataStore.edit { it[steamDisplayNameKey] = name.trim() }
    }

    /**
     * Discord app client ID (v0.4.3, social panel): set once Chris
     * creates the Discord app in the Developer Portal (see
     * DISCORD_SETUP_0.4.3.md). Empty = the Discord app does not exist
     * yet, so the Discord tab shows the setup steps instead of a
     * link button. Never a secret — the client ID is public by
     * design; the client secret must never be stored in the app.
     */
    val discordClientIdFlow: Flow<String> = context.launcherDataStore.data.map { prefs ->
        prefs[discordClientIdKey] ?: ""
    }

    suspend fun setDiscordClientId(id: String) {
        context.launcherDataStore.edit { it[discordClientIdKey] = id.trim() }
    }

    /**
     * Whether the first-run permissions setup has been completed
     * (v0.1.6). False on a fresh install — the setup flow shows on
     * first launch. Skipping it is fine: the launcher works without
     * every grant, and the flow is re-openable from Settings as
     * "Permissions & setup".
     */
    val setupCompleted: Flow<Boolean> = context.launcherDataStore.data.map { prefs ->
        prefs[setupCompletedKey] ?: false
    }

    suspend fun setSetupCompleted(completed: Boolean) {
        context.launcherDataStore.edit { it[setupCompletedKey] = completed }
    }

    /**
     * Last live SteamGridDB key check (v0.1.6): true = the key was
     * verified working against SteamGridDB, false = it was rejected
     * (401/403), null = never tested (or cleared with the key).
     * Persisted so Settings can show the verified checkmark without
     * re-testing on every open; re-validated whenever the key value
     * changes. A network error never writes here — an unreachable
     * API says nothing about the key.
     */
    val steamGridDbKeyValid: Flow<Boolean?> = context.launcherDataStore.data.map { prefs ->
        when (prefs[steamGridDbKeyValidKey]) {
            "true" -> true
            "false" -> false
            else -> null
        }
    }

    suspend fun setSteamGridDbKeyValid(valid: Boolean?) {
        context.launcherDataStore.edit {
            if (valid == null) it.remove(steamGridDbKeyValidKey)
            else it[steamGridDbKeyValidKey] = valid.toString()
        }
    }

    /**
     * Scrape region (v0.1.6): which artwork language SteamGridDB
     * should prefer — US, EU, JP, or ROK (Korea). See
     * [SteamGridDb.ArtworkRegion].
     */
    val scrapeRegion: Flow<SteamGridDb.ArtworkRegion> =
        context.launcherDataStore.data.map { prefs ->
            val raw = prefs[scrapeRegionKey]
            SteamGridDb.ArtworkRegion.entries.firstOrNull { it.name == raw }
                ?: SteamGridDb.ArtworkRegion.US
        }

    suspend fun setScrapeRegion(region: SteamGridDb.ArtworkRegion) {
        context.launcherDataStore.edit { it[scrapeRegionKey] = region.name }
    }

    /**
     * Scrape platform selection (v0.1.6): the systems "Scrape all"
     * covers on the artwork screen. Empty = all platforms. Only
     * systems with linked folders/games are offered as choices; the
     * stored set is filtered to those on read so a stale entry (an
     * unlinked system) never blocks a scrape.
     */
    val scrapePlatforms: Flow<Set<String>> = context.launcherDataStore.data.map { prefs ->
        prefs[scrapePlatformsKey]?.let {
            runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
        }?.toSet() ?: emptySet()
    }

    suspend fun setScrapePlatforms(systems: Set<String>) {
        context.launcherDataStore.edit {
            it[scrapePlatformsKey] = json.encodeToString(systems.toList())
        }
    }

    /**
     * Scraped / custom artwork per game (v0.1.5): game id → local file
     * path of the cached grid image (SteamGridDB scrape) or an SAF
     * document URI string (manual pick). Read by game rows, the Now
     * Playing hero, and pinned game tiles.
     */
    val gameArtwork: Flow<Map<String, String>> = context.launcherDataStore.data.map { prefs ->
        prefs[gameArtworkKey]?.let {
            runCatching { json.decodeFromString<Map<String, String>>(it) }.getOrNull()
        } ?: emptyMap()
    }

    /** Build 35: custom icon art per Android app (package name -> cached SteamGridDB image path). */
    val appArtwork: Flow<Map<String, String>> = context.launcherDataStore.data.map { prefs ->
        prefs[appArtworkKey]?.let {
            runCatching { json.decodeFromString<Map<String, String>>(it) }.getOrNull()
        } ?: emptyMap()
    }

    suspend fun setAppArtwork(packageName: String, artworkPath: String?) {
        val current = appArtwork.first().toMutableMap()
        if (artworkPath == null) current.remove(packageName) else current[packageName] = artworkPath
        context.launcherDataStore.edit { it[appArtworkKey] = json.encodeToString(current) }
    }

    /** Build 36: hero and logo art, and the home look (cover, hero or logo), per app package. Icon slot = [appArtwork] (the cover). */
    val appHeroArtwork: Flow<Map<String, String>> get() = slotMap(appHeroArtworkKey)
    val appLogoArtwork: Flow<Map<String, String>> get() = slotMap(appLogoArtworkKey)
    val appHomeLook: Flow<Map<String, String>> get() = slotMap(appHomeLookKey)

    suspend fun setAppArtworkSlot(packageName: String, slot: ArtworkSlot, artworkPath: String?) {
        when (slot) {
            ArtworkSlot.ICON -> setAppArtwork(packageName, artworkPath)
            ArtworkSlot.HERO -> setSlotEntry(appHeroArtworkKey, appHeroArtwork, packageName, artworkPath)
            ArtworkSlot.LOGO -> setSlotEntry(appLogoArtworkKey, appLogoArtwork, packageName, artworkPath)
            ArtworkSlot.BOX, ArtworkSlot.SPINE -> Unit // apps have no box art or spine (their picture is the Icon slot)
        }
    }

    suspend fun setAppHomeLook(packageName: String, look: GameHomeLook) =
        setSlotEntry(appHomeLookKey, appHomeLook, packageName, look.takeIf { it != GameHomeLook.AUTO }?.name)

    suspend fun setGameArtwork(gameId: String, artworkPath: String?) {
        val current = gameArtwork.first().toMutableMap()
        if (artworkPath == null) current.remove(gameId) else current[gameId] = artworkPath
        context.launcherDataStore.edit { it[gameArtworkKey] = json.encodeToString(current) }
    }

    /**
     * Artwork per console (v0.1.5): system name → SAF document URI
     * string (custom image pick) or a local cached file path
     * (SteamGridDB scrape). Console tiles show it when set.
     */
    val consoleArtwork: Flow<Map<String, String>> = context.launcherDataStore.data.map { prefs ->
        prefs[consoleArtworkKey]?.let {
            runCatching { json.decodeFromString<Map<String, String>>(it) }.getOrNull()
        } ?: emptyMap()
    }

    suspend fun setConsoleArtwork(system: GameSystem, artworkPath: String?) {
        val current = consoleArtwork.first().toMutableMap()
        if (artworkPath == null) current.remove(system.name) else current[system.name] = artworkPath
        context.launcherDataStore.edit { it[consoleArtworkKey] = json.encodeToString(current) }
    }

    // v0.2.3, bug 41: three separate artwork slots. The existing
    // gameArtwork / setGameArtwork (and console equivalents) ARE the Icon
    // slot by definition, so every saved icon keeps working unchanged.
    private fun slotMap(key: androidx.datastore.preferences.core.Preferences.Key<String>): Flow<Map<String, String>> =
        context.launcherDataStore.data.map { prefs ->
            prefs[key]?.let {
                runCatching { json.decodeFromString<Map<String, String>>(it) }.getOrNull()
            } ?: emptyMap()
        }
    val gameHeroArtwork: Flow<Map<String, String>> = slotMap(gameHeroArtworkKey)
    val gameLogoArtwork: Flow<Map<String, String>> = slotMap(gameLogoArtworkKey)
    /** B76: a game's own icon (separate from its box art). */
    val gameIconArtwork: Flow<Map<String, String>> = slotMap(gameIconArtworkKey)
    /** B76: a game's chosen spine for Cover Flow (picked in Browse artwork). */
    val gameSpineArtwork: Flow<Map<String, String>> = slotMap(gameSpineArtworkKey)

    /**
     * B76: which artwork types the bulk scraper skips ("BOX", "HERO", "LOGO", "SPINE").
     * Stored as the OFF set, so a saved selection from before keeps working and
     * the new types (Box art, Spines) are on by default.
     */
    val scrapeTypesOff: Flow<Set<String>> = context.launcherDataStore.data.map { prefs ->
        prefs[scrapeTypesOffKey]?.let {
            runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
        }?.toSet() ?: emptySet()
    }
    suspend fun setScrapeTypesOff(off: Set<String>) {
        context.launcherDataStore.edit { it[scrapeTypesOffKey] = json.encodeToString(off.toList()) }
    }
    val gameHomeLook: Flow<Map<String, String>> = slotMap(gameHomeLookKey)
    suspend fun setGameHomeLook(gameId: String, look: GameHomeLook) =
        setSlotEntry(gameHomeLookKey, gameHomeLook, gameId, look.takeIf { it != GameHomeLook.AUTO }?.name)
    val consoleHeroArtwork: Flow<Map<String, String>> = slotMap(consoleHeroArtworkKey)
    val consoleLogoArtwork: Flow<Map<String, String>> = slotMap(consoleLogoArtworkKey)

    private suspend fun setSlotEntry(
        key: androidx.datastore.preferences.core.Preferences.Key<String>,
        flow: Flow<Map<String, String>>,
        id: String,
        path: String?
    ) {
        val current = flow.first().toMutableMap()
        if (path == null) current.remove(id) else current[id] = path
        context.launcherDataStore.edit { it[key] = json.encodeToString(current) }
    }

    suspend fun setGameArtworkSlot(gameId: String, slot: ArtworkSlot, artworkPath: String?) {
        when (slot) {
            // B76: BOX is the cover (grid + Cover Flow). ICON is its own slot and never touches it.
            ArtworkSlot.BOX -> setGameArtwork(gameId, artworkPath)
            ArtworkSlot.ICON -> setSlotEntry(gameIconArtworkKey, gameIconArtwork, gameId, artworkPath)
            ArtworkSlot.SPINE -> setSlotEntry(gameSpineArtworkKey, gameSpineArtwork, gameId, artworkPath)
            ArtworkSlot.HERO -> setSlotEntry(gameHeroArtworkKey, gameHeroArtwork, gameId, artworkPath)
            ArtworkSlot.LOGO -> setSlotEntry(gameLogoArtworkKey, gameLogoArtwork, gameId, artworkPath)
        }
    }

    suspend fun setConsoleArtworkSlot(system: GameSystem, slot: ArtworkSlot, artworkPath: String?) {
        when (slot) {
            ArtworkSlot.ICON -> setConsoleArtwork(system, artworkPath)
            ArtworkSlot.HERO -> setSlotEntry(consoleHeroArtworkKey, consoleHeroArtwork, system.name, artworkPath)
            ArtworkSlot.LOGO -> setSlotEntry(consoleLogoArtworkKey, consoleLogoArtwork, system.name, artworkPath)
            ArtworkSlot.BOX, ArtworkSlot.SPINE -> Unit // consoles use the Icon slot
        }
    }

    /**
     * Focus outline (v0.1.8, item 2): the outline color is null when
     * the user hasn't picked one — then the accent color is used — and
     * the style defaults to a full outline.
     */
    val focusOutlineArgb: Flow<Int?> = context.launcherDataStore.data.map { prefs ->
        prefs[focusOutlineArgbKey]
    }
    val focusOutlineStyle: Flow<FocusOutlineStyle> = context.launcherDataStore.data.map { prefs ->
        prefs[focusOutlineStyleKey]?.let { runCatching { FocusOutlineStyle.valueOf(it) }.getOrNull() }
            ?: FocusOutlineStyle.FULL
    }

    /** Null when the user has never picked a focus outline, so Glass can default to corners. */
    val focusOutlineStyleChoice: Flow<FocusOutlineStyle?> = context.launcherDataStore.data.map { prefs ->
        prefs[focusOutlineStyleKey]?.let { runCatching { FocusOutlineStyle.valueOf(it) }.getOrNull() }
    }

    /** Null clears the custom color — the outline follows the accent again. */
    suspend fun setFocusOutlineArgb(argb: Int?) {
        context.launcherDataStore.edit {
            if (argb == null) it.remove(focusOutlineArgbKey) else it[focusOutlineArgbKey] = argb
        }
    }

    suspend fun setFocusOutlineStyle(style: FocusOutlineStyle) {
        context.launcherDataStore.edit { it[focusOutlineStyleKey] = style.name }
    }

    /** Focus-ring thickness in dp (Dec 16 settings redo): 1..6, default 3. */
    val focusOutlineThickness: Flow<Float> = context.launcherDataStore.data.map { prefs ->
        (prefs[focusOutlineThicknessKey] ?: DEFAULT_FOCUS_OUTLINE_THICKNESS)
            .coerceIn(MIN_FOCUS_OUTLINE_THICKNESS, MAX_FOCUS_OUTLINE_THICKNESS)
    }

    suspend fun setFocusOutlineThickness(thickness: Float) {
        context.launcherDataStore.edit {
            it[focusOutlineThicknessKey] =
                thickness.coerceIn(MIN_FOCUS_OUTLINE_THICKNESS, MAX_FOCUS_OUTLINE_THICKNESS)
        }
    }

    /**
     * Launcher data folder (v0.1.8, item 8): the SAF tree URI the user
     * picked for launcher files (scraped artwork lives in an
     * `artwork` subfolder inside it). Null = the legacy internal
     * location (filesDir/artwork/) — which is also what every existing
     * install already uses, so nothing already scraped moves or breaks.
     */
    val dataFolderUri: Flow<String?> = context.launcherDataStore.data.map { prefs ->
        prefs[dataFolderUriKey]
    }

    suspend fun setDataFolderUri(uriString: String?) {
        context.launcherDataStore.edit {
            if (uriString == null) it.remove(dataFolderUriKey) else it[dataFolderUriKey] = uriString
        }
    }

    /** App language (v0.1.8, item 9): "en" — the only language shipped so far. */
    val languageCode: Flow<String> = context.launcherDataStore.data.map { prefs ->
        prefs[languageCodeKey] ?: AppLanguages.ENGLISH
    }

    suspend fun setLanguageCode(code: String) {
        context.launcherDataStore.edit { it[languageCodeKey] = code }
    }

    /**
     * Per-tile artwork fit (v0.1.8, item 12b): game id → fit, system
     * name → fit. Absent = [ArtworkFit.DEFAULT] (fill, no zoom).
     */
    val gameArtworkFit: Flow<Map<String, ArtworkFit>> = context.launcherDataStore.data.map { prefs ->
        prefs[gameArtworkFitKey]?.let {
            runCatching { json.decodeFromString<Map<String, ArtworkFit>>(it) }.getOrNull()
        } ?: emptyMap()
    }

    suspend fun setGameArtworkFit(gameId: String, fit: ArtworkFit) {
        val current = gameArtworkFit.first().toMutableMap()
        current[gameId] = fit
        context.launcherDataStore.edit { it[gameArtworkFitKey] = json.encodeToString(current) }
    }

    val consoleArtworkFit: Flow<Map<String, ArtworkFit>> = context.launcherDataStore.data.map { prefs ->
        prefs[consoleArtworkFitKey]?.let {
            runCatching { json.decodeFromString<Map<String, ArtworkFit>>(it) }.getOrNull()
        } ?: emptyMap()
    }

    suspend fun setConsoleArtworkFit(system: GameSystem, fit: ArtworkFit) {
        val current = consoleArtworkFit.first().toMutableMap()
        current[system.name] = fit
        context.launcherDataStore.edit { it[consoleArtworkFitKey] = json.encodeToString(current) }
    }

    /**
     * Drive-mode card position (v0.1.8, item 13): false = the usual
     * spot at the bottom of the home screen; true = dragged up top,
     * right under the stats strip.
     */
    val driveModeAtTop: Flow<Boolean> = context.launcherDataStore.data.map { prefs ->
        prefs[driveModeAtTopKey] ?: false
    }

    suspend fun setDriveModeAtTop(atTop: Boolean) {
        context.launcherDataStore.edit { it[driveModeAtTopKey] = atTop }
    }

    /**
     * Point a hero widget at a different game (v0.1.8, item 12a).
     * Phase 6: dual-source widgets retarget through
     * [retargetWithSourceSwap] — a Y-sheet source change whose
     * source is already placed on the page swaps sources with
     * that placement instead of creating a duplicate.
     */
    suspend fun retargetHomeWidget(widgetId: String, target: String, label: String) {
        setHomeWidgets(
            retargetWithSourceSwap(homeWidgets.first(), widgetId, target, label)
        )
    }

    /**
     * Quick-settings toggles the user wants in the panel (v0.1.5), in
     * the user's own order (v0.1.8, item 16 — the R2 panel lets them
     * drag toggles around and add/remove them). The stored JSON was
     * already a list, so an upgrade keeps the old selection and its
     * order; unknown ids are dropped.
     */
    val quickSettingsToggles: Flow<List<String>> = context.launcherDataStore.data.map { prefs ->
        prefs[quickSettingsTogglesKey]?.let {
            runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
        }?.filter { it in QuickSettingsToggleDefaults.ALL }
            ?.takeIf { it.isNotEmpty() }
            ?: QuickSettingsToggleDefaults.ALL.toList()
    }

    suspend fun setQuickSettingsToggles(toggles: List<String>) {
        context.launcherDataStore.edit {
            it[quickSettingsTogglesKey] = json.encodeToString(toggles)
        }
    }

    /** Now Playing hero size (v0.1.5): corner-drag resize, persisted. */
    val heroSize: Flow<TileSize> = context.launcherDataStore.data.map { prefs ->
        prefs[heroSizeKey]?.let {
            runCatching { json.decodeFromString<TileSize>(it) }.getOrNull()
        } ?: TileSize(1f, 160f)
    }

    suspend fun setHeroSize(size: TileSize) {
        // v0.1.11: sizes are stored box-quantized (whole boxes only).
        context.launcherDataStore.edit { it[heroSizeKey] = json.encodeToString(size.boxQuantized()) }
    }

    /** Hero position (v0.1.5): false = above the widgets, true = below them. */
    val heroBelowWidgets: Flow<Boolean> = context.launcherDataStore.data.map { prefs ->
        prefs[heroBelowWidgetsKey] ?: false
    }

    suspend fun setHeroBelowWidgets(below: Boolean) {
        context.launcherDataStore.edit { it[heroBelowWidgetsKey] = below }
    }

    /** Essential clock size (v0.1.5): corner-drag resize, persisted. */
    val essentialClockSize: Flow<TileSize> = context.launcherDataStore.data.map { prefs ->
        prefs[essentialClockSizeKey]?.let {
            runCatching { json.decodeFromString<TileSize>(it) }.getOrNull()
        } ?: TileSize(1f, 120f)
    }

    suspend fun setEssentialClockSize(size: TileSize) {
        context.launcherDataStore.edit { it[essentialClockSizeKey] = json.encodeToString(size.boxQuantized()) }
    }

    /** Essential clock position (v0.1.5): false = above the tiles, true = below them. */
    val essentialClockBelowTiles: Flow<Boolean> = context.launcherDataStore.data.map { prefs ->
        prefs[essentialClockBelowTilesKey] ?: false
    }

    suspend fun setEssentialClockBelowTiles(below: Boolean) {
        context.launcherDataStore.edit { it[essentialClockBelowTilesKey] = below }
    }

    /** Keep-screen-on toggle state for the quick-settings panel (v0.1.5). */
    val keepScreenOn: Flow<Boolean> = context.launcherDataStore.data.map { prefs ->
        prefs[keepScreenOnKey] ?: false
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.launcherDataStore.edit { it[keepScreenOnKey] = enabled }
    }

    /**
     * Individually hidden stats (v0.1.3, item 6): each stats-strip item
     * — "battery", "storage", "games" — can be removed on its own from
     * the home screen. The strip itself stays visible until all three
     * are hidden; the add-widgets picker brings them all back.
     */
    val hiddenStats: Flow<Set<String>> = context.launcherDataStore.data.map { prefs ->
        prefs[hiddenStatsKey]?.let {
            runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
        }?.toSet() ?: emptySet()
    }

    /** Per-stat size (v0.1.4): stat key → continuous [TileSize], default M-equivalent. */
    val statSizes: Flow<Map<String, TileSize>> = context.launcherDataStore.data.map { prefs ->
        decodeStatSizes(prefs[statSizesKey])
    }

    /** Stats-strip order (v0.1.3): the stat keys in display order.
     *
     * v0.1.6: the battery stat is NOT in the default order any more —
     * the strip defaults to storage + games, and battery lives in the
     * top bar next to the clock instead (see GreetingHeader). The
     * strip's battery readout is home chrome and stays available
     * here; the plain Battery *widget* was removed Dec 19, 2026
     * (Battery Forecast is the only battery widget — see
     * [migrateRemoveBatteryStatWidget]).
     * Any non-empty subset of the three keys is valid; anything else
     * falls back to the default.
     */
    val statOrder: Flow<List<String>> = context.launcherDataStore.data.map { prefs ->
        prefs[statOrderKey]?.let {
            runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
        }?.filter { it in listOf("battery", "storage", "games") }
            ?.takeIf { it.isNotEmpty() } ?: listOf("storage", "games")
    }

    /**
     * Drive-mode card compact mode (v0.1.4): just the four mode chips.
     * Compact is the default now — the card hugs its four options
     * instead of carrying a tall status block. The full card (status
     * text, install / open actions) is one toggle away in edit mode.
     *
     * v0.1.5: the default flips back to EXPANDED — the tile is labeled
     * "Performance ClusterTune" and shows the active mode and status.
     * Long-press still shrinks it to modes-only.
     */
    val driveModeCompact: Flow<Boolean> = context.launcherDataStore.data.map { prefs ->
        prefs[driveModeCompactKey] ?: false
    }

    /** Drive-mode card visibility (v0.1.3): removable like any home item. */
    val driveModeVisible: Flow<Boolean> = context.launcherDataStore.data.map { prefs ->
        prefs[driveModeVisibleKey] ?: true
    }

    suspend fun setStatHidden(statKey: String, hidden: Boolean) {
        val current = hiddenStats.first().toMutableSet()
        if (hidden) current.add(statKey) else current.remove(statKey)
        context.launcherDataStore.edit { it[hiddenStatsKey] = json.encodeToString(current.toList()) }
    }

    /** Unhide every stat and show the strip (the picker's "Stats strip" re-add). */
    suspend fun restoreStatsStrip() {
        context.launcherDataStore.edit {
            it[statsStripVisibleKey] = true
            it[hiddenStatsKey] = json.encodeToString(emptyList<String>())
        }
    }

    /**
     * Remove a stat from the strip order (v0.1.7, item 7): the stat was
     * dragged out of the strip into the widgets flow, where it lives
     * as a STAT widget now. Its saved size is kept, so dragging it
     * back restores the size it had.
     */
    suspend fun removeStatFromOrder(statKey: String) {
        val order = statOrder.first().toMutableList()
        if (!order.remove(statKey)) return
        context.launcherDataStore.edit { it[statOrderKey] = json.encodeToString(order) }
    }

    /**
     * Append a stat to the strip order (v0.1.7, item 7): a STAT widget
     * dragged back up out of the widgets flow returns to the strip.
     * No-op if it is already there.
     */
    suspend fun addStatToOrder(statKey: String) {
        if (statKey !in listOf("battery", "storage", "games")) return
        val order = statOrder.first().toMutableList()
        if (statKey in order) return
        order.add(statKey)
        val hidden = hiddenStats.first().toMutableSet().apply { remove(statKey) }
        context.launcherDataStore.edit {
            it[statOrderKey] = json.encodeToString(order)
            it[hiddenStatsKey] = json.encodeToString(hidden.toList())
        }
    }

    /**
     * v0.3.1, one-time: the ClusterTune drive-mode card used to be a fixed
     * full-width section pinned above or below the widgets, so it could never
     * be placed anywhere else. If it is on the home screen, turn it into a
     * normal DRIVE_MODES widget in the same visual spot (bottom: after the last
     * widget; top: row 0, with everything else shifted down by its height), so
     * the arranged home looks the same and the card is free from then on.
     * Nothing else is moved, resized or removed.
     */
    suspend fun migrateDriveModeToWidget() {
        val prefs = context.launcherDataStore.data.first()
        if (prefs[driveModeWidgetMigratedKey] == true) return
        val visible = prefs[driveModeVisibleKey] ?: true
        val atTop = prefs[driveModeAtTopKey] ?: false
        val widgets = homeWidgets.first()
        if (!visible || widgets.any { it.type == HomeWidgetType.DRIVE_MODES }) {
            context.launcherDataStore.edit { it[driveModeWidgetMigratedKey] = true }
            return
        }
        val size = driveModeSize.first()
        val pinned = pinnedItems.first()
        val card: HomeWidget
        var newWidgets = widgets
        if (atTop) {
            val shift = size.gridRows() + 1
            newWidgets = widgets.map { if (it.gridRow >= 0) it.copy(gridRow = it.gridRow + shift) else it }
            setPinnedItems(pinned.map { if (it.gridRow >= 0) it.copy(gridRow = it.gridRow + shift) else it })
            card = HomeWidget("drive-modes", HomeWidgetType.DRIVE_MODES, "Drive modes", "", 0, size, gridCol = 0, gridRow = 0)
        } else {
            val bottomRow = maxOf(
                widgets.maxOfOrNull { if (it.gridRow >= 0) it.gridRow + it.size.gridRows() else 0 } ?: 0,
                pinned.maxOfOrNull { if (it.gridRow >= 0) it.gridRow + it.size.gridRows() else 0 } ?: 0
            )
            card = HomeWidget("drive-modes", HomeWidgetType.DRIVE_MODES, "Drive modes", "", 0, size, gridCol = 0, gridRow = bottomRow)
        }
        setHomeWidgets(newWidgets + card.copy(position = newWidgets.size))
        context.launcherDataStore.edit {
            it[driveModeVisibleKey] = false
            it[driveModeWidgetMigratedKey] = true
        }
    }

    /**
     * v0.3.1: add a stat (storage / games) to the home as a free
     * STAT widget at the bottom of the grid, instead of putting it back in
     * the fixed strip above everything. No-op if it is already a widget on
     * that page, or (storage only) already in the strip. The plain
     * Battery stat widget was removed Dec 19, 2026 — "battery"
     * returns false (Battery Forecast is the only battery widget).
     */
    /** Returns true when the stat widget was actually added. */
    suspend fun addStatWidget(
        statKey: String,
        sizeOverride: TileSize? = null,
        page: Int = 0,
        placement: HomePlacement? = null
    ): Boolean {
        if (statKey !in listOf("storage", "games")) return false
        val widgets = homeWidgets.first()
        // Per page, like every other widget: a stat on page 1 must
        // not silently block adding it on page 2. The strip only
        // renders on page 1, so it only blocks there.
        if (widgets.any { it.type == HomeWidgetType.STAT && it.target == statKey && it.page == page }) return false
        val inStrip = page == 0 && statsStripVisible.first() && statKey in statOrder.first() && statKey !in hiddenStats.first()
        // Round 2: the Games flow widget is the rolling library
        // card — a different surface from the strip's count tile —
        // so the strip must not block adding it; strip and flow
        // coexist (the strip keeps the count, the flow rolls the
        // covers). Storage still treats "in the strip" as
        // already home. The escape-above conversion is
        // untouched: dragging the flow card onto the strip still
        // returns it there.
        if (inStrip && statKey != "games") return false
        val size = sizeOverride ?: statSizes.first()[statKey] ?: TileSize(2f / 6f, 80f)
        val w = HomeWidget(
            id = java.util.UUID.randomUUID().toString(),
            type = HomeWidgetType.STAT,
            label = statKey.replaceFirstChar { it.uppercase() },
            target = statKey,
            position = 0,
            size = size,
            page = page
        )
        addHomeWidget(w, placement)
        return true
    }

    /**
     * One-time v0.1.6 migration: on an install that still has the old
     * default strip order (battery, storage, games), drop battery
     * from the strip — it lives in the top bar now. A custom order
     * (the user moved things around) is left alone. Runs once, guarded
     * by [batteryTileMigratedKey].
     */
    suspend fun migrateBatteryTileDefault() {
        val prefs = context.launcherDataStore.data.first()
        if (prefs[batteryTileMigratedKey] == true) return
        val raw = prefs[statOrderKey]
        val order = raw?.let {
            runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
        }
        context.launcherDataStore.edit { editable ->
            editable[batteryTileMigratedKey] = true
            if (order == listOf("battery", "storage", "games")) {
                editable[statOrderKey] = json.encodeToString(listOf("storage", "games"))
            }
        }
    }

    suspend fun setStatSize(statKey: String, size: TileSize) {
        val current = statSizes.first().toMutableMap()
        current[statKey] = size.boxQuantized()
        context.launcherDataStore.edit { it[statSizesKey] = json.encodeToString(current) }
    }

    suspend fun setDriveModeCompact(compact: Boolean) {
        context.launcherDataStore.edit { it[driveModeCompactKey] = compact }
    }

    suspend fun setDriveModeVisible(visible: Boolean) {
        context.launcherDataStore.edit { it[driveModeVisibleKey] = visible }
    }

    /**
     * Drive-mode card size (v0.1.4): the freeform corner-drag size of
     * the performance tile. Default is the compact height — just the
     * four mode chips (about 64dp) — full width. The height is a
     * minimum: the expanded card's content can grow taller than it,
     * but never shorter.
     */
    val driveModeSize: Flow<TileSize> = context.launcherDataStore.data.map { prefs ->
        prefs[driveModeSizeKey]?.let {
            runCatching { json.decodeFromString<TileSize>(it) }.getOrNull()
        } ?: TileSize(1f, 64f)
    }

    suspend fun setDriveModeSize(size: TileSize) {
        context.launcherDataStore.edit { it[driveModeSizeKey] = json.encodeToString(size.boxQuantized()) }
    }

    /**
     * Default emulator per console (v0.1.4, one-tap launch): system
     * name → emulator label. Absent = the console's built-in default
     * ([GameSystem.defaultEmulator]). A per-game remembered override
     * still beats this. The long-press console settings sheet and the
     * Settings per-console section edit the same value.
     */
    val consoleDefaultEmulators: Flow<Map<String, String>> =
        context.launcherDataStore.data.map { prefs ->
            prefs[consoleDefaultEmulatorsKey]?.let {
                runCatching { json.decodeFromString<Map<String, String>>(it) }.getOrNull()
            } ?: emptyMap()
        }

    suspend fun setConsoleDefaultEmulator(system: GameSystem, emulator: String) {
        setConsoleDefaultEmulatorKey(system.name, emulator)
    }

    suspend fun setConsoleDefaultEmulatorKey(key: String, emulator: String) {
        val current = consoleDefaultEmulators.first().toMutableMap()
        current[key] = emulator
        context.launcherDataStore.edit { it[consoleDefaultEmulatorsKey] = json.encodeToString(current) }
    }

    suspend fun clearConsoleDefaultEmulatorKey(key: String) {
        val current = consoleDefaultEmulators.first().toMutableMap()
        if (current.remove(key) == null) return
        context.launcherDataStore.edit { it[consoleDefaultEmulatorsKey] = json.encodeToString(current) }
    }

    /**
     * Drive mode per console (v0.1.4): system name → drive mode,
     * applied when one of that console's games launches. Absent = no
     * console mode (the global mode stays). A per-game drive mode
     * still beats this. Same single source of truth for the
     * long-press console sheet and Settings.
     */
    val consoleDriveModes: Flow<Map<String, ClusterTune.DriveMode>> =
        context.launcherDataStore.data.map { prefs ->
            prefs[consoleDriveModesKey]?.let {
                runCatching { json.decodeFromString<Map<String, String>>(it) }.getOrNull()
            }?.mapNotNull { (systemName, modeName) ->
                runCatching { ClusterTune.DriveMode.valueOf(modeName) }.getOrNull()
                    ?.let { systemName to it }
            }?.toMap() ?: emptyMap()
        }

    /** Set (or clear, with null) a console's drive mode. */
    suspend fun setConsoleDriveMode(system: GameSystem, mode: ClusterTune.DriveMode?) {
        val current = consoleDriveModes.first().mapValues { it.value.name }.toMutableMap()
        if (mode == null) current.remove(system.name) else current[system.name] = mode.name
        context.launcherDataStore.edit { it[consoleDriveModesKey] = json.encodeToString(current) }
    }

    /**
     * Battery samples for the drain graph (v0.1.4): timestamped levels
     * recorded while the launcher runs. One sample per ~15 minutes,
     * last 24 hours, capped at 96 — the graph draws from these, so
     * with no history yet it simply says so instead of inventing data.
     */
    val batterySamples: Flow<List<BatterySample>> = context.launcherDataStore.data.map { prefs ->
        prefs.safeGet(batterySamplesKey)?.let {
            runCatching { json.decodeFromString<List<BatterySample>>(it) }.getOrNull()
        } ?: emptyList()
    }

    /** Record a battery level sample (no-op if the last one is under 10 minutes old). */
    suspend fun recordBatterySample(level: Int) {
        val now = System.currentTimeMillis()
        val current = batterySamples.first()
            .filter { now - it.epochMs <= 24 * 60 * 60 * 1000L }
        val last = current.lastOrNull()
        if (last != null && now - last.epochMs < 10 * 60 * 1000L) return
        val updated = (current + BatterySample(now, level.coerceIn(0, 100))).takeLast(96)
        context.launcherDataStore.edit { it[batterySamplesKey] = json.encodeToString(updated) }
    }

    /** Finished game sessions from the last 24 hours, for the battery chart. */
    val finishedPlaySessions: Flow<List<FinishedPlaySession>> = context.launcherDataStore.data.map { prefs ->
        prefs.safeGet(finishedSessionsKey)?.let {
            runCatching { json.decodeFromString<List<FinishedPlaySession>>(it) }.getOrNull()
        } ?: emptyList()
    }

    /** Preferred All Games library view: "grid" or "list". */
    val allGamesLibraryView: Flow<String> = context.launcherDataStore.data.map { prefs ->
        prefs.safeGet(allGamesLibraryViewKey) ?: "grid"
    }

    suspend fun setAllGamesLibraryView(view: String) {
        context.launcherDataStore.edit { it[allGamesLibraryViewKey] = if (view == "list") "list" else "grid" }
    }

    private suspend fun recordFinishedPlaySession(session: PlaySession, endedEpochMs: Long) {
        if (!session.targetKey.startsWith("game:")) return
        val title = runCatching {
            scannedGames.first().firstOrNull { it.id == session.targetKey.removePrefix("game:") }?.title
        }.getOrNull() ?: session.targetKey.removePrefix("game:")
        val cutoff = endedEpochMs - 24 * 60 * 60 * 1000L
        val current = finishedPlaySessions.first()
            .filter { it.endedEpochMs >= cutoff }
        val updated = (current + FinishedPlaySession(
            targetKey = session.targetKey,
            title = title,
            startedEpochMs = session.startedEpochMs,
            endedEpochMs = endedEpochMs,
        )).filter { it.endedEpochMs >= cutoff }
        context.launcherDataStore.edit { it[finishedSessionsKey] = json.encodeToString(updated) }
    }

    /** App drawer layout (v0.1.3): List / Grid / Compact. Grid is the default (v0.1.4). */
    val drawerLayout: Flow<DrawerLayout> = context.launcherDataStore.data.map { prefs ->
        prefs[drawerLayoutKey]?.let { runCatching { DrawerLayout.valueOf(it) }.getOrNull() }
            ?: DrawerLayout.GRID
    }

    suspend fun setDrawerLayout(layout: DrawerLayout) {
        context.launcherDataStore.edit { it[drawerLayoutKey] = layout.name }
    }

    /**
     * Console tile label position (v0.1.9, item 5): underneath the
     * tile box (default) or in a corner of the box. One setting for
     * all console tiles, chosen in Settings.
     */
    val consoleLabelPosition: Flow<ConsoleLabelPosition> =
        context.launcherDataStore.data.map { prefs ->
            prefs[consoleLabelPositionKey]?.let {
                runCatching { ConsoleLabelPosition.valueOf(it) }.getOrNull()
            } ?: ConsoleLabelPosition.UNDERNEATH
        }

    suspend fun setConsoleLabelPosition(position: ConsoleLabelPosition) {
        context.launcherDataStore.edit { it[consoleLabelPositionKey] = position.name }
    }

    /**
     * Game counts on console tiles (v0.1.10, item 7A): ONE global
     * switch — show the count on every console tile, or hide it on
     * every one. The v0.1.9 per-system toggles are gone: nobody wants
     * it on for Switch but off for Xbox. Default shown. Lives in
     * Settings → Customization.
     */
    val showGameCounts: Flow<Boolean> =
        context.launcherDataStore.data.map { prefs -> prefs[showGameCountsKey] ?: true }

    suspend fun setShowGameCounts(shown: Boolean) {
        context.launcherDataStore.edit { it[showGameCountsKey] = shown }
    }

    /**
     * Box-art size in the console games menu's Grid view (v0.1.10,
     * item 2): Small / Medium / Large. Default Large (the current
     * 3-across size). List view is unaffected.
     */
    val consoleGamesArtSize: Flow<ConsoleGridArtSize> =
        context.launcherDataStore.data.map { prefs ->
            prefs[consoleGamesArtSizeKey]?.let {
                runCatching { ConsoleGridArtSize.valueOf(it) }.getOrNull()
            } ?: ConsoleGridArtSize.LARGE
        }

    suspend fun setConsoleGamesArtSize(size: ConsoleGridArtSize) {
        context.launcherDataStore.edit { it[consoleGamesArtSizeKey] = size.name }
    }

    /**
     * Per-stat grid column (v0.1.10, item 4): stat key → column on
     * the invisible home grid. Absent = never placed — the strip
     * derives it from the strip order, and the one-time migration
     * persists it. The strip is a single row, so there is no row map.
     */
    val statGridCols: Flow<Map<String, Int>> =
        context.launcherDataStore.data.map { prefs ->
            prefs[statGridColsKey]?.let {
                runCatching { json.decodeFromString<Map<String, Int>>(it) }.getOrNull()
            } ?: emptyMap()
        }

    /**
     * Move one stat to a grid column in the strip (v0.1.10, item 4):
     * the tile snaps to the column; if another stat's span covers
     * that column the two SWAP columns — nothing else moves, and no
     * tile is ever packed into a gap. The strip order list is kept
     * as the fallback order for unplaced stats.
     */
    suspend fun setStatGridCol(statKey: String, newCol: Int) {
        val cols = statGridCols.first().toMutableMap()
        val sizes = statSizes.first()
        val span = (sizes[statKey] ?: TileSize(0.31f, 110f)).spanCols()
        val target = clampGridCol(newCol, span)
        val oldCol = cols[statKey]
        // v0.1.12: swap with the MOST-overlapped stat, not the first
        // one found — a wide tile dropped across two small ones used
        // to swap with the wrong one and leave the other overlapped.
        val overlapOf: (String) -> Int = { otherKey ->
            val otherCol = cols[otherKey]
            val otherSpan = (sizes[otherKey] ?: TileSize(0.31f, 110f)).spanCols()
            if (otherCol == null) 0
            else (minOf(target + span, otherCol + otherSpan) - maxOf(target, otherCol)).coerceAtLeast(0)
        }
        cols.keys.filter { it != statKey }
            .maxByOrNull { overlapOf(it) }
            ?.takeIf { overlapOf(it) > 0 }
            ?.let { otherKey ->
                if (oldCol != null) cols[otherKey] = oldCol else cols.remove(otherKey)
            }
        cols[statKey] = target
        // v0.1.12: normalize — a swap can still leave two stats on
        // one cell (the swapped stat is narrower than the space it
        // lands in, or its old cell is now covered). Walk the strip
        // in order, pushing a stat right ONLY where its footprint
        // would overlap the previous one — gaps are preserved.
        val order = statOrder.first()
        val normalized = mutableMapOf<String, Int>()
        var cursor = 0
        order.forEach { key ->
            val keySpan = (sizes[key] ?: TileSize(0.31f, 110f)).spanCols()
            val col = (cols[key] ?: cursor).coerceAtLeast(cursor)
                .coerceIn(0, (HOME_GRID_COLUMNS - keySpan).coerceAtLeast(0))
            normalized[key] = col
            cursor = col + keySpan
        }
        context.launcherDataStore.edit { it[statGridColsKey] = json.encodeToString(normalized) }
    }

    /**
     * One-time v0.1.10 migration (item 4): give every existing home
     * tile a grid cell derived from the order it already had, so the
     * layout on upgrade looks exactly like it did — widgets stacked
     * in a single column (col 0, rows by height), pinned apps and
     * stats laid out left-to-right by their widths. Guarded by
     * [freePlacementMigratedKey]; tiles placed after this are never
     * touched.
     */
    suspend fun migrateFreePlacement() {
        val prefs = context.launcherDataStore.data.first()
        if (prefs[freePlacementMigratedKey] == true) return
        val widgets = homeWidgets.first().sortedBy { it.position }
        var row = 0
        val placedWidgets = widgets.map { widget ->
            if (widget.gridCol >= 0 && widget.gridRow >= 0) widget
            else {
                val placed = widget.copy(gridCol = 0, gridRow = row)
                row += widget.size.gridRows() + 1 // 1-row (8dp) gap, as before
                placed
            }
        }
        val pinned = pinnedItems.first().sortedBy { it.position }
        var col = 0
        val placedPinned = pinned.map { item ->
            if (item.gridCol >= 0) item
            else {
                val placed = item.copy(gridCol = col, gridRow = 0)
                // Legacy span: this migration feeds the 6-column
                // standard grid (migrateSquareGrid maps onward).
                col += (item.size.widthFraction * HOME_GRID_LEGACY_COLUMNS)
                    .let { kotlin.math.round(it).toInt() }.coerceIn(1, HOME_GRID_LEGACY_COLUMNS)
                placed
            }
        }
        val order = statOrder.first()
        val sizes = statSizes.first()
        var statCol = 0
        val placedStatCols = mutableMapOf<String, Int>()
        order.forEach { key ->
            placedStatCols[key] = statCol
            statCol += ((sizes[key] ?: TileSize(0.31f, 110f)).widthFraction * HOME_GRID_LEGACY_COLUMNS)
                .let { kotlin.math.round(it).toInt() }.coerceIn(1, HOME_GRID_LEGACY_COLUMNS)
        }
        context.launcherDataStore.edit { editable ->
            editable[freePlacementMigratedKey] = true
            editable[homeWidgetsKey] = json.encodeToString(
                placedWidgets.mapIndexed { i, w -> w.copy(position = i) }
            )
            editable[pinnedItemsKey] = json.encodeToString(
                placedPinned.mapIndexed { i, item -> item.copy(position = i) }
            )
            editable[statGridColsKey] = json.encodeToString(placedStatCols)
        }
    }

    /**
     * One-time v0.2.0 migration: the custom 15-box grid (56dp rows)
     * becomes the standard 6-column Android grid (96dp rows).
     * Stored cells are scaled down (columns ×6/15, rows ×56/96),
     * sizes are re-quantized to the new boxes, and every tile is
     * re-placed so nothing overlaps:
     *
     *  - The old spans (15-col) would collide in 6-col: a stat at
     *    0.31 width was 5 columns (15-col) and becomes 2 (6-col),
     *    so stored columns past 5 would sit off the grid entirely
     *    — scaling the cells first keeps every tile roughly where
     *    it was, and the re-place pass fixes any that still collide.
     *  - Tiles are re-placed in reading order: a tile keeps its
     *    stored cell when its (quantized) footprint is free, and
     *    otherwise scans row-major from there for the first free
     *    cell. Gaps are preserved — only colliding tiles move.
     *  - Stats are re-laid left-to-right in strip order, pushing
     *    right only where a footprint would overlap.
     *
     * Guarded by [standardGridMigratedKey]; runs after
     * [migrateFreePlacement] in MainActivity. Tiles placed after
     * this are never touched — new sizes are quantized at every
     * write instead.
     */
    suspend fun migrateStandardGrid() {
        val prefs = context.launcherDataStore.data.first()
        if (prefs[standardGridMigratedKey] == true) return
        // Scale stored 15-box cells onto the 6-column grid
        // (rounded to the nearest new cell). This is LEGACY math:
        // it targets the pre-0.5.9 6-column grid on purpose —
        // migrateSquareGrid() runs right after and maps the
        // result onto the 12-column square grid. Using the
        // current HOME_GRID_COLUMNS here would double-scale a
        // straight-from-15-box upgrade.
        fun scaleCol(oldCol: Int): Int =
            if (oldCol < 0) oldCol else (oldCol * HOME_GRID_LEGACY_COLUMNS + 7) / 15
        fun scaleRow(oldRow: Int): Int =
            if (oldRow < 0) oldRow else (oldRow * 56 + 48) / 96
        fun legacyQuantized(size: TileSize): TileSize {
            val cols = (size.widthFraction * HOME_GRID_LEGACY_COLUMNS)
                .let { kotlin.math.round(it).toInt() }.coerceIn(1, HOME_GRID_LEGACY_COLUMNS)
            val rows = (size.heightDp / HOME_GRID_LEGACY_ROW_DP)
                .let { kotlin.math.round(it).toInt() }.coerceAtLeast(1)
            return TileSize(
                widthFraction = cols / HOME_GRID_LEGACY_COLUMNS.toFloat(),
                heightDp = rows * HOME_GRID_LEGACY_ROW_DP
            )
        }
        fun legacySpanCols(size: TileSize): Int =
            (size.widthFraction * HOME_GRID_LEGACY_COLUMNS)
                .let { kotlin.math.round(it).toInt() }.coerceIn(1, HOME_GRID_LEGACY_COLUMNS)
        val widgets = homeWidgets.first().sortedBy { it.position }
        val placedWidgets = placeTiles(
            tiles = widgets.map {
                it.copy(
                    size = legacyQuantized(it.size),
                    gridCol = scaleCol(it.gridCol),
                    gridRow = scaleRow(it.gridRow)
                )
            },
            colOf = { it.gridCol },
            rowOf = { it.gridRow },
            spanColsOf = { legacySpanCols(it.size) },
            spanRowsOf = { it.size.gridRows() },
            setCell = { w, c, r -> w.copy(gridCol = c, gridRow = r) },
            columns = HOME_GRID_LEGACY_COLUMNS
        )
        val pinned = pinnedItems.first().sortedBy { it.position }
        val placedPinned = placeTiles(
            tiles = pinned.map {
                it.copy(
                    size = legacyQuantized(it.size),
                    gridCol = scaleCol(it.gridCol),
                    gridRow = scaleRow(it.gridRow)
                )
            },
            colOf = { it.gridCol },
            rowOf = { it.gridRow },
            spanColsOf = { legacySpanCols(it.size) },
            spanRowsOf = { it.size.gridRows() },
            setCell = { item, c, r -> item.copy(gridCol = c, gridRow = r) },
            columns = HOME_GRID_LEGACY_COLUMNS
        )
        // Stats: quantize sizes, then lay the strip out left to
        // right in order, pushing a stat right only where its
        // footprint would overlap the previous one.
        val order = statOrder.first()
        val sizes = statSizes.first().mapValues { legacyQuantized(it.value) }
        val storedCols = statGridCols.first()
        val placedStatCols = mutableMapOf<String, Int>()
        var cursor = 0
        order.forEach { key ->
            val span = legacySpanCols(sizes[key] ?: legacyQuantized(TileSize(0.31f, 110f)))
            val col = (storedCols[key]?.let { scaleCol(it) } ?: cursor).coerceAtLeast(cursor)
                .coerceIn(0, (HOME_GRID_LEGACY_COLUMNS - span).coerceAtLeast(0))
            placedStatCols[key] = col
            cursor = col + span
        }
        val hero = legacyQuantized(heroSize.first())
        val clock = legacyQuantized(essentialClockSize.first())
        val drive = legacyQuantized(driveModeSize.first())
        context.launcherDataStore.edit { editable ->
            editable[standardGridMigratedKey] = true
            editable[homeWidgetsKey] = json.encodeToString(
                placedWidgets.mapIndexed { i, w -> w.copy(position = i) }
            )
            editable[pinnedItemsKey] = json.encodeToString(
                placedPinned.mapIndexed { i, item -> item.copy(position = i) }
            )
            editable[statGridColsKey] = json.encodeToString(placedStatCols)
            editable[statSizesKey] = json.encodeToString(sizes)
            editable[heroSizeKey] = json.encodeToString(hero)
            editable[essentialClockSizeKey] = json.encodeToString(clock)
            editable[driveModeSizeKey] = json.encodeToString(drive)
        }
    }

    /**
     * The square cell size the migration maps rows against: the
     * home grid's real cell — landscape viewport width in layout
     * dp (display dp divided by the stored UI scale, the same
     * fallback MainActivity uses before the home is measured)
     * minus the column's 40dp of side padding, over 12 columns.
     */
    private suspend fun squareGridCellDp(): Float {
        val metrics = context.resources.displayMetrics
        val widthDp = maxOf(metrics.widthPixels, metrics.heightPixels) / metrics.density
        val scale = uiScale.first().coerceAtLeast(0.1f)
        return homeCellDp((widthDp / scale - 40f).coerceAtLeast(0f))
    }

    /**
     * One-time 0.5.9 migration (Note 16, 12 columns LOCKED): the
     * 6-column / 96dp-row placement grid becomes 12 columns of
     * true square cells. Every stored tile (home widgets, pinned
     * items, stats strip) is mapped with
     * [migrateRectToSquareGrid] — columns x2, rows scaled by
     * 96 / cellDp so physical heights survive as closely as whole
     * square rows allow — then [resolveSquareGridCollisions]
     * pushes any colliding tile down to the first free slot in
     * reading order, per page, across BOTH tile lists (they share
     * one visual grid). Sizes are rewritten in square units
     * ([TileSize.migratedToSquareGrid]); overflow extends the
     * page's rows rather than dropping a tile. Fresh installs
     * have nothing to map: the flag is set and the style seeds
     * below already seed in square units. Guarded by
     * [squareGridMigratedKey]; runs after [migrateStandardGrid]
     * and before repairHomeLayout in MainActivity.
     */
    suspend fun migrateSquareGrid() {
        val prefs = context.launcherDataStore.data.first()
        if (prefs[squareGridMigratedKey] == true) return
        val cellDp = squareGridCellDp()
        val widgets = homeWidgets.first().sortedBy { it.position }
        val pinned = pinnedItems.first().sortedBy { it.position }
        // Old spans must be read against the LEGACY grid: the
        // stored widthFraction is oldSpan/6, so reading it with
        // the new spanCols() would double-count the scale.
        fun legacySpanCols(size: TileSize): Int =
            (size.widthFraction * HOME_GRID_LEGACY_COLUMNS)
                .let { kotlin.math.round(it).toInt() }.coerceIn(1, HOME_GRID_LEGACY_COLUMNS)
        val rects = mutableListOf<SquareGridRect>()
        widgets.forEach { w ->
            rects += migrateRectToSquareGrid(
                SquareGridRect(
                    key = "w:${w.id}", page = w.page,
                    col = w.gridCol, row = w.gridRow,
                    spanCols = legacySpanCols(w.size), spanRows = w.size.gridRows()
                ),
                cellDp
            )
        }
        pinned.forEach { item ->
            rects += migrateRectToSquareGrid(
                SquareGridRect(
                    key = "p:${item.packageName}", page = item.page,
                    col = item.gridCol, row = item.gridRow,
                    spanCols = legacySpanCols(item.size), spanRows = item.size.gridRows()
                ),
                cellDp
            )
        }
        val resolved = resolveSquareGridCollisions(rects).associateBy { it.key }
        val placedWidgets = widgets.map { w ->
            val rect = resolved.getValue("w:${w.id}")
            w.copy(
                size = w.size.migratedToSquareGrid(cellDp),
                gridCol = rect.col,
                gridRow = rect.row
            )
        }
        val placedPinned = pinned.map { item ->
            val rect = resolved.getValue("p:${item.packageName}")
            item.copy(
                size = item.size.migratedToSquareGrid(cellDp),
                gridCol = rect.col,
                gridRow = rect.row
            )
        }
        // Stats strip: columns double, sizes keep their width
        // fraction (the span doubles with the column count) and
        // their strip height; lay out left-to-right in order,
        // pushing right only where a footprint would overlap.
        val order = statOrder.first()
        val sizes = statSizes.first()
        val storedCols = statGridCols.first()
        val placedStatCols = mutableMapOf<String, Int>()
        var cursor = 0
        order.forEach { key ->
            val span = (sizes[key] ?: TileSize(0.31f, 110f)).spanCols()
            val col = (storedCols[key]?.let { it * 2 } ?: cursor).coerceAtLeast(cursor)
                .coerceIn(0, (HOME_GRID_COLUMNS - span).coerceAtLeast(0))
            placedStatCols[key] = col
            cursor = col + span
        }
        context.launcherDataStore.edit { editable ->
            editable[squareGridMigratedKey] = true
            editable[homeWidgetsKey] = json.encodeToString(
                placedWidgets.mapIndexed { i, w -> w.copy(position = i) }
            )
            editable[pinnedItemsKey] = json.encodeToString(
                placedPinned.mapIndexed { i, item -> item.copy(position = i) }
            )
            editable[statGridColsKey] = json.encodeToString(placedStatCols)
        }
    }

    /**
     * One-time v0.1.12 migration: home styles become widgets. The
     * stored home style (kept only for this read) decides which
     * signature widgets get pre-placed at the TOP of the widgets
     * flow, in reading order, so the home on upgrade looks like the
     * style it replaces:
     *  - SHOWROOM → Jump back in
     *  - NOW_PLAYING → Hero card for the most recently played game
     *    (first game in the library when nothing has been played;
     *    nothing when the library is empty)
     *  - ESSENTIAL → Clock (only when no clock widget is there yet)
     * Existing widgets shift down by the inserted rows; their
     * relative order and gaps are unchanged. Guarded by
     * [homeStyleWidgetsMigratedKey]; runs after migrateStandardGrid in
     * MainActivity, so every tile already has a grid cell.
     */
    suspend fun migrateHomeStylesToWidgets() {
        val prefs = context.launcherDataStore.data.first()
        if (prefs[homeStyleWidgetsMigratedKey] == true) return
        val style = homeStyle.first()
        val current = homeWidgets.first().sortedBy { it.position }.toMutableList()
        // The game the hero / jump-back-in card points at: most
        // recently played by playtime, else the first game scanned.
        val games = scannedGames.first()
        val playtimeMap = playtime.first()
        val recentGame: GameEntry? = games.maxByOrNull { game ->
            playtimeMap["game:${game.id}"]?.lastPlayedEpochMs ?: 0L
        }?.takeIf { game ->
            (playtimeMap["game:${game.id}"]?.lastPlayedEpochMs ?: 0L) > 0L
        } ?: games.firstOrNull()
        val inserts = mutableListOf<HomeWidget>()
        when (style) {
            HomeStyle.SHOWROOM -> {
                if (current.none { it.type == HomeWidgetType.JUMP_BACK_IN }) {
                    inserts += HomeWidget(
                        id = "jump-back-in",
                        type = HomeWidgetType.JUMP_BACK_IN,
                        label = "Jump back in",
                        target = "",
                        position = 0,
                        // Chris (Dec 19, 2026): seed at Large
                        // (12x4 square cells) so the hero + 2x2
                        // rail shows out of the box on a fresh
                        // install.
                        size = TileSize(1f, JUMP_BACK_IN_SEED_HEIGHT_DP)
                    )
                }
            }
            HomeStyle.NOW_PLAYING -> {
                val game = recentGame
                if (game != null && current.none {
                        it.type == HomeWidgetType.HERO && it.target == game.id
                    }
                ) {
                    inserts += HomeWidget(
                        id = "hero-${game.id}",
                        type = HomeWidgetType.HERO,
                        label = game.title,
                        target = game.id,
                        position = 0,
                        size = TileSize(1f, 192f)
                    )
                }
            }
            HomeStyle.ESSENTIAL -> {
                if (current.none { it.type == HomeWidgetType.CLOCK }) {
                    inserts += HomeWidget(
                        id = "clock",
                        type = HomeWidgetType.CLOCK,
                        label = "Clock",
                        target = "",
                        position = 0,
                        size = TileSize(1f, 192f)
                    )
                }
            }
        }
        if (inserts.isEmpty()) {
            context.launcherDataStore.edit { it[homeStyleWidgetsMigratedKey] = true }
            return
        }
        // Place the inserts at the top of the flow, one gap row
        // between each, and shift everything already there down.
        var row = 0
        val placedInserts = inserts.map { widget ->
            val placed = widget.copy(
                size = widget.size.boxQuantized(),
                gridCol = 0,
                gridRow = row
            )
            row += placed.size.gridRows() + 1
            placed
        }
        val shiftRows = row
        val shifted = current.map { widget ->
            if (widget.gridRow >= 0) widget.copy(gridRow = widget.gridRow + shiftRows)
            else widget
        }
        val merged = (placedInserts + shifted).mapIndexed { i, w -> w.copy(position = i) }
        setHomeWidgets(merged)
        context.launcherDataStore.edit { it[homeStyleWidgetsMigratedKey] = true }
    }

    /**
     * One-time Device-widget removal. [decodeHomeWidgets] already
     * filters DEVICE_VISUAL out on every read, so the widget is
     * invisible from the first launch of this build; this pass
     * makes the removal permanent in storage: the stored home and
     * lock lists are rewritten without it, the grid gap it left
     * on each home page is closed (same-page widgets and pinned
     * items below it shift up by its row span), positions are
     * renumbered, and the orphaned "showroom_device" preference
     * is deleted. Runs before repairHomeLayout() in MainActivity:
     * repair reads through the filtering decoder, so a repair
     * rewrite landing first would erase the stored Device widget
     * before its gap could be measured (the style migration no
     * longer seeds one, so nothing re-creates it afterwards).
     * Guarded by
     * [deviceVisualRemovedMigratedKey]; idempotent — a re-run
     * after a mid-migration crash finds no DEVICE_VISUAL left
     * and only re-sets the flag.
     */
    suspend fun migrateRemoveDeviceVisual() {
        val prefs = context.launcherDataStore.data.first()
        if (prefs[deviceVisualRemovedMigratedKey] == true) return
        // Read the RAW stored lists: the flows already hide
        // DEVICE_VISUAL, so only the unfiltered decode can see
        // which widgets to remove and where their gaps are.
        val storedHome = decodeHomeWidgetsJsonUnfiltered(prefs[homeWidgetsKey], json)
        if (storedHome.any { it.type == HomeWidgetType.DEVICE_VISUAL }) {
            val (widgets, pinned) = closeDeviceVisualGaps(storedHome, pinnedItems.first())
            setHomeWidgets(widgets)
            setPinnedItems(pinned)
        }
        val storedLock = decodeHomeWidgetsJsonUnfiltered(prefs[lockScreenWidgetsKey], json)
        if (storedLock.any { it.type == HomeWidgetType.DEVICE_VISUAL }) {
            // The setter renumbers positions in list order.
            setLockScreenWidgets(decodeHomeWidgets(prefs[lockScreenWidgetsKey]))
        }
        context.launcherDataStore.edit {
            it.remove(showroomDeviceKey)
            it[deviceVisualRemovedMigratedKey] = true
        }
        // Resolve any overlap the gap-closing shift created
        // (writes back only when something actually changed).
        repairHomeLayout()
    }

    /**
     * One-time plain-Battery-widget removal (Chris, Dec 19,
     * 2026): Battery Forecast is the only battery widget.
     * [decodeHomeWidgetsJson] already filters STAT/battery out
     * on every read, so the plain card is invisible from the
     * first launch of this build; this pass makes the removal
     * permanent in storage: each placed STAT/battery widget
     * (home and lock) converts to BATTERY_FORECAST at the same
     * size, cell, and page. Forecast is one-per-page, so when
     * a page already carries a Forecast (placed earlier, or an
     * earlier battery stat on that page just converted), the
     * duplicate battery stat drops cleanly and its grid gap
     * closes (same-page tiles below shift up by its row span).
     * The stats strip's battery readout is home chrome, not a
     * widget — the strip order is untouched. Runs beside
     * [migrateRemoveDeviceVisual], before repairHomeLayout:
     * repair reads through the filtering decoder, so a repair
     * rewrite landing first would erase the stored battery
     * stat before its cell could be converted. Guarded by
     * [batteryStatRemovedMigratedKey]; idempotent — a re-run
     * after a mid-migration crash finds no STAT/battery left
     * and only re-sets the flag.
     */
    suspend fun migrateRemoveBatteryStatWidget() {
        val prefs = context.launcherDataStore.data.first()
        if (prefs[batteryStatRemovedMigratedKey] == true) return
        // Read the RAW stored lists: the flows already hide
        // STAT/battery, so only the unfiltered decode can see
        // which widgets to convert and where their cells are.
        val storedHome = decodeHomeWidgetsJsonUnfiltered(prefs[homeWidgetsKey], json)
        if (storedHome.any { it.type == HomeWidgetType.STAT && it.target == "battery" }) {
            val (widgets, pinned) = convertBatteryStatWidgets(storedHome, pinnedItems.first())
            setHomeWidgets(widgets)
            setPinnedItems(pinned)
        }
        val storedLock = decodeHomeWidgetsJsonUnfiltered(prefs[lockScreenWidgetsKey], json)
        if (storedLock.any { it.type == HomeWidgetType.STAT && it.target == "battery" }) {
            // The lock list is a plain vertical list (no grid),
            // so conversion needs no gap-close; the setter
            // renumbers positions in list order.
            val (lockWidgets, _) = convertBatteryStatWidgets(storedLock, emptyList())
            setLockScreenWidgets(lockWidgets)
        }
        context.launcherDataStore.edit {
            it[batteryStatRemovedMigratedKey] = true
        }
        // Resolve any overlap the gap-closing shift created
        // (writes back only when something actually changed).
        repairHomeLayout()
    }

    /**
     * Re-place tiles in reading order on the standard grid: a tile
     * keeps its stored cell when its footprint is free there, and
     * otherwise scans row-major from that cell for the first free
     * one. Cells already taken by an earlier tile are never reused,
     * so the result has no overlaps — and a tile that was already
     * clear never moves, so gaps are preserved.
     */
    private fun <T> placeTiles(
        tiles: List<T>,
        colOf: (T) -> Int,
        rowOf: (T) -> Int,
        spanColsOf: (T) -> Int,
        spanRowsOf: (T) -> Int,
        setCell: (T, Int, Int) -> T,
        columns: Int = HOME_GRID_COLUMNS
    ): List<T> {
        val occupied = mutableSetOf<Pair<Int, Int>>()
        fun footprintFree(col: Int, row: Int, spanCols: Int, spanRows: Int): Boolean {
            if (col < 0 || row < 0 || col + spanCols > columns) return false
            for (c in col until col + spanCols) {
                for (r in row until row + spanRows) {
                    if ((c to r) in occupied) return false
                }
            }
            return true
        }
        fun occupy(col: Int, row: Int, spanCols: Int, spanRows: Int) {
            for (c in col until col + spanCols) {
                for (r in row until row + spanRows) occupied += (c to r)
            }
        }
        return tiles.map { tile ->
            val spanCols = spanColsOf(tile).coerceIn(1, columns)
            val spanRows = spanRowsOf(tile).coerceAtLeast(1)
            var col = colOf(tile).coerceAtLeast(0)
                .coerceIn(0, (columns - spanCols).coerceAtLeast(0))
            var row = rowOf(tile).coerceAtLeast(0)
            if (!footprintFree(col, row, spanCols, spanRows)) {
                var found: Pair<Int, Int>? = null
                var r = row
                while (found == null && r < row + 64) {
                    var c = if (r == row) col else 0
                    while (c + spanCols <= columns) {
                        if (footprintFree(c, r, spanCols, spanRows)) {
                            found = c to r
                            break
                        }
                        c++
                    }
                    r++
                }
                val (foundCol, foundRow) = found ?: (0 to row)
                col = foundCol
                row = foundRow
            }
            occupy(col, row, spanCols, spanRows)
            setCell(tile, col, row)
        }
    }

    /**
     * Per-console tile width (v0.1.9, item 2): system name → how many
     * grid columns that console's tile spans (1–3). Absent = 1 column
     * (the grid floor). The Games-tab grid is a fixed-column grid, so
     * a tile's width can only change in whole-column steps — the span
     * is that width, set from the console's long-press settings.
     */
    val consoleTileSpans: Flow<Map<String, Int>> =
        context.launcherDataStore.data.map { prefs ->
            prefs[consoleTileSpansKey]?.let {
                runCatching { json.decodeFromString<Map<String, Int>>(it) }.getOrNull()
            } ?: emptyMap()
        }

    suspend fun setConsoleTileSpan(system: GameSystem, span: Int) {
        val current = consoleTileSpans.first().toMutableMap()
        current[system.name] = span.coerceIn(1, 3)
        context.launcherDataStore.edit {
            it[consoleTileSpansKey] = json.encodeToString(current)
        }
    }

    /**
     * Console games menu view (v0.1.9, item 7): List / Grid for the
     * games inside a tapped console tile — the same choice as the app
     * drawer, switched inside the menu and remembered. COMPACT is
     * treated as List by the menu. Default Grid.
     *
     * B72: a third mode, Cover Flow, joins Grid/List. The stored
     * value still lives under `console_games_layout`, so pre-B72
     * "GRID" / "LIST" / "COMPACT" values read back as before.
     *
     * B73: Cover Flow is SESSION-ONLY on the console page — it is
     * never the layout a console opens in. A B72-stored
     * "COVER_FLOW" reads back as GRID, and [setConsoleGamesLayout]
     * coerces it the same way, so tapping a console always lands
     * in Grid/List; the Cover Flow pill switches the open page
     * into Cover Flow for that viewing session only.
     */
    val consoleGamesLayout: Flow<GamesViewMode> =
        context.launcherDataStore.data.map { prefs ->
            when (prefs[consoleGamesLayoutKey]) {
                // B73: session-only now — a stale stored value
                // opens as Grid, never as Cover Flow.
                "COVER_FLOW" -> GamesViewMode.GRID
                "LIST", "COMPACT" -> GamesViewMode.LIST
                else -> GamesViewMode.GRID
            }
        }

    /**
     * 0.5.0: the Games tab's top-level view. GRID is the console
     * tiles ("Console" in the toggle, the view every build before
     * 0.5.0 had); COVER_FLOW is the whole library as an iPod-style
     * flip carousel. Unlike the per-console Cover Flow pill (B73,
     * session-only), this choice IS persisted.
     */
    val libraryViewMode: Flow<GamesViewMode> =
        context.launcherDataStore.data.map { prefs ->
            when (prefs[libraryViewModeKey]) {
                GamesViewMode.COVER_FLOW.name -> GamesViewMode.COVER_FLOW
                GamesViewMode.LIST.name -> GamesViewMode.LIST
                else -> GamesViewMode.GRID
            }
        }

    suspend fun setLibraryViewMode(mode: GamesViewMode) {
        val stored = when (mode) {
            GamesViewMode.COVER_FLOW -> GamesViewMode.COVER_FLOW
            GamesViewMode.LIST -> GamesViewMode.LIST
            else -> GamesViewMode.GRID
        }
        context.launcherDataStore.edit { it[libraryViewModeKey] = stored.name }
    }

    suspend fun setConsoleGamesLayout(layout: GamesViewMode) {
        // B73: Cover Flow is never persisted — only Grid/List are
        // stored; Cover Flow lives as session state in the menu.
        val stored = if (layout == GamesViewMode.COVER_FLOW) GamesViewMode.GRID else layout
        context.launcherDataStore.edit { it[consoleGamesLayoutKey] = stored.name }
    }

    /**
     * Metadata source credentials (B72, Wave 2): the optional
     * logins/keys for ScreenScraper, TheGamesDB, EmuMovies,
     * MobyGames and IGDB (see [MetadataCredentials]). Stored as
     * one JSON blob, on-device only, never logged — except the
     * user's own ScreenScraper dev id/password, which live in the
     * encrypted store ([ScreenScraperCreds]) and are merged back
     * into the emitted copy on read, so callers just read the
     * fields as before.
     */
    val metadataCredentials: Flow<MetadataCredentials> =
        context.launcherDataStore.data.map { prefs ->
            val base = prefs[metadataCredentialsKey]?.let {
                runCatching { json.decodeFromString<MetadataCredentials>(it) }.getOrNull()
            } ?: MetadataCredentials()
            // ScreenScraper dev id/password live encrypted, not in the blob
            // (Dec 10): merge the user's own pair back in. A stored pair
            // (even partially blank) replaces the blob's legacy fields, so
            // clearing the dialog fields falls back to the shared build
            // credentials instead of a stale blob value.
            val user = ScreenScraperCreds.userCreds(context)
            if (user == null) base else base.copy(
                screenScraperDevId = user.first,
                screenScraperDevPassword = user.second
            )
        }

    suspend fun setMetadataCredentials(creds: MetadataCredentials) {
        // The user's own ScreenScraper dev credentials go to the
        // encrypted store, never into the DataStore blob (Dec 10).
        ScreenScraperCreds.saveUserCreds(context, creds.screenScraperDevId, creds.screenScraperDevPassword)
        context.launcherDataStore.edit {
            it[metadataCredentialsKey] = json.encodeToString(
                creds.copy(screenScraperDevId = "", screenScraperDevPassword = "")
            )
        }
    }

    /**
     * Controller style (v0.1.3, item 16): which controller the user is
     * holding, so button prompts use the right names. Default Xbox 360
     * — the Odin 3's built-in controller follows the Xbox layout.
     */
    val controllerType: Flow<ControllerType> = context.launcherDataStore.data.map { prefs ->
        prefs[controllerTypeKey]?.let { runCatching { ControllerType.valueOf(it) }.getOrNull() }
            ?: ControllerType.XBOX_360
    }

    suspend fun setControllerType(type: ControllerType) {
        context.launcherDataStore.edit { it[controllerTypeKey] = type.name }
    }

    suspend fun setHomeStyle(style: HomeStyle) {
        context.launcherDataStore.edit { it[homeStyleKey] = style.name }
    }

    suspend fun setUiScale(scale: Float) {
        context.launcherDataStore.edit { it[uiScaleKey] = scale.coerceIn(MIN_UI_SCALE, MAX_UI_SCALE) }
    }

    suspend fun setAccentArgb(argb: Int) {
        context.launcherDataStore.edit { it[accentArgbKey] = argb }
    }

    suspend fun setUserName(name: String) {
        context.launcherDataStore.edit { it[userNameKey] = name.trim().take(40) }
    }

    suspend fun setDockSize(size: DockSize) {
        context.launcherDataStore.edit { it[dockSizeKey] = size.name }
    }

    suspend fun setDockPosition(position: DockPosition) {
        context.launcherDataStore.edit { it[dockPositionKey] = position.name }
    }

    suspend fun setBatteryDisplay(mode: BatteryDisplayMode) {
        context.launcherDataStore.edit { it[batteryDisplayKey] = mode.name }
    }

    suspend fun setDockShowLabels(show: Boolean) {
        context.launcherDataStore.edit { it[dockShowLabelsKey] = show }
    }

    suspend fun setPinnedItems(items: List<PinnedItem>) {
        // v0.1.11: sizes are stored box-quantized (whole boxes only).
        val quantized = items.map { it.copy(size = it.size.boxQuantized()) }
        context.launcherDataStore.edit { it[pinnedItemsKey] = json.encodeToString(quantized) }
    }

    /** Add an app to the home screen (appended at the end). No-op if already pinned. */
    suspend fun pinApp(app: InstalledApp, size: TileSize = tileSizeForCells(2, 2)) {
        val current = pinnedItems.first().toMutableList()
        if (current.any { it.packageName == app.packageName }) return
        val span = size.spanCols()
        var col = 0
        while (col + span <= HOME_GRID_COLUMNS && current.any {
                it.gridCol >= 0 && col < it.gridCol + it.size.spanCols() &&
                    it.gridCol < col + span
            }) col++
        current.add(
            PinnedItem(
                packageName = app.packageName,
                label = app.label,
                position = current.size,
                size = size,
                gridCol = col.coerceIn(0, (HOME_GRID_COLUMNS - span).coerceAtLeast(0)),
                gridRow = 0
            )
        )
        setPinnedItems(current)
    }

    /** Remove a pinned item. */
    suspend fun unpinApp(packageName: String) {
        val current = pinnedItems.first()
            .filterNot { it.packageName == packageName }
            .mapIndexed { index, item -> item.copy(position = index) }
        setPinnedItems(current)
    }

    /**
     * Move a pinned item to a grid cell (v0.1.10, item 4): the tile
     * snaps to the column (row 0 in the Showroom row; the Essential
     * 2×2 grid's row otherwise); if another pinned tile's span
     * covers that column the two SWAP cells — nothing else moves,
     * nothing packs into gaps. [position] is renumbered in reading
     * order (row, then column) so order-based code keeps working.
     */
    suspend fun movePinnedItemToGrid(packageName: String, newCol: Int, newRow: Int = 0, newPage: Int = -1) {
        val currentWidgets = homeWidgets.first()
        val currentPinned = pinnedItems.first()
        val pageCount = homePages.first().size
        val (nextWidgets, nextPinned) = movePinnedItemInLayout(
            widgets = currentWidgets,
            pinned = currentPinned,
            pageCount = pageCount,
            packageName = packageName,
            newCol = newCol,
            newRow = newRow,
            newPage = newPage
        )
        setHomeLayout(
            widgets = nextWidgets.takeIf { it != currentWidgets },
            pinned = nextPinned.takeIf { it != currentPinned } ?: nextPinned
        )
    }

    /** Resize a pinned item (S / M / L). */
    suspend fun resizePinnedItem(packageName: String, size: TileSize) {
        val currentWidgets = homeWidgets.first()
        val currentPinned = pinnedItems.first()
        val pageCount = homePages.first().size
        val (nextWidgets, nextPinned) = resizePinnedItemInLayout(
            widgets = currentWidgets,
            pinned = currentPinned,
            pageCount = pageCount,
            packageName = packageName,
            size = size
        )
        setHomeLayout(
            widgets = nextWidgets.takeIf { it != currentWidgets },
            pinned = nextPinned.takeIf { it != currentPinned }
        )
    }

    private suspend fun setHomeLayout(
        widgets: List<HomeWidget>? = null,
        pinned: List<PinnedItem>? = null
    ) {
        if (widgets == null && pinned == null) return
        context.launcherDataStore.edit { prefs ->
            widgets?.let { list ->
                val quantized = list.map { it.copy(size = it.size.boxQuantized()) }
                prefs[homeWidgetsKey] = json.encodeToString(quantized)
            }
            pinned?.let { list ->
                val quantized = list.map { it.copy(size = it.size.boxQuantized()) }
                prefs[pinnedItemsKey] = json.encodeToString(quantized)
            }
        }
    }

    suspend fun setHomeWidgets(items: List<HomeWidget>) {
        // v0.1.11: sizes are stored box-quantized (whole boxes only).
        val quantized = items.map { it.copy(size = it.size.boxQuantized()) }
        context.launcherDataStore.edit { it[homeWidgetsKey] = json.encodeToString(quantized) }
    }

    /** Snapshot of the live home arrangement, used when switching theme layouts. */
    suspend fun captureHomeLayout(): Triple<String, String, String> {
        val prefs = context.launcherDataStore.data.first()
        return Triple(
            prefs[homeWidgetsKey] ?: "[]",
            prefs[homePagesKey] ?: "",
            prefs[homeLayoutModeKey] ?: HomeLayoutMode.SCROLL_DOWN.name,
        )
    }

    suspend fun restoreHomeLayout(widgetsJson: String, pagesJson: String, layoutMode: String) {
        context.launcherDataStore.edit { prefs ->
            prefs[homeWidgetsKey] = widgetsJson
            if (pagesJson.isNotBlank()) prefs[homePagesKey] = pagesJson
            prefs[homeLayoutModeKey] = layoutMode
        }
    }

    /**
     * Make a home layout safe to persist, whatever produced it (the
     * placement preview, a template, an older build): every tile's
     * page is clamped to a page that exists, its column is clamped
     * so the whole footprint fits the grid, rows never go negative,
     * and no two placed tiles on a page overlap — later tiles are
     * pushed straight down below whatever they collided with, the
     * same reflow the preview shows. [priorityWidgetId] (the tile
     * just added) keeps its exact cell and everything else moves.
     * Unplaced tiles (-1) stay unplaced. Idempotent: a healthy
     * layout comes back unchanged.
     */
    private fun sanitizeHomeTiles(
        widgets: List<HomeWidget>,
        pinned: List<PinnedItem>,
        pageCount: Int,
        priorityWidgetId: String? = null,
        priorityPinnedPackage: String? = null
    ): Pair<List<HomeWidget>, List<PinnedItem>> =
        sanitizeHomeTilesLayout(widgets, pinned, pageCount, priorityWidgetId, priorityPinnedPackage)

    /**
     * Self-heal a home layout an older build already mangled (e.g.
     * adding a widget in Scroll right / Pages wrote tiles onto a
     * page that does not exist, off the grid, or overlapping):
     * sanitize what is stored and write it back only if it changed,
     * so a healthy layout is never rewritten. Runs on launch.
     */
    suspend fun repairHomeLayout() {
        val pages = homePages.first()
        val widgets = homeWidgets.first()
        val pinned = pinnedItems.first()
        // Home refresh (Chris, Dec 19): Cluster Tune and
        // Storage have no Large size any more. A tile of
        // either type stored taller than the Medium preset
        // (3 square rows, the migration-equivalent Medium)
        // or wider than 8 columns clamps to Medium on load,
        // keeping its cell — the sanitize below re-clamps
        // the column for the new span.
        val clamped = widgets.map { w ->
            if ((w.type == HomeWidgetType.DRIVE_MODES ||
                    w.type == HomeWidgetType.STORAGE) &&
                (w.size.gridRows() > 3 || w.size.spanCols() > 8)
            ) {
                w.copy(size = tileSizeForCells(8, w.size.gridRows().coerceAtMost(3)))
            } else w
        }
        val (fixedWidgets, fixedPinned) = sanitizeHomeTiles(clamped, pinned, pages.size)
        if (fixedWidgets != widgets) setHomeWidgets(fixedWidgets)
        if (fixedPinned != pinned) setPinnedItems(fixedPinned)
    }

    /**
     * Add a home-screen widget / pin. No-op if it is already there: only
     * one clock and one playtime widget, and photos/games/apps dedup by
     * their target.
     */
    suspend fun addHomeWidget(widget: HomeWidget, placement: HomePlacement? = null) {
        val current = homeWidgets.first().toMutableList()
        // The picker can be opened from the add-a-page ghost, whose
        // index is one past the last real page — never persist a
        // tile on a page that does not exist.
        var pageCount = homePages.first().size
        // Scroll right is one continuous canvas: placing into the
        // growth columns past the last page extends the canvas by
        // one page instead of clamping the tile back.
        if (placement?.continuous == true && placement.page >= pageCount) {
            addHomePage(HomePageKind.BLANK)
            pageCount = homePages.first().size
        }
        val targetPage = if (placement?.continuous == true) {
            placement.page.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
        } else {
            widget.page.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
        }
        // One-max types (v0.1.12: JUMP_BACK_IN joins CLOCK and
        // PLAYTIME) — one per PAGE since 0.5.5 pages: the
        // picker enables these entries per page, so a global dedup
        // made Add silently do nothing on page 2+ when the widget
        // already existed on page 1 (Chris, Pages mode).
        // Phase 6 (Dec 19, 2026): RA_NEXT_UNLOCK leaves this
        // list — the dual-source widgets (Next unlock, Points,
        // per-game Achievements) dedup by widget + source below,
        // so each may sit on a page twice, once per source.
        if ((widget.type == HomeWidgetType.CLOCK || widget.type == HomeWidgetType.PLAYTIME ||
                widget.type == HomeWidgetType.JUMP_BACK_IN ||
                widget.type == HomeWidgetType.STORAGE ||
                widget.type == HomeWidgetType.UPDATES ||
                widget.type == HomeWidgetType.BATTERY_FORECAST ||
                widget.type == HomeWidgetType.TODAY_SESSION ||
                widget.type == HomeWidgetType.THERMALS ||
                widget.type == HomeWidgetType.QUICK_TOGGLES ||
                widget.type == HomeWidgetType.RECENT_CAPTURES ||
                widget.type == HomeWidgetType.UP_NEXT ||
                widget.type == HomeWidgetType.PICK_FOR_ME ||
                widget.type == HomeWidgetType.FREE_THIS_WEEK) &&
            current.any { it.type == widget.type && it.page == targetPage }
        ) return
        // Dual-source widgets (phase 6): uniqueness is widget +
        // source on the page (per game + source for the per-game
        // widget) — the second source places freely, a repeat of
        // the same source no-ops.
        val sourceKey = dualSourceKey(widget.type, widget.target)
        if (sourceKey != null &&
            current.any {
                it.page == targetPage && dualSourceKey(it.type, it.target) == sourceKey
            }
        ) return
        if (current.any { it.type == widget.type && it.target == widget.target && it.page == targetPage }) return
        // Picker placement: existing tiles take the cells the live
        // reflow preview showed (pushed down to make room), and the
        // new tile lands exactly where the ghost was. The preview
        // only contains the page being edited, so shifted cells
        // only ever move tiles on that page. Dedup above returns
        // first, so a no-op add never shifts anything.
        // Shifted cells only ever move tiles on the page being
        // edited, and every written cell is clamped onto the grid —
        // a stale or mismatched preview can never shove another
        // page's tiles around or push a tile off-screen.
        val base = if (placement != null) {
            current.map { existing ->
                if (placement.continuous) {
                    // Shifted cells are global canvas columns; a
                    // tile pushed across a page seam changes page.
                    placement.shiftedWidgets[existing.id]?.let { (gc, r) ->
                        existing.copy(
                            page = (gc / HOME_GRID_COLUMNS).coerceIn(0, (pageCount - 1).coerceAtLeast(0)),
                            gridCol = clampGridCol(gc % HOME_GRID_COLUMNS, existing.size.spanCols()),
                            gridRow = r.coerceAtLeast(0)
                        )
                    } ?: existing
                } else if (existing.page != targetPage) existing
                else placement.shiftedWidgets[existing.id]?.let { (c, r) ->
                    existing.copy(
                        gridCol = clampGridCol(c, existing.size.spanCols()),
                        gridRow = r.coerceAtLeast(0)
                    )
                } ?: existing
            }
        } else current
        // Same widget on another page would reuse its id (clock,
        // favorites, game-...): ids must stay unique or layout
        // bookkeeping keyed by id conflates the copies.
        val uniqueWidget = if (current.any { it.id == widget.id }) {
            widget.copy(id = "${widget.id}-p$targetPage-${System.currentTimeMillis()}")
        } else widget
        val placed = when {
            placement != null -> uniqueWidget.copy(
                position = base.size, page = targetPage,
                gridCol = clampGridCol(placement.col, widget.size.spanCols()),
                gridRow = placement.row.coerceAtLeast(0)
            )
            widget.gridCol >= 0 && widget.gridRow >= 0 ->
                uniqueWidget.copy(position = base.size, page = targetPage)
            else -> {
                val bottomRow = base.filter { it.page == targetPage }.maxOfOrNull {
                    if (it.gridRow >= 0) it.gridRow + it.size.gridRows() else 0
                } ?: 0
                uniqueWidget.copy(position = base.size, page = targetPage, gridCol = 0, gridRow = bottomRow)
            }
        }
        val pinnedCurrent = pinnedItems.first()
        val pinnedBase = if (placement != null && placement.shiftedPinned.isNotEmpty()) {
            pinnedCurrent.map { item ->
                if (placement.continuous) {
                    placement.shiftedPinned[item.packageName]?.let { (gc, r) ->
                        item.copy(
                            page = (gc / HOME_GRID_COLUMNS).coerceIn(0, (pageCount - 1).coerceAtLeast(0)),
                            gridCol = clampGridCol(gc % HOME_GRID_COLUMNS, item.size.spanCols()),
                            gridRow = r.coerceAtLeast(0)
                        )
                    } ?: item
                } else if (item.page != targetPage) item
                else placement.shiftedPinned[item.packageName]?.let { (c, r) ->
                    item.copy(
                        gridCol = clampGridCol(c, item.size.spanCols()),
                        gridRow = r.coerceAtLeast(0)
                    )
                } ?: item
            }
        } else pinnedCurrent
        // Final guard: whatever the preview claimed, the layout
        // that gets persisted has no overlaps, nothing off-grid,
        // and the new tile exactly where the ghost was.
        val (safeWidgets, safePinned) = sanitizeHomeTiles(
            base + placed, pinnedBase, pageCount, priorityWidgetId = placed.id
        )
        if (safePinned != pinnedCurrent) {
            setPinnedItems(
                safePinned.sortedWith(compareBy({ it.page }, { it.gridRow }, { it.gridCol }, { it.position }))
                    .mapIndexed { i, item -> item.copy(position = i) }
            )
        }
        setHomeWidgets(
            if (placement != null) {
                safeWidgets.sortedWith(compareBy({ it.page }, { it.gridRow }, { it.gridCol }, { it.position }))
                    .mapIndexed { i, w -> w.copy(position = i) }
            } else safeWidgets
        )
    }

    /** Remove a home-screen widget / pin. */
    suspend fun removeHomeWidget(id: String) {
        val current = homeWidgets.first()
            .filterNot { it.id == id }
            .mapIndexed { index, item -> item.copy(position = index) }
        setHomeWidgets(current)
    }

    /**
     * Move a home-screen widget to a grid cell (v0.1.10, item 4):
     * the tile snaps to (col, row); if another widget's footprint
     * covers the target cell the two SWAP cells — nothing else
     * moves, nothing packs into gaps, and an empty cell just stays
     * empty. [position] is renumbered in reading order (row, then
     * column) so order-based code keeps working.
     */
    suspend fun moveHomeWidgetToGrid(id: String, newCol: Int, newRow: Int, newPage: Int = -1) {
        val currentWidgets = homeWidgets.first()
        val currentPinned = pinnedItems.first()
        val pageCount = homePages.first().size
        val (nextWidgets, nextPinned) = moveHomeWidgetInLayout(
            widgets = currentWidgets,
            pinned = currentPinned,
            pageCount = pageCount,
            id = id,
            newCol = newCol,
            newRow = newRow,
            newPage = newPage
        )
        setHomeLayout(
            widgets = nextWidgets.takeIf { it != currentWidgets } ?: nextWidgets,
            pinned = nextPinned.takeIf { it != currentPinned }
        )
    }

    /** Resize a home-screen widget (S / M / L). */
    suspend fun resizeHomeWidget(id: String, size: TileSize) {
        val currentWidgets = homeWidgets.first()
        val currentPinned = pinnedItems.first()
        val pageCount = homePages.first().size
        val (nextWidgets, nextPinned) = resizeHomeWidgetInLayout(
            widgets = currentWidgets,
            pinned = currentPinned,
            pageCount = pageCount,
            id = id,
            size = size
        )
        setHomeLayout(
            widgets = nextWidgets.takeIf { it != currentWidgets },
            pinned = nextPinned.takeIf { it != currentPinned }
        )
    }

    /**
     * Move a home-screen widget to another page (home refresh,
     * Dec 19: Y menu "Move to page"). The tile lands on the
     * first genuinely free cell on the target page (row-major
     * scan against every widget and pinned app already there),
     * so nothing on the target page is shoved around; the
     * sanitize pass with the moved tile as priority is the
     * final no-overlap guard, exactly like an add.
     */
    suspend fun moveHomeWidgetToPage(id: String, page: Int) {
        val pages = homePages.first()
        val targetPage = page.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
        val widgets = homeWidgets.first()
        val widget = widgets.firstOrNull { it.id == id } ?: return
        if (widget.page == targetPage) return
        val pinned = pinnedItems.first()
        val span = widget.size.spanCols()
        val rows = widget.size.gridRows()
        val occupied = mutableSetOf<Pair<Int, Int>>()
        fun occupy(col: Int, row: Int, s: Int, r: Int) {
            for (c in col until col + s) for (rr in row until row + r) occupied += c to rr
        }
        widgets.filter { it.page == targetPage && it.id != id && it.gridCol >= 0 && it.gridRow >= 0 }
            .forEach { occupy(it.gridCol, it.gridRow, it.size.spanCols(), it.size.gridRows()) }
        pinned.filter { it.page == targetPage && it.gridCol >= 0 && it.gridRow >= 0 }
            .forEach { occupy(it.gridCol, it.gridRow, it.size.spanCols(), it.size.gridRows()) }
        fun footprintFree(col: Int, row: Int): Boolean {
            for (c in col until col + span) for (r in row until row + rows) {
                if ((c to r) in occupied) return false
            }
            return true
        }
        var cell = 0 to 0
        var found = false
        var row = 0
        while (!found && row < 64) {
            for (col in 0..(HOME_GRID_COLUMNS - span).coerceAtLeast(0)) {
                if (footprintFree(col, row)) {
                    cell = col to row
                    found = true
                    break
                }
            }
            row++
        }
        if (!found) {
            val bottom = widgets.filter { it.page == targetPage && it.gridRow >= 0 }
                .maxOfOrNull { it.gridRow + it.size.gridRows() } ?: 0
            cell = 0 to bottom
        }
        val moved = widgets.map {
            if (it.id == id) it.copy(page = targetPage, gridCol = cell.first, gridRow = cell.second)
            else it
        }
        val (safeWidgets, safePinned) = sanitizeHomeTiles(
            moved, pinned, pages.size, priorityWidgetId = id
        )
        if (safePinned != pinned) {
            setPinnedItems(
                safePinned.sortedWith(compareBy({ it.page }, { it.gridRow }, { it.gridCol }, { it.position }))
                    .mapIndexed { i, item -> item.copy(position = i) }
            )
        }
        setHomeWidgets(
            safeWidgets.sortedWith(compareBy({ it.page }, { it.gridRow }, { it.gridCol }, { it.position }))
                .mapIndexed { i, w -> w.copy(position = i) }
        )
    }

    /** Remember which emulator launches a given game. */
    suspend fun setEmulatorForGame(gameId: String, emulator: String) {
        val current = emulatorChoices.first().toMutableMap()
        current[gameId] = emulator
        context.launcherDataStore.edit { it[emulatorChoicesKey] = json.encodeToString(current) }
    }

    /** Clear a game's remembered emulator override — it goes back to the console default. */
    suspend fun clearEmulatorForGame(gameId: String) {
        val current = emulatorChoices.first().toMutableMap()
        if (current.remove(gameId) == null) return
        context.launcherDataStore.edit { it[emulatorChoicesKey] = json.encodeToString(current) }
    }

    /**
     * Link a ROM folder for one console (SAF tree URI string).
     * ADDS the folder to the console's folder list (v0.1.6) — a
     * console can draw games from more than one folder, and folders
     * can live anywhere the picker reaches (internal, SD, SSD).
     * Linking the same folder twice is a no-op.
     */
    suspend fun addRomFolder(system: GameSystem, treeUriString: String) {
        val current = romFolders.first().toMutableMap()
        val folders = current[system.name].orEmpty().toMutableList()
        if (treeUriString !in folders) folders.add(treeUriString)
        current[system.name] = folders
        context.launcherDataStore.edit { it[romFoldersKey] = json.encodeToString(current) }
    }

    /**
     * Replace one linked folder with another (v0.1.6): the Platforms
     * screen's "Change folder" action. If [oldUriString] is not in
     * the list, the new folder is just added.
     */
    suspend fun replaceRomFolder(system: GameSystem, oldUriString: String, treeUriString: String) {
        val current = romFolders.first().toMutableMap()
        val folders = current[system.name].orEmpty().toMutableList()
        val index = folders.indexOf(oldUriString)
        if (index >= 0) folders[index] = treeUriString
        else if (treeUriString !in folders) folders.add(treeUriString)
        current[system.name] = folders
        context.launcherDataStore.edit { it[romFoldersKey] = json.encodeToString(current) }
    }

    /**
     * Unlink ONE folder from a console (v0.1.6). The console's other
     * folders keep working; games from the removed folder disappear
     * on the next rescan, and a console with no games anywhere stops
     * showing in the Games tab (existing rule).
     * If the removed folder was the parent folder's match for this
     * system, the system is marked parent-unlinked so the next
     * rescan does not silently re-add a folder the user deliberately
     * removed.
     */
    suspend fun removeRomFolder(system: GameSystem, treeUriString: String) {
        val current = romFolders.first().toMutableMap()
        val folders = current[system.name].orEmpty().toMutableList()
        if (!folders.remove(treeUriString)) return
        if (folders.isEmpty()) current.remove(system.name) else current[system.name] = folders
        context.launcherDataStore.edit { it[romFoldersKey] = json.encodeToString(current) }
        // Only the parent-contributed entry affects parent
        // bookkeeping: removing an explicit folder leaves the parent
        // match alone.
        val parentUri = parentMatchedFolders.first()[system.name]
        if (parentUri != null && parentUri == treeUriString) {
            val matched = parentMatchedSystems.first().toMutableSet()
            if (matched.remove(system.name)) {
                val unlinked = parentUnlinkedSystems.first().toMutableSet()
                unlinked.add(system.name)
                val matchedFolders = parentMatchedFolders.first().toMutableMap()
                matchedFolders.remove(system.name)
                context.launcherDataStore.edit {
                    it[parentMatchedSystemsKey] = json.encodeToString(matched.toList())
                    it[parentUnlinkedSystemsKey] = json.encodeToString(unlinked.toList())
                    it[parentMatchedFoldersKey] = json.encodeToString(matchedFolders)
                }
            }
        }
    }

    /** Systems the user deliberately unlinked from the parent folder (never re-added by a rescan). */
    val parentUnlinkedSystems: Flow<Set<String>> = context.launcherDataStore.data.map { prefs ->
        prefs[parentUnlinkedSystemsKey]?.let {
            runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
        }?.toSet() ?: emptySet()
    }

    /**
     * The parent folder's current match per system (system name →
     * child folder URI), as synced by [syncParentFolderMatches].
     * Lets the sync tell the parent's entry apart from explicit
     * folders in the same system's list.
     */
    val parentMatchedFolders: Flow<Map<String, String>> =
        context.launcherDataStore.data.map { prefs ->
            prefs[parentMatchedFoldersKey]?.let {
                runCatching { json.decodeFromString<Map<String, String>>(it) }.getOrNull()
            } ?: emptyMap()
        }

    /**
     * Rich scraped metadata per game (v0.1.6): game id → [GameMetadata].
     * Fetched alongside artwork during a scrape; shown on the game's
     * detail sheet. Fields stay null when their source had nothing.
     */
    val gameMetadata: Flow<Map<String, GameMetadata>> =
        context.launcherDataStore.data.map { prefs ->
            prefs[gameMetadataKey]?.let {
                runCatching { json.decodeFromString<Map<String, GameMetadata>>(it) }.getOrNull()
            } ?: emptyMap()
        }

    suspend fun setGameMetadata(gameId: String, metadata: GameMetadata) {
        val current = gameMetadata.first().toMutableMap()
        current[gameId] = metadata
        context.launcherDataStore.edit { it[gameMetadataKey] = json.encodeToString(current) }
        // 0.5.0: write-through to Rift Launcher/ScreenScraperDB (or Metadata).
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            MetadataDiskCache.write(context, gameId, metadata)
            // B76: the box spine lands in ScreenScraperDB/Spines alongside the rest of the ScreenScraper files.
            metadata.spineUrl?.let { runCatching { SpineArt.location(context, it) } }
        }
    }

    /** Games-tab grid columns (3–8). */
    suspend fun setGamesGridColumns(columns: Int) {
        context.launcherDataStore.edit { it[gamesGridColumnsKey] = columns.coerceIn(3, 8) }
    }

    /**
     * Set (or clear, with null) a manual category override for one app.
     * Null clears the override and the app goes back to auto-categorization.
     */
    suspend fun setAppCategory(packageName: String, category: AppCategory?) {
        val current = appCategoryOverrides.first().mapValues { it.value.name }.toMutableMap()
        if (category == null) current.remove(packageName) else current[packageName] = category.name
        context.launcherDataStore.edit {
            it[appCategoryOverridesKey] = json.encodeToString(current)
        }
    }

    /**
     * Link one big parent ROM folder (v0.1.2): the folder's subfolders are
     * matched to systems by name ([RomScanner.matchSubfolders]) and each
     * match becomes one of that system's linked folders — alongside any
     * explicitly linked folders (v0.1.6: a system can have both).
     * Re-linking the parent clears the parent-unlinked exclusions, so
     * a fresh link starts clean. A rescan afterwards picks the games up.
     */
    suspend fun setParentRomFolder(treeUriString: String) {
        context.launcherDataStore.edit {
            it[parentRomFolderKey] = treeUriString
            it[parentUnlinkedSystemsKey] = json.encodeToString(emptyList<String>())
        }
        syncParentFolderMatches()
    }

    /**
     * Unlink the parent ROM folder. Folders it contributed are unlinked
     * too; explicitly linked folders stay.
     */
    suspend fun removeParentRomFolder() {
        val matchedFolders = parentMatchedFolders.first()
        if (matchedFolders.isNotEmpty()) {
            val current = romFolders.first().toMutableMap()
            matchedFolders.forEach { (systemName, parentUri) ->
                val folders = current[systemName].orEmpty().toMutableList()
                folders.remove(parentUri)
                if (folders.isEmpty()) current.remove(systemName) else current[systemName] = folders
            }
            context.launcherDataStore.edit { it[romFoldersKey] = json.encodeToString(current) }
        }
        context.launcherDataStore.edit {
            it.remove(parentRomFolderKey)
            it[parentMatchedSystemsKey] = json.encodeToString(emptyList<String>())
            it[parentUnlinkedSystemsKey] = json.encodeToString(emptyList<String>())
            it[parentMatchedFoldersKey] = json.encodeToString(emptyMap<String, String>())
        }
    }

    /**
     * Re-matches the parent folder's subfolders to systems and syncs
     * [romFolders] for the systems the parent manages: new matches are
     * added (alongside any explicit folders), renamed/moved subfolders
     * are updated, and subfolders that disappeared are unlinked.
     * Systems the user deliberately unlinked from the parent
     * ([parentUnlinkedSystems]) are never re-added. Returns the
     * current matches (system → child folder URI) for [rescanRoms],
     * or null when the parent folder could not be read at all — in
     * that case NOTHING is written: the saved link, the matched
     * folders and the library all stay exactly as they were, so a
     * boot-time scan that runs before the SD card mounts can no
     * longer wipe the library and force a relink. An empty match
     * result while systems were previously matched is treated the
     * same way (a provider that answers before the volume is ready
     * can report an empty folder); deliberately emptying the folder
     * is handled by unlinking it in Settings.
     * Runs on Dispatchers.IO.
     */
    suspend fun syncParentFolderMatches(): Map<GameSystem, String>? = withContext(Dispatchers.IO) {
        val parentUriString = parentRomFolder.first() ?: return@withContext emptyMap()
        val treeUri = runCatching { Uri.parse(parentUriString) }.getOrNull()
            ?: return@withContext emptyMap()
        val matchLists = RomScanner.matchSubfolderLists(context, treeUri)
            ?: return@withContext null
        val matches = matchLists.mapValues { it.value.first() }
        val oldMatchedFolders = parentMatchedFolders.first().toMutableMap()
        if (matches.isEmpty() && oldMatchedFolders.isNotEmpty()) {
            return@withContext null
        }
        val currentFolders = romFolders.first().toMutableMap()
        val matched = oldMatchedFolders.keys.toMutableSet()
        val unlinked = parentUnlinkedSystems.first()
        var changed = false
        // Previously parent-managed systems the parent no longer
        // matches: drop the parent entry, keep explicit folders.
        for ((systemName, oldUri) in oldMatchedFolders) {
            if (matches.keys.none { it.name == systemName }) {
                val folders = currentFolders[systemName].orEmpty().toMutableList()
                if (folders.remove(oldUri)) {
                    if (folders.isEmpty()) currentFolders.remove(systemName)
                    else currentFolders[systemName] = folders
                    changed = true
                }
                matched.remove(systemName)
            }
        }
        // Current matches: add new ones, update renamed/moved ones.
        // Switch keeps every matching folder so a Switch 2 folder
        // beside the Switch folder stays linked to the same console.
        for ((system, childUris) in matchLists) {
            if (system.name in unlinked) continue
            val childUriString = childUris.first()
            val oldUri = oldMatchedFolders[system.name]
            val folders = currentFolders[system.name].orEmpty().toMutableList()
            if (oldUri != null && oldUri != childUriString) {
                val index = folders.indexOf(oldUri)
                if (index >= 0) folders[index] = childUriString
                else if (childUriString !in folders) folders.add(childUriString)
                changed = true
            } else if (oldUri == null && childUriString !in folders) {
                folders.add(childUriString)
                changed = true
            }
            for (extra in childUris.drop(1)) {
                if (extra !in folders) {
                    folders.add(extra)
                    changed = true
                }
            }
            if (folders.isNotEmpty()) currentFolders[system.name] = folders
            matched.add(system.name)
        }
        val newMatchedFolders = matches
            .filterKeys { it.name in matched }
            .entries.associate { it.key.name to it.value }
        if (changed) {
            context.launcherDataStore.edit {
                it[romFoldersKey] = json.encodeToString(currentFolders)
                it[parentMatchedSystemsKey] = json.encodeToString(matched.toList())
                it[parentMatchedFoldersKey] = json.encodeToString(newMatchedFolders)
            }
        }
        matches
    }

    /**
     * Re-scans every linked ROM folder and persists the results.
     * Runs on Dispatchers.IO — call from a coroutine. Returns the games found,
     * or null when the parent ROM folder could not be read (storage
     * not mounted yet): the rescan is aborted and the previously
     * scanned library is kept untouched, so the caller can retry
     * once storage is ready instead of showing an empty library.
     * A folder that fails to scan (permission revoked, drive unplugged)
     * contributes nothing instead of failing the whole rescan.
     * The parent folder's subfolders are re-matched first, so a renamed
     * or newly added subfolder is picked up by the rescan.
     *
     * v0.1.4 (parent-folder deep scan): a folder the parent folder
     * matched is scanned one level deeper THROUGH the granted parent
     * tree URI, starting at the console subfolder's document id — the
     * game files inside the matched subfolder are enumerated, so
     * linking just the parent folder is enough for games to appear.
     * The derived child tree URI alone did not yield games in v0.1.3
     * (the scan stopped at detecting the subfolders), so the parent
     * URI is the primary path; the child URI is tried only if it
     * finds nothing. An explicitly linked per-console folder always
     * wins: it is never in [parentMatchedSystems], so it scans
     * through its own tree URI as before.
     */
    suspend fun rescanRoms(): List<GameEntry>? = withContext(Dispatchers.IO) {
        val matches = syncParentFolderMatches() ?: return@withContext null
        val folders = romFolders.first()
        val parentTreeUri = parentRomFolder.first()?.let {
            runCatching { Uri.parse(it) }.getOrNull()
        }
        val all = mutableListOf<GameEntry>()
        for ((systemName, treeUriStrings) in folders) {
            val system = runCatching { GameSystem.valueOf(systemName) }.getOrNull()
                ?: continue
            if (!system.isRomSystem) continue
            for (treeUriString in treeUriStrings) {
                val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: continue
                val parentManaged = parentTreeUri != null && (
                    matches[system] == treeUriString ||
                        (system.name in parentMatchedSystems.first() &&
                            treeUriString in folders[system.name].orEmpty())
                    )
                val found = if (parentManaged) {
                    // Parent-managed: scan inside the matched console
                    // subfolder, through the granted parent tree URI.
                    val childDocId = runCatching {
                        DocumentsContract.getTreeDocumentId(treeUri)
                    }.getOrNull()
                    val viaParent = if (childDocId != null) {
                        RomScanner.scanFolder(context, parentTreeUri, system, startDocumentId = childDocId)
                    } else {
                        emptyList()
                    }
                    // Fall back to the derived child tree URI if the
                    // parent-URI scan found nothing (never both — a game
                    // must not appear twice).
                    if (viaParent.isEmpty()) RomScanner.scanFolder(context, treeUri, system) else viaParent
                } else {
                    RomScanner.scanFolder(context, treeUri, system)
                }
                all += found
            }
        }
        // Dedupe by game id: the same file reached through two trees
        // (e.g. the parent folder and an explicit link to the same
        // subfolder) carries the same document id, so it must appear
        // once. Different files keep their own entries.
        val deduped = all.distinctBy { it.id }
        val sorted = deduped.sortedWith(compareBy({ it.system.ordinal }, { it.title.lowercase() }))
        context.launcherDataStore.edit { prefs ->
            prefs[scannedGamesKey] = json.encodeToString(sorted)
            // v0.4.5 (wave 1): stamp first-seen for new ids only, so
            // "Recently Added" survives rescans. Never rewrites an
            // existing stamp.
            val seen = prefs[gameFirstSeenKey]?.let {
                runCatching { json.decodeFromString<Map<String, Long>>(it) }.getOrNull()
            }?.toMutableMap() ?: mutableMapOf()
            val now = System.currentTimeMillis()
            var changed = false
            for (game in sorted) {
                if (game.id !in seen) { seen[game.id] = now; changed = true }
            }
            if (changed) prefs[gameFirstSeenKey] = json.encodeToString(seen)
        }
        sorted
    }

    /** Set (or clear, with null) a game's drive mode — applied when that game launches. */
    suspend fun setGameDriveMode(gameId: String, mode: ClusterTune.DriveMode?) {
        val current = gameDriveModes.first()
            .mapValues { it.value.name }.toMutableMap()
        if (mode == null) current.remove(gameId) else current[gameId] = mode.name
        context.launcherDataStore.edit { it[gameDriveModesKey] = json.encodeToString(current) }
    }

    /** Per-game fan mode: game id → GameFanMode. Absent = follow the global fan mode. */
    val gameFanModes: Flow<Map<String, GameFanMode>> =
        context.launcherDataStore.data.map { prefs ->
            prefs[gameFanModesKey]?.let {
                runCatching { json.decodeFromString<Map<String, String>>(it) }.getOrNull()
            }?.mapNotNull { (gameId, modeName) ->
                GameFanMode.ofName(modeName)?.let { gameId to it }
            }?.toMap() ?: emptyMap()
        }

    /** Set (or clear, with null) a game's fan mode — applied when that game launches. */
    suspend fun setGameFanMode(gameId: String, mode: GameFanMode?) {
        val current = gameFanModes.first()
            .mapValues { it.value.name }.toMutableMap()
        if (mode == null) current.remove(gameId) else current[gameId] = mode.name
        context.launcherDataStore.edit { it[gameFanModesKey] = json.encodeToString(current) }
    }

    /** Game ids manually marked as beaten (v0.4.5, wave 1 — the honest "beaten", see Milestones). */
    val beatenGameIds: Flow<Set<String>> = context.launcherDataStore.data.map { prefs ->
        prefs[beatenGamesKey]?.let {
            runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
        }?.toSet() ?: emptySet()
    }

    /** Mark (or unmark) a game as beaten. */
    suspend fun setGameBeaten(gameId: String, beaten: Boolean) {
        val current = beatenGameIds.first().toMutableSet()
        if (beaten) current.add(gameId) else current.remove(gameId)
        context.launcherDataStore.edit { it[beatenGamesKey] = json.encodeToString(current.toList()) }
    }

    /** User-created playlists (v0.4.5, wave 1). Auto-collections are computed live, not stored. */
    val playlists: Flow<List<Playlist>> = context.launcherDataStore.data.map { prefs ->
        prefs[playlistsKey]?.let {
            runCatching { json.decodeFromString<List<Playlist>>(it) }.getOrNull()
        } ?: emptyList()
    }

    private fun Preferences.storedPlaylists(): List<Playlist> =
        this[playlistsKey]?.let {
            runCatching { json.decodeFromString<List<Playlist>>(it) }.getOrNull()
        } ?: emptyList()

    /** Create a playlist and return it. Names are trimmed; blank names are rejected by the caller. */
    suspend fun addPlaylist(name: String): Playlist {
        val playlist = Playlist(
            id = "pl-${System.currentTimeMillis()}-${(0..9999).random()}",
            name = name.trim(),
            createdEpochMs = System.currentTimeMillis()
        )
        context.launcherDataStore.edit { prefs ->
            prefs[playlistsKey] = json.encodeToString(prefs.storedPlaylists() + playlist)
        }
        return playlist
    }

    /**
     * Create a playlist that already contains [gameId]. Duplicate names
     * are compared case-insensitively inside the same DataStore write.
     */
    suspend fun createPlaylistWithGame(name: String, gameId: String): CreatePlaylistOutcome {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return CreatePlaylistOutcome.Failed
        var created: Playlist? = null
        var duplicate: Playlist? = null
        context.launcherDataStore.edit { prefs ->
            val current = prefs.storedPlaylists()
            val hit = current.firstOrNull { it.name.trim().equals(trimmed, ignoreCase = true) }
            if (hit != null) {
                duplicate = hit
                return@edit
            }
            val playlist = Playlist(
                id = "pl-${System.currentTimeMillis()}-${(0..9999).random()}",
                name = trimmed,
                gameIds = listOf(gameId),
                createdEpochMs = System.currentTimeMillis(),
            )
            created = playlist
            prefs[playlistsKey] = json.encodeToString(current + playlist)
        }
        duplicate?.let { return CreatePlaylistOutcome.Duplicate(it) }
        created?.let { return CreatePlaylistOutcome.Created(it) }
        return CreatePlaylistOutcome.Failed
    }

    suspend fun renamePlaylist(playlistId: String, name: String) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs.storedPlaylists().map {
                if (it.id == playlistId) it.copy(name = name.trim()) else it
            }
            prefs[playlistsKey] = json.encodeToString(current)
        }
    }

    suspend fun deletePlaylist(playlistId: String) {
        context.launcherDataStore.edit { prefs ->
            prefs[playlistsKey] = json.encodeToString(prefs.storedPlaylists().filterNot { it.id == playlistId })
        }
    }

    /** Add a game to a playlist (no-op when already there). Returns false when the playlist is gone. */
    suspend fun addGameToPlaylist(playlistId: String, gameId: String): Boolean {
        var found = false
        context.launcherDataStore.edit { prefs ->
            val current = prefs.storedPlaylists()
            if (current.none { it.id == playlistId }) return@edit
            found = true
            val updated = current.map {
                if (it.id == playlistId && gameId !in it.gameIds) it.copy(gameIds = it.gameIds + gameId) else it
            }
            prefs[playlistsKey] = json.encodeToString(updated)
        }
        return found
    }

    suspend fun removeGameFromPlaylist(playlistId: String, gameId: String) {
        context.launcherDataStore.edit { prefs ->
            val updated = prefs.storedPlaylists().map {
                if (it.id == playlistId) it.copy(gameIds = it.gameIds - gameId) else it
            }
            prefs[playlistsKey] = json.encodeToString(updated)
        }
    }

    /** Epoch ms each game id was first seen in a scan (v0.4.5 — "Recently Added"). */
    val gameFirstSeen: Flow<Map<String, Long>> = context.launcherDataStore.data.map { prefs ->
        prefs[gameFirstSeenKey]?.let {
            runCatching { json.decodeFromString<Map<String, Long>>(it) }.getOrNull()
        } ?: emptyMap()
    }

    /** 0.6.0 milestones: the local-day play ledger behind streaks and day milestones. */
    val dayLedger: Flow<Map<Long, DayLedger>> = context.launcherDataStore.data.map { prefs ->
        prefs[dayLedgerKey]?.let {
            runCatching { json.decodeFromString<Map<Long, DayLedger>>(it) }.getOrNull()
        } ?: emptyMap()
    }

    /** 0.6.0 milestones: session-event milestone ids earned so far. */
    val milestoneEventFlags: Flow<Set<String>> = context.launcherDataStore.data.map { prefs ->
        prefs[milestoneEventsKey]?.let {
            runCatching { json.decodeFromString<Set<String>>(it) }.getOrNull()
        } ?: emptySet()
    }

    /** 0.6.0 milestones: game ids that earned Comeback Kid. */
    val comebackGameIds: Flow<Set<String>> = context.launcherDataStore.data.map { prefs ->
        prefs[comebackGamesKey]?.let {
            runCatching { json.decodeFromString<Set<String>>(it) }.getOrNull()
        } ?: emptySet()
    }

    /** 0.6.0 milestones: seasons played in (Season Pass). */
    val milestoneSeasons: Flow<Set<Int>> = context.launcherDataStore.data.map { prefs ->
        prefs[milestoneSeasonsKey]?.let {
            runCatching { json.decodeFromString<Set<Int>>(it) }.getOrNull()
        } ?: emptySet()
    }

    /** 0.6.0 milestones: cumulative Night Owl / Early Bird window minutes by milestone id. */
    val milestoneWindowMinutes: Flow<Map<String, Int>> = context.launcherDataStore.data.map { prefs ->
        prefs[milestoneWindowMinutesKey]?.let {
            runCatching { json.decodeFromString<Map<String, Int>>(it) }.getOrNull()
        } ?: emptyMap()
    }

    /** 0.6.0 milestones: games with user-picked custom art (Cover Artist). */
    val customArtGameIds: Flow<Set<String>> = context.launcherDataStore.data.map { prefs ->
        prefs[customArtGamesKey]?.let {
            runCatching { json.decodeFromString<Set<String>>(it) }.getOrNull()
        } ?: emptySet()
    }

    /** 0.6.0 milestones: when milestone tracking started on this device. */
    val milestoneTrackingStartMs: Flow<Long> = context.launcherDataStore.data.map { prefs ->
        prefs[milestoneTrackingStartKey] ?: 0L
    }

    /**
     * 0.6.0 milestones: one-time tracking seed — stamps the
     * tracking-start time, seeds the day ledger from the legacy
     * played days (seeded days qualify for streaks so a live
     * streak never breaks because of the update), and seeds
     * season flags from the provable played-days window.
     * Idempotent; safe to call on every launch.
     */
    suspend fun ensureMilestoneTracking() {
        val prefs = context.launcherDataStore.data.first()
        if (prefs[milestoneTrackingStartKey] != null) return
        val now = System.currentTimeMillis()
        val legacyDays = playtime.first().entries
            .filter { it.key.startsWith("game:") }
            .flatMap { it.value.playedDays }.toSet()
        val seededLedger = DayLedgerMath.seedFromLegacyDays(legacyDays)
        val seededSeasons = legacyDays.map { MilestoneDays.seasonOf(it) }.toSet()
        context.launcherDataStore.edit {
            it[milestoneTrackingStartKey] = now
            if (it[dayLedgerKey] == null) it[dayLedgerKey] = json.encodeToString(seededLedger)
            if (it[milestoneSeasonsKey] == null) it[milestoneSeasonsKey] = json.encodeToString(seededSeasons)
        }
    }

    /** 0.6.0 milestones: record a user-picked artwork choice (Cover Artist). */
    suspend fun recordManualArt(gameId: String) {
        val current = customArtGameIds.first()
        if (gameId in current) return
        context.launcherDataStore.edit {
            it[customArtGamesKey] = json.encodeToString(current + gameId)
        }
    }

    /** Favorite game ids (v0.2.3, bug 48). Persisted only; no view reads it yet. */
    val favoriteGameIds: Flow<Set<String>> = context.launcherDataStore.data.map { prefs ->
        prefs[favoriteGamesKey]?.let {
            runCatching { json.decodeFromString<List<String>>(it) }.getOrNull()
        }?.toSet() ?: emptySet()
    }

    /** Favorite (or unfavorite) a game (v0.2.3, bug 48). */
    suspend fun setGameFavorite(gameId: String, favorite: Boolean) {
        val current = favoriteGameIds.first().toMutableSet()
        if (favorite) current.add(gameId) else current.remove(gameId)
        context.launcherDataStore.edit { it[favoriteGamesKey] = json.encodeToString(current.toList()) }
    }

    val favoriteAppPackages: Flow<Set<String>> = context.launcherDataStore.data.map { prefs ->
        prefs[favoriteAppsKey]?.let {
            runCatching { json.decodeFromString<List<String>>(it).toSet() }.getOrNull()
        } ?: emptySet()
    }

    suspend fun setAppFavorite(packageName: String, favorite: Boolean) {
        val current = favoriteAppPackages.first().toMutableSet()
        if (favorite) current.add(packageName) else current.remove(packageName)
        context.launcherDataStore.edit { it[favoriteAppsKey] = json.encodeToString(current.toList()) }
    }

    /** Hide (or unhide) a game in the library. Hidden games stay in scan results; they are just not shown. */
    suspend fun setGameHidden(gameId: String, hidden: Boolean) {
        val current = hiddenGameIds.first().toMutableSet()
        if (hidden) current.add(gameId) else current.remove(gameId)
        context.launcherDataStore.edit { it[hiddenGamesKey] = json.encodeToString(current.toList()) }
    }

    /**
     * Playtime tracking (v0.1.2): session timing, no special permission.
     * [startPlaySession] is called when the launcher launches a game or
     * app; [endPlaySession] is called when the launcher comes back to the
     * foreground and attributes the elapsed time to that target. The
     * session is persisted, so it survives the launcher process being
     * killed while a game is open. Elapsed time is capped at 12 hours so
     * a stale session (e.g. device off for days) cannot inflate totals.
     * Sessions under a minute add nothing.
     */
    suspend fun startPlaySession(targetKey: String, packageName: String? = null) {
        // v0.3.4: a new launch while a session is still open (e.g. launched
        // from the lock screen or the Y menu without returning home first)
        // closes the old one first instead of silently overwriting it.
        endPlaySession()
        val now = System.currentTimeMillis()
        // Rift Resume: stamp recency at launch. A kept-alive
        // session otherwise ranks by its previous session's
        // stamp until it folds, so Jump back in showed the
        // previous game while this one was running. The
        // pre-stamp value rides on the session so milestone
        // gap detection at fold still measures from the
        // previous session's end.
        val prevStamp = playtime.first()[targetKey]?.lastPlayedEpochMs ?: 0L
        context.launcherDataStore.edit {
            it[activeSessionKey] = json.encodeToString(
                PlaySession(targetKey, now, packageName, prevLastPlayedEpochMs = prevStamp)
            )
        }
        touchLastPlayed(targetKey, now)
        runCatching {
            val games = scannedGames.first()
            val title: String
            val platform: String
            if (targetKey.startsWith("game:")) {
                val game = games.firstOrNull { it.id == targetKey.removePrefix("game:") }
                title = game?.title ?: "Game"
                platform = game?.system?.label ?: "Rift"
            } else {
                title = targetKey.removePrefix("app:").ifBlank { "App" }
                platform = "Android"
            }
            Ochq.onGameLaunched(context, title, platform)
        }
    }

    /**
     * Rift Resume: move [targetKey]'s recency stamp forward to
     * [atMs] without folding anything (see [PlaySessions.touch]).
     * No write when the stamp would not advance.
     */
    suspend fun touchLastPlayed(targetKey: String, atMs: Long) {
        val current = playtime.first()
        val touched = PlaySessions.touch(current[targetKey], atMs)
        if (touched == current[targetKey]) return
        context.launcherDataStore.edit {
            it[playtimeKey] = json.encodeToString(current + (targetKey to touched))
        }
    }

    /** True when the launcher can read Usage access (for accurate foreground time). */
    fun hasUsageAccess(): Boolean = runCatching {
        val ops = context.getSystemService(android.app.AppOpsManager::class.java)
        @Suppress("DEPRECATION")
        ops.checkOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), context.packageName) ==
            android.app.AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    /** Usage events in a window, as plain [PlaySessions.Event]s (empty without Usage access). */
    fun usageEvents(startMs: Long, endMs: Long): List<PlaySessions.Event> = runCatching {
        if (!hasUsageAccess()) return emptyList()
        val usm = context.getSystemService(android.app.usage.UsageStatsManager::class.java)
        val events = usm.queryEvents(startMs, endMs)
        val out = ArrayList<PlaySessions.Event>()
        val e = android.app.usage.UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            if (e.eventType == PlaySessions.RESUMED || e.eventType == PlaySessions.PAUSED ||
                e.eventType == PlaySessions.SCREEN_OFF || e.eventType == PlaySessions.SCREEN_ON
            ) out += PlaySessions.Event(e.eventType, e.timeStamp, e.packageName)
        }
        out
    }.getOrDefault(emptyList())

    /** Last time each of [packages] was in the foreground (Usage access), for Jump back in. */
    fun lastUsedTimes(packages: Collection<String>): Map<String, Long> = runCatching {
        if (!hasUsageAccess() || packages.isEmpty()) return emptyMap()
        val usm = context.getSystemService(android.app.usage.UsageStatsManager::class.java)
        val now = System.currentTimeMillis()
        usm.queryUsageStats(android.app.usage.UsageStatsManager.INTERVAL_BEST, now - 14L * 24 * 3600_000, now)
            .filter { it.packageName in packages && it.lastTimeUsed > 0 }
            .groupBy { it.packageName }
            .mapValues { (_, v) -> v.maxOf { it.lastTimeUsed } }
    }.getOrDefault(emptyMap())

    /**
     * The target key ("game:<id>" / "app:<pkg>") of the play
     * session still open, or null. Read BEFORE [endPlaySession]
     * consumes it — the session-end RA refresh (0.5.6) needs to
     * know which game just closed.
     */
    suspend fun activePlaySessionTarget(): String? {
        val sessionJson = context.launcherDataStore.data.first()[activeSessionKey] ?: return null
        return runCatching { json.decodeFromString<PlaySession>(sessionJson) }.getOrNull()?.targetKey
    }

    /**
     * 0.5.7: the full in-progress [PlaySession] (target, start
     * time, package), or null. The toast overlay's milestone tick
     * reads this to project the running session's milestones
     * mid-game; [activePlaySessionTarget] stays for the
     * session-end RA refresh.
     */
    suspend fun activePlaySession(): PlaySession? {
        val sessionJson = context.launcherDataStore.data.first()[activeSessionKey] ?: return null
        return runCatching { json.decodeFromString<PlaySession>(sessionJson) }.getOrNull()
    }

    /** Rift Resume: rewrite the in-progress session in place (no-op when none). */
    suspend fun updateActiveSession(transform: (PlaySession) -> PlaySession) {
        val session = activePlaySession() ?: return
        context.launcherDataStore.edit {
            it[activeSessionKey] = json.encodeToString(transform(session))
        }
    }

    /** Rift Resume: the user is back in Rift with the game still running. */
    suspend fun markSessionSuspended(nowMs: Long = System.currentTimeMillis()) {
        val session = activePlaySession() ?: return
        updateActiveSession { s ->
            if (s.suspendedAtEpochMs > 0) s else s.copy(suspendedAtEpochMs = nowMs)
        }
        // Keep recency honest while the session stays open:
        // stamp from the session's start (never past it), so
        // recency consumers rank the running game first
        // without claiming play after the suspend.
        touchLastPlayed(session.targetKey, session.startedEpochMs)
    }

    /** Rift Resume: a resume attempt is sending the user back into the game. */
    suspend fun markSessionResumed(nowMs: Long = System.currentTimeMillis()) {
        updateActiveSession { s ->
            val suspendedSpan = if (s.suspendedAtEpochMs > 0) {
                (nowMs - s.suspendedAtEpochMs).coerceAtLeast(0)
            } else 0L
            s.copy(
                suspendedAtEpochMs = 0,
                suspendedTotalMs = s.suspendedTotalMs + suspendedSpan,
                resumeCount = s.resumeCount + 1,
                lastResumedEpochMs = nowMs,
            )
        }
    }

    /**
     * Rift Resume: usage events WITH activity class names
     * (RESUMED / PAUSED / STOPPED / DESTROYED), for game-class
     * resolution, liveness, and cold-start checks. Empty without
     * Usage access. The playtime path keeps [usageEvents] so its
     * measured-time behavior is unchanged.
     */
    fun usageClassEvents(startMs: Long, endMs: Long): List<PlaySessions.Event> = runCatching {
        if (!hasUsageAccess()) return emptyList()
        val usm = context.getSystemService(android.app.usage.UsageStatsManager::class.java)
        val events = usm.queryEvents(startMs, endMs)
        val out = ArrayList<PlaySessions.Event>()
        val e = android.app.usage.UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            if (e.eventType == PlaySessions.RESUMED || e.eventType == PlaySessions.PAUSED ||
                e.eventType == PlaySessions.STOPPED || e.eventType == PlaySessions.DESTROYED
            ) {
                out += PlaySessions.Event(e.eventType, e.timeStamp, e.packageName, e.className)
            }
        }
        out
    }.getOrDefault(emptyList())

    /** Rift Resume: the package's launcher (frontend) activity class, if any. */
    fun frontendClass(packageName: String): String? =
        context.packageManager.getLaunchIntentForPackage(packageName)?.component?.className

    /**
     * Rift Resume: resolve + persist the session's game/frontend
     * activity classes from UsageStats. Safe to call repeatedly;
     * returns the (possibly updated) session.
     */
    suspend fun resolveAndPersistSessionClasses(session: PlaySession): PlaySession {
        val pkg = session.packageName ?: return session
        val frontend = session.frontendClass ?: frontendClass(pkg)
        // Always re-resolve: the launch-time read can record a
        // splash activity before its handoff destroy lands in
        // UsageStats. Re-resolving at regain heals the recorded
        // class before liveness judges it.
        val events = usageClassEvents(session.startedEpochMs - 60_000, System.currentTimeMillis())
        val gameClass = ResumeLogic.resolveGameClass(events, pkg, frontend, session.startedEpochMs)
            ?: session.gameActivityClass
        if (frontend == session.frontendClass && gameClass == session.gameActivityClass) return session
        val updated = session.copy(frontendClass = frontend, gameActivityClass = gameClass)
        context.launcherDataStore.edit {
            it[activeSessionKey] = json.encodeToString(updated)
        }
        return updated
    }

    /** Rift Resume: is the session's task still alive? (Recent window; see ResumeLogic.) */
    fun runningStateFor(session: PlaySession): RunningState {
        val pkg = session.packageName ?: return RunningState.UNKNOWN
        val now = System.currentTimeMillis()
        // Fix #4: widen the event window to session start
        // − 60 s (capped at 24 h so a day-long session cannot
        // make queryEvents scan unbounded history). #116's
        // 3 h cap plus a −5 s floor could miss the launch
        // RESUMED entirely, and Chris's diagnostics showed
        // events=0 for a game alive in Recents.
        val from = maxOf(session.startedEpochMs - 60_000, now - 24L * 60 * 60 * 1000)
        val events = usageClassEvents(from, now)
        val access = hasUsageAccess()
        val eventsVerdict = ResumeLogic.runningState(
            events, pkg, session.gameActivityClass,
            session.startedEpochMs, access,
            nowMs = now, frontendClass = session.frontendClass,
        )
        // Fix #4 cross-check: the UsageStats aggregate's
        // lastTimeUsed proves the package was foreground
        // during the session even when the class-event
        // stream returns nothing. Alive evidence only —
        // ResumeLogic.tier2Verdict never lets it override
        // an event-proven DEAD or prove death itself.
        val lastTimeUsed = lastUsedTimes(listOf(pkg))[pkg]
        val lastDestroy = events
            .filter {
                it.packageName == pkg && it.type == PlaySessions.DESTROYED &&
                    it.className == session.gameActivityClass
            }
            .maxOfOrNull { it.timeMs }
        val verdict = ResumeLogic.tier2Verdict(
            eventsVerdict, lastTimeUsed, session.startedEpochMs, lastDestroy,
        )
        // Diagnostic: a wrong verdict on-device must name its
        // inputs (the #112 liveness bug failed silently — no
        // cracks, fresh opens, no seal). One line per check;
        // filter logcat by tag RiftResumeDiag, or read the
        // Settings → System → Device access readout. Fix #4
        // adds the query window, raw counts, usage-access
        // state, and the aggregate cross-check so an
        // events=0 line names WHY it is empty.
        ResumeDiagnostics.record(
            "tier2-liveness",
            "verdict=$verdict eventsVerdict=$eventsVerdict usageAccess=$access " +
                "window=${from}..$now rawEvents=${events.size} " +
                "lastTimeUsed=$lastTimeUsed lastDestroy=$lastDestroy " +
                ResumeLogic.livenessSummary(
                    events, pkg, session.gameActivityClass, session.startedEpochMs, session.frontendClass,
                ),
        )
        return verdict
    }

    /**
     * Rift Resume Tier 2: the resume intents to try, in plan
     * order ([ResumeLogic.resumePlan]), each verified after
     * firing. FRONTEND_TASK is the task bring-forward: the
     * package's launcher intent with FLAG_ACTIVITY_NEW_TASK
     * ONLY — Android brings the existing task forward with its
     * stack as-is, surfacing the game activity on top (the
     * Recents behavior Chris confirmed works for emulators on
     * his Odin, Dec 15). REORDER_TO_FRONT / CLEAR_TOP on that
     * intent were #110's bug: they pull the named frontend
     * activity to the top of its task. GAME_ACTIVITY is the
     * explicit game-class step (NEW_TASK | REORDER_TO_FRONT,
     * exported only) that pulls the running game instance
     * back to the top when the bring-forward verified as a
     * frontend cold start; an emulator that keeps cold-starting
     * on bring-forward ([bringForwardOptedOut]) gets the
     * game-activity step first.
     */
    fun resumeIntents(
        packageName: String,
        gameClass: String?,
        frontendClass: String?,
        bringForwardOptedOut: Boolean = false,
    ): List<Intent> {
        val pm = context.packageManager
        val launcherIntent = pm.getLaunchIntentForPackage(packageName)
        val frontend = frontendClass ?: launcherIntent?.component?.className
        val out = ArrayList<Intent>()
        for (target in ResumeLogic.resumePlan(gameClass, frontend, bringForwardOptedOut)) {
            when (target) {
                ResumeLogic.ResumeTarget.GAME_ACTIVITY -> {
                    val cls = gameClass ?: continue
                    val exported = runCatching {
                        pm.getActivityInfo(
                            android.content.ComponentName(packageName, cls), 0,
                        ).exported
                    }.getOrDefault(false)
                    if (exported) {
                        out += Intent().apply {
                            setComponent(android.content.ComponentName(packageName, cls))
                            addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK or
                                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT,
                            )
                        }
                    } else {
                        android.util.Log.i(
                            "RiftResume",
                            "resume plan: game activity $cls not exported; skipping",
                        )
                    }
                }
                ResumeLogic.ResumeTarget.FRONTEND_TASK -> {
                    val base = launcherIntent ?: continue
                    out += Intent(base).apply {
                        // Bring the existing task forward as-is.
                        // Never REORDER_TO_FRONT / CLEAR_TOP here:
                        // those surface the frontend activity
                        // instead of the running game on top.
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                }
            }
        }
        ResumeDiagnostics.record(
            "tier2-plan",
            "pkg=$packageName gameClass=$gameClass frontend=$frontend optedOut=$bringForwardOptedOut " +
                "steps=${out.map { it.component?.className }}",
        )
        return out
    }

    /**
     * Rift Resume fix #3: Recents-style task bring-forward
     * without privilege. ActivityManager.moveTaskToFront
     * (REORDER_TASKS, declared in the manifest since #113)
     * moves an existing task forward without delivering an
     * intent to its launcher activity — unlike the
     * FRONTEND_TASK launcher intent, which can surface (or
     * recreate) the emulator frontend instead of the game on
     * top of the task. Needs a bound taskId (Tier 1 binds
     * one while the game is foreground; Tier 2 alone cannot
     * discover other apps' task ids). Returns false when the
     * platform refuses; the caller verifies after firing and
     * falls through to the intent plan. Every attempt is
     * recorded: a silent refusal here was one of #113's
     * invisible failure paths.
     */
    fun moveTaskToFront(taskId: Int): Boolean {
        if (taskId < 0) {
            ResumeDiagnostics.record("move-task", "result=skipped reason=no-task-id")
            return false
        }
        val am = context.getSystemService(android.app.ActivityManager::class.java)
        val result = runCatching {
            am.moveTaskToFront(taskId, 0)
            true
        }
        ResumeDiagnostics.record(
            "move-task",
            "taskId=$taskId result=${result.getOrDefault(false)} " +
                "error=${result.exceptionOrNull()?.let { it.javaClass.simpleName + ": " + it.message }}",
        )
        return result.getOrDefault(false)
    }

    /** Rift Resume Tier 1: bind the session's task identity from a helper snapshot. */
    suspend fun updateSessionTaskIdentity(taskId: Int, topClass: String?) {
        val sessionJson = context.launcherDataStore.data.first()[activeSessionKey] ?: return
        val session = runCatching { json.decodeFromString<PlaySession>(sessionJson) }.getOrNull() ?: return
        if (session.taskId == taskId && session.taskTopClass == topClass) return
        context.launcherDataStore.edit {
            it[activeSessionKey] = json.encodeToString(
                session.copy(taskId = taskId, taskTopClass = topClass),
            )
        }
    }

    suspend fun endPlaySession() {
        val sessionJson = context.launcherDataStore.data.first()[activeSessionKey] ?: return
        val session = runCatching { json.decodeFromString<PlaySession>(sessionJson) }.getOrNull()
        context.launcherDataStore.edit { it.remove(activeSessionKey) }
        if (session == null) return
        val now = System.currentTimeMillis()
        // v0.3.4: real foreground time of the launched package when Usage access
        // is on (screen off / other apps excluded), else the wall-clock window.
        val measured = session.packageName?.let { pkg ->
            // Query from a minute early: the launched app usually RESUMES just
            // before the session is recorded; foregroundMs clips to the window.
            PlaySessions.foregroundMs(usageEvents(session.startedEpochMs - 60_000, now), pkg, session.startedEpochMs, now)
        }
        val playedMs = measured ?: PlaySessions.wallClockMs(session, now)
        runCatching { recordFinishedPlaySession(session, now) }
        val current = playtime.first().toMutableMap()
        val prevEntry = current[session.targetKey]
        val folded = PlaySessions.apply(prevEntry, playedMs, now)
        current[session.targetKey] = folded
        context.launcherDataStore.edit { it[playtimeKey] = json.encodeToString(current) }
        // 0.6.0 milestones: fold the session into the day ledger,
        // season flags, window-minute counters, and session-event
        // flags. Events read pre-session state (prevEntry and the
        // pre-fold map), so they are computed before the fold is
        // treated as history.
        runCatching {
            Retroshelf.onPlaySessionEnded(context, session, playedMs, scannedGames.first())
        }
        runCatching { Ochq.onGameExited(context) }
        if (session.targetKey.startsWith("game:")) {
            // The launch stamp moved this entry's
            // lastPlayedEpochMs to the session start; milestone
            // gap detection must measure from the previous
            // session's end, so hand it the pre-stamp value the
            // session carried. Sessions recorded before the
            // stamp existed carry 0 and keep the stored entry.
            val milestonePrev = if (session.prevLastPlayedEpochMs > 0) {
                prevEntry?.copy(lastPlayedEpochMs = session.prevLastPlayedEpochMs)
            } else prevEntry
            recordMilestoneSession(session, milestonePrev, current, folded, now)
        }
    }

    /**
     * 0.6.0 milestones: session-end tracking — day ledger,
     * seasons, Night Owl / Early Bird window minutes, and
     * session-event flags (Comeback Kid, Long Return, One More
     * World, Backlog Breaker). [foldedMap] is the playtime map
     * after this session folded in; [prevEntry] is the game's
     * entry before the fold.
     */
    private suspend fun recordMilestoneSession(
        session: PlaySession,
        prevEntry: PlaytimeEntry?,
        foldedMap: Map<String, PlaytimeEntry>,
        folded: PlaytimeEntry,
        now: Long,
    ) {
        val gameId = session.targetKey.removePrefix("game:")
        val minutes = (folded.totalMinutes - (prevEntry?.totalMinutes ?: 0)).coerceAtLeast(0)
        val zone = java.time.ZoneId.systemDefault()
        val sessionDay = MilestoneDays.localDay(now, zone)
        // System facts for One More World: minutes on this system
        // today (ledger game ids → systems) and whether today is
        // the system's first day of play.
        val games = scannedGames.first()
        val systemById = games.associate { it.id to it.system }
        val gameSystem = systemById[gameId]
        val ledgerBefore = dayLedger.first()
        val systemMinutesToday = if (gameSystem == null) 0 else {
            val todayGames = (ledgerBefore[sessionDay]?.gameIds ?: emptySet()) + gameId
            // Today's minutes per game are not stored per game; the
            // session's own minutes are exact, other games today
            // contribute their day bucket when it is today's.
            todayGames.sumOf { id ->
                if (id == gameId) minutes
                else foldedMap["game:$id"]?.takeIf { it.dayEpochDay == now / 86_400_000L }?.dayMinutes ?: 0
            }
        }
        val systemFirstDayToday = gameSystem != null && ledgerBefore.none { (day, entry) ->
            day < sessionDay && entry.gameIds.any { systemById[it] == gameSystem }
        } && foldedMap.entries.none { (key, entry) ->
            key.startsWith("game:") && key != session.targetKey &&
                systemById[key.removePrefix("game:")] == gameSystem &&
                entry.sessions > 0 && entry.lastPlayedEpochMs < session.startedEpochMs &&
                MilestoneDays.localDay(entry.lastPlayedEpochMs, zone) < sessionDay
        }
        val globalPrevLastPlayed = foldedMap.entries
            .filter { (key, entry) -> key.startsWith("game:") && entry.sessions > 0 }
            .maxOfOrNull { it.value.lastPlayedEpochMs } ?: 0L
        val trackingStart = milestoneTrackingStartMs.first()
        val facts = MilestoneEvents.SessionFacts(
            gameId = gameId,
            startedMs = session.startedEpochMs,
            endedMs = now,
            minutes = minutes,
            prevEntry = prevEntry,
            globalPrevLastPlayedMs = if (globalPrevLastPlayed == now) {
                foldedMap.entries
                    .filter { (key, entry) ->
                        key.startsWith("game:") && key != session.targetKey && entry.sessions > 0
                    }
                    .maxOfOrNull { it.value.lastPlayedEpochMs } ?: 0L
            } else globalPrevLastPlayed,
            systemMinutesToday = systemMinutesToday,
            systemFirstDayToday = systemFirstDayToday,
            gameFirstSeenMs = gameFirstSeen.first()[gameId] ?: 0L,
            trackingStartMs = trackingStart,
        )
        val events = MilestoneEvents.detect(facts, zone)
        val (nightOwl, earlyBird) = MilestoneEvents.windowMinutes(session.startedEpochMs, now, zone)
        val newLedger = DayLedgerMath.withSession(ledgerBefore, gameId, now, minutes, zone)
        val seasons = milestoneSeasons.first() + MilestoneDays.seasonOf(sessionDay)
        val windowMinutes = milestoneWindowMinutes.first().toMutableMap()
        if (nightOwl > 0) windowMinutes["night-owl"] = (windowMinutes["night-owl"] ?: 0) + nightOwl
        if (earlyBird > 0) windowMinutes["early-bird"] = (windowMinutes["early-bird"] ?: 0) + earlyBird
        val flags = if (events.isEmpty()) null else milestoneEventFlags.first() + events
        val comeback = if ("comeback-kid" in events) comebackGameIds.first() + gameId else null
        context.launcherDataStore.edit { prefs ->
            prefs[dayLedgerKey] = json.encodeToString(newLedger)
            prefs[milestoneSeasonsKey] = json.encodeToString(seasons)
            prefs[milestoneWindowMinutesKey] = json.encodeToString(windowMinutes)
            if (flags != null) prefs[milestoneEventsKey] = json.encodeToString(flags)
            if (comeback != null) prefs[comebackGamesKey] = json.encodeToString(comeback)
        }
    }

    suspend fun setHomeBackground(background: HomeBackground) {
        context.launcherDataStore.edit { it[homeBackgroundKey] = json.encodeToString(background) }
    }

    /** Use a custom image as the home background (persisted SAF document URI). */
    suspend fun setCustomBackgroundImage(imageUriString: String) {
        val current = homeBackground.first()
        // B69: switching to a custom image clears any GIF (stock or
        // picked) — the old code kept gifUri, so the image pick was
        // silently ignored while a GIF was active.
        // B70: it also clears the lock override, so the lock screen
        // follows home again instead of keeping a stale wallpaper.
        setHomeBackground(current.copy(customImageUri = imageUriString, gifUri = null))
        setLockBackgroundOverride(null)
    }

    /** Pick a built-in background (clears any custom image and any GIF). */
    suspend fun setBuiltInBackground(builtIn: BuiltInBackground) {
        // B70: clears the lock override too — picking a color puts
        // both screens on it.
        setHomeBackground(HomeBackground(builtIn = builtIn, customImageUri = null, gifUri = null))
        setLockBackgroundOverride(null)
    }

    /** Remove the custom background image, back to the built-in color. */
    suspend fun clearCustomBackgroundImage() {
        val current = homeBackground.first()
        setHomeBackground(current.copy(customImageUri = null))
        // B70: the lock override goes with it — lock follows home.
        setLockBackgroundOverride(null)
    }

    /** Use an animated GIF as the home background (v0.1.5, persisted SAF document URI). */
    suspend fun setBackgroundGif(gifUriString: String) {
        val current = homeBackground.first()
        // B69: switching to a GIF clears any custom image, mirroring
        // setCustomBackgroundImage — only one background layer is ever active.
        // B70: clears the lock override too, like the other picks.
        setHomeBackground(current.copy(gifUri = gifUriString, customImageUri = null))
        setLockBackgroundOverride(null)
    }

    /**
     * Use a bundled stock live wallpaper (B69, Bao Vu's art) as a
     * background. [assetUri] is a `stock://<id>` URI from
     * [StockWallpaper.stockUri] (0.5.0); it clears any custom image, like a
     * picked GIF does. B70: [target] picks where it goes — both
     * screens, home only, or lock only. Home-only freezes the lock
     * screen on whatever it currently shows (when the lock was
     * following home, that is the previous home background); an
     * existing explicit lock choice is left alone.
     */
    suspend fun setStockBackgroundGif(assetUri: String, target: BackgroundTarget) {
        val currentHome = homeBackground.first()
        val stock = HomeBackground(builtIn = currentHome.builtIn, customImageUri = null, gifUri = assetUri)
        when (target) {
            BackgroundTarget.BOTH -> {
                setHomeBackground(stock)
                setLockBackgroundOverride(stock)
            }
            BackgroundTarget.HOME_ONLY -> {
                if (lockBackgroundOverride.first() == null) {
                    // Lock was following home: pin it to the old home
                    // background so it does not pick up the new GIF.
                    setLockBackgroundOverride(currentHome)
                }
                setHomeBackground(stock)
            }
            BackgroundTarget.LOCK_ONLY -> {
                val currentLock = lockBackground.first()
                setLockBackgroundOverride(
                    HomeBackground(builtIn = currentLock.builtIn, customImageUri = null, gifUri = assetUri)
                )
            }
        }
    }

    /** Remove the animated GIF background (falls back to the static image / built-in color). */
    suspend fun clearBackgroundGif() {
        val current = homeBackground.first()
        setHomeBackground(current.copy(gifUri = null))
        // B70: the lock override goes with it — lock follows home.
        setLockBackgroundOverride(null)
    }

    /**
     * Rendered app icons by package, so refreshing the app list on a
     * package install/remove doesn't re-render every 256px icon.
     * Entries for uninstalled packages are evicted on each load;
     * [invalidateAppIcon] drops one when its package is updated.
     */
    private val appIconCache =
        java.util.concurrent.ConcurrentHashMap<String, androidx.compose.ui.graphics.ImageBitmap>()

    /** Drop a package's cached icon (it was updated or removed). */
    fun invalidateAppIcon(packageName: String) {
        appIconCache.remove(packageName)
    }

    /**
     * Just the launchable package names — the cheap change check the
     * resume path runs before deciding the app list needs a reload.
     * Runs on the calling thread — call from a coroutine.
     */
    fun launchablePackageNames(): Set<String> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return context.packageManager
            .queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .map { it.activityInfo.packageName }
            .toSet()
    }

    /**
     * All launchable apps, sorted A–Z. Runs on the calling thread — call
     * from a coroutine. Each app carries its real icon (loaded via
     * PackageManager, cached by package) and its category: a manual
     * override from [appCategoryOverrides] wins, otherwise the
     * automatic guess.
     */
    fun getInstalledApps(overrides: Map<String, AppCategory> = emptyMap()): List<InstalledApp> {
        val pm: PackageManager = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos: List<ResolveInfo> =
            pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        val apps = resolveInfos
            .map { info ->
                val label = info.loadLabel(pm)?.toString() ?: info.activityInfo.packageName
                val packageName = info.activityInfo.packageName
                val icon = appIconCache[packageName]
                    ?: runCatching { info.loadIcon(pm)?.let { drawableToBitmap(it) } }
                        .getOrNull()
                        ?.also { appIconCache[packageName] = it }
                InstalledApp(
                    packageName,
                    label,
                    overrides[packageName] ?: categorize(packageName, label),
                    icon,
                    autoGame = detectGame(pm, info, packageName, label)
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
        appIconCache.keys.retainAll(apps.map { it.packageName }.toSet())
        return apps
    }

    /**
     * Renders an app icon drawable into a bitmap for the drawer and
     * home tiles. v0.1.12: 256px, not 96 — the old 96px render
     * upscaled to the bigger tiles (Apps tab grid tiles show icons
     * at 72dp, ~144px at 2x density, and home tiles larger still)
     * is where the softness came from. 256px stays crisp at every
     * size the launcher shows, and adaptive icons are still drawn
     * into fixed bounds so they render correctly too.
     */
    private fun drawableToBitmap(drawable: android.graphics.drawable.Drawable): androidx.compose.ui.graphics.ImageBitmap {
        val size = 256
        val bitmap = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        if (drawable is android.graphics.drawable.AdaptiveIconDrawable) {
            // Adaptive layers are a 108dp canvas meant to be masked
            // to the center 72dp. Drawing them into plain square
            // bounds leaves the circle-masked artwork floating in
            // transparent corners — the circle-inside-a-square look
            // on All Apps tiles. Expand the bounds by the mask
            // inset (18/108 each side) so the artwork fills the
            // frame edge to edge; AppIconTile's squircle clip then
            // shapes it exactly like the tile back. No distortion:
            // uniform scale, center crop of the safe zone.
            val inset = size / 4
            drawable.background?.let {
                it.setBounds(-inset, -inset, size + inset, size + inset)
                it.draw(canvas)
            }
            drawable.foreground?.let {
                it.setBounds(-inset, -inset, size + inset, size + inset)
                it.draw(canvas)
            }
        } else {
            drawable.setBounds(0, 0, size, size)
            drawable.draw(canvas)
        }
        return bitmap.asImageBitmap()
    }

    /** Launch an app by package name. Returns false if it cannot be launched. */
    fun launchApp(packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            val activity = context as? android.app.Activity
            if (activity != null) {
                if (android.os.Build.VERSION.SDK_INT >= 34) {
                    activity.overrideActivityTransition(android.app.Activity.OVERRIDE_TRANSITION_OPEN, 0, 0)
                }
                val opts = android.app.ActivityOptions.makeCustomAnimation(activity, 0, 0)
                activity.startActivity(intent, opts.toBundle())
                @Suppress("DEPRECATION")
                activity.overridePendingTransition(0, 0)
            } else {
                context.startActivity(intent)
            }
            true
        }.getOrDefault(false)
    }

    /** Rough category guess from package/label keywords. User can re-filter; refine later. */
    /**
     * v0.3.3 auto-detect: an installed app is a game when Android says so
     * (Play category GAME, or the legacy isGame flag), or when it is one of the
     * Steam / PC-on-Android front-ends (DroidDeck, GameNative, GameHub, Winlator,
     * Steam), which launch games. Emulators themselves stay Apps: their ROM
     * entries are the games.
     */
    private fun detectGame(pm: PackageManager, info: ResolveInfo, packageName: String, label: String): Boolean {
        val appInfo = info.activityInfo.applicationInfo
        if (android.os.Build.VERSION.SDK_INT >= 26 &&
            appInfo.category == android.content.pm.ApplicationInfo.CATEGORY_GAME
        ) return true
        @Suppress("DEPRECATION")
        if (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_IS_GAME != 0) return true
        val haystack = "$packageName $label".lowercase()
        return listOf("droiddeck", "gamenative", "gamehub", "winlator", "steam").any { it in haystack }
    }

    private fun categorize(packageName: String, label: String): AppCategory {
        return categorizeImpl(packageName, label)
    }

    private fun categorizeImpl(packageName: String, label: String): AppCategory {
        val haystack = "$packageName $label".lowercase()
        return when {
            listOf("droiddeck", "eden", "ppsspp", "dolphin", "aethersx2", "retroarch",
                "emulator", "yuzu", "citra", "azahar", "duckstation", "melonds",
                "xendroid", "gamenative", "gamehub", "armsx2", "x360mobile", "x360.mobile", "winlator").any { it in haystack } -> AppCategory.EMULATORS
            listOf("steam", "epic", "play", "game", "xbox", "geforce").any { it in haystack } -> AppCategory.GAMES
            listOf("youtube", "netflix", "spotify", "vlc", "plex", "twitch", "music", "video",
                "gallery", "photo").any { it in haystack } -> AppCategory.MEDIA
            listOf("settings", "files", "chrome", "browser", "terminal", "manager",
                "store", "keyboard").any { it in haystack } -> AppCategory.TOOLS
            else -> AppCategory.OTHER
        }
    }
}

/** Quick-settings toggle ids (v0.1.5). Brightness is always shown and is not in this set. */
object QuickSettingsToggleDefaults {
    const val WIFI = "wifi"
    const val BLUETOOTH = "bluetooth"
    const val AIRPLANE = "airplane"
    const val BATTERY_SAVER = "battery_saver"
    const val DND = "dnd"
    const val KEEP_SCREEN_ON = "keep_screen_on"
    const val FLASHLIGHT = "flashlight"
    // v0.2.3, bug 38: Smooth display flips the system refresh rate
    // 60 <-> 120 Hz (peak/min_refresh_rate, needs WRITE_SETTINGS).
    const val SMOOTH_DISPLAY = "smooth_display"
    // v0.2.3, bug 38 — Odin performance mode deliberately SKIPPED: AYN's
    // Standard / Performance / High Performance profiles have no public
    // API (research/clustertune.md §2.5); they live only in AYN's own
    // quick-settings tile / Game Assistant. No id is added, nothing faked.
    val ALL: Set<String> = setOf(WIFI, BLUETOOTH, AIRPLANE, BATTERY_SAVER, DND, KEEP_SCREEN_ON, FLASHLIGHT, SMOOTH_DISPLAY)
    val LABELS: Map<String, String> = mapOf(
        WIFI to "Wi-Fi",
        BLUETOOTH to "Bluetooth",
        AIRPLANE to "Airplane mode",
        BATTERY_SAVER to "Battery Saver",
        DND to "Do Not Disturb",
        KEEP_SCREEN_ON to "Keep screen on",
        FLASHLIGHT to "Flashlight",
        SMOOTH_DISPLAY to "Smooth display"
    )
}

/**
 * Decode a stored widget list WITHOUT the removed-type filter.
 * Only [LauncherRepository.migrateRemoveDeviceVisual] and tests
 * use this — every production read goes through
 * [decodeHomeWidgetsJson], which drops DEVICE_VISUAL.
 */
internal fun decodeHomeWidgetsJsonUnfiltered(raw: String?, json: Json): List<HomeWidget> {
    if (raw == null) return emptyList()
    runCatching { json.decodeFromString<List<HomeWidget>>(raw) }.getOrNull()
        ?.let { return it }
    return runCatching { json.decodeFromString<List<HomeWidgetLegacy>>(raw) }.getOrNull()
        ?.map { legacy ->
            HomeWidget(legacy.id, legacy.type, legacy.label, legacy.target, legacy.position, legacy.size.toWidgetSize())
        } ?: emptyList()
}

/**
 * Decode a stored widget list (home or lock screen — both share
 * this decoder). DEVICE_VISUAL is filtered out on both the
 * modern and legacy paths: the Device widget was removed, and
 * its enum value survives only as a tombstone so stored JSON
 * still decodes. The plain Battery stat widget (STAT with
 * target "battery") is filtered the same way since Dec 19,
 * 2026: Battery Forecast is the only battery widget, and
 * migrateRemoveBatteryStatWidget converts the stored entries
 * in place. Filtering here — the single choke point for every
 * widget read — keeps both removed widgets invisible and
 * un-addable even before the migrations rewrite the stored
 * lists.
 */
internal fun decodeHomeWidgetsJson(raw: String?, json: Json): List<HomeWidget> =
    decodeHomeWidgetsJsonUnfiltered(raw, json)
        .filterNot { it.type == HomeWidgetType.DEVICE_VISUAL }
        .filterNot { it.type == HomeWidgetType.STAT && it.target == "battery" }

/**
 * Remove every DEVICE_VISUAL widget from [widgets] and close
 * the grid gap each one leaves: same-page widgets and pinned
 * items starting at or below the removed widget's bottom edge
 * shift up by its row span. Unplaced tiles (gridRow -1) never
 * move. Positions are renumbered in (page, gridRow, gridCol,
 * position) order, matching addHomeWidget. Pure — the caller
 * persists the result and lets repairHomeLayout resolve any
 * overlap the shift created.
 */
internal fun closeDeviceVisualGaps(
    widgets: List<HomeWidget>,
    pinned: List<PinnedItem>
): Pair<List<HomeWidget>, List<PinnedItem>> {
    val removed = widgets.filter { it.type == HomeWidgetType.DEVICE_VISUAL }
    if (removed.isEmpty()) return widgets to pinned
    var keptWidgets = widgets.filterNot { it.type == HomeWidgetType.DEVICE_VISUAL }
    var keptPinned = pinned
    // Bottom-most first per page, so a shift never moves a tile
    // into a gap a later (higher) removal still has to measure.
    removed.sortedWith(compareBy({ it.page }, { -it.gridRow })).forEach { gone ->
        if (gone.gridRow < 0) return@forEach
        val bottom = gone.gridRow + gone.size.gridRows()
        val rows = gone.size.gridRows()
        keptWidgets = keptWidgets.map { w ->
            if (w.page == gone.page && w.gridRow >= bottom) w.copy(gridRow = w.gridRow - rows) else w
        }
        keptPinned = keptPinned.map { item ->
            if (item.page == gone.page && item.gridRow >= bottom) item.copy(gridRow = item.gridRow - rows) else item
        }
    }
    val renumberedWidgets = keptWidgets
        .sortedWith(compareBy({ it.page }, { it.gridRow }, { it.gridCol }, { it.position }))
        .mapIndexed { i, w -> w.copy(position = i) }
    val renumberedPinned = keptPinned
        .sortedWith(compareBy({ it.page }, { it.gridRow }, { it.gridCol }, { it.position }))
        .mapIndexed { i, item -> item.copy(position = i) }
    return renumberedWidgets to renumberedPinned
}

/**
 * Convert every plain Battery stat widget (STAT, target
 * "battery") in [widgets] to BATTERY_FORECAST in place —
 * same id, size, cell, and page (Dec 19, 2026: Battery
 * Forecast is the only battery widget). Forecast is
 * one-per-page: in reading order (page, gridRow, gridCol,
 * position), the first battery stat on a page without a
 * Forecast converts; a battery stat on a page that already
 * has a Forecast (placed, or converted earlier in this
 * pass) drops, and its grid gap closes — same-page widgets
 * and pinned items starting at or below the dropped
 * widget's bottom edge shift up by its row span, mirroring
 * [closeDeviceVisualGaps]. Unplaced tiles (gridRow -1)
 * never move. Positions are renumbered in reading order.
 * Pure — the caller persists the result and lets
 * repairHomeLayout resolve any overlap the shift created.
 * Identity (same list instances) when no battery stat is
 * present.
 */
internal fun convertBatteryStatWidgets(
    widgets: List<HomeWidget>,
    pinned: List<PinnedItem>
): Pair<List<HomeWidget>, List<PinnedItem>> {
    val batteryStats = widgets.filter {
        it.type == HomeWidgetType.STAT && it.target == "battery"
    }
    if (batteryStats.isEmpty()) return widgets to pinned
    val readingOrder = compareBy<HomeWidget>({ it.page }, { it.gridRow }, { it.gridCol }, { it.position })
    val forecastPages = widgets
        .filter { it.type == HomeWidgetType.BATTERY_FORECAST }
        .map { it.page }
        .toMutableSet()
    val dropped = mutableListOf<HomeWidget>()
    val convertedById = mutableMapOf<String, HomeWidget>()
    batteryStats.sortedWith(readingOrder).forEach { stat ->
        if (stat.page in forecastPages) {
            dropped += stat
        } else {
            forecastPages += stat.page
            convertedById[stat.id] = stat.copy(
                type = HomeWidgetType.BATTERY_FORECAST,
                label = "Battery forecast",
                target = ""
            )
        }
    }
    var keptWidgets = widgets.mapNotNull { widget ->
        when {
            widget.id in convertedById -> convertedById[widget.id]
            dropped.any { it.id == widget.id } -> null
            else -> widget
        }
    }
    var keptPinned = pinned
    // Bottom-most first per page, so a shift never moves a
    // tile into a gap a later (higher) drop still has to
    // measure (same rule as closeDeviceVisualGaps).
    dropped.sortedWith(compareBy({ it.page }, { -it.gridRow })).forEach { gone ->
        if (gone.gridRow < 0) return@forEach
        val bottom = gone.gridRow + gone.size.gridRows()
        val rows = gone.size.gridRows()
        keptWidgets = keptWidgets.map { w ->
            if (w.page == gone.page && w.gridRow >= bottom) w.copy(gridRow = w.gridRow - rows) else w
        }
        keptPinned = keptPinned.map { item ->
            if (item.page == gone.page && item.gridRow >= bottom) item.copy(gridRow = item.gridRow - rows) else item
        }
    }
    val renumberedWidgets = keptWidgets
        .sortedWith(readingOrder)
        .mapIndexed { i, w -> w.copy(position = i) }
    val renumberedPinned = keptPinned
        .sortedWith(compareBy({ it.page }, { it.gridRow }, { it.gridCol }, { it.position }))
        .mapIndexed { i, item -> item.copy(position = i) }
    return renumberedWidgets to renumberedPinned
}

internal fun clampHomeWidgetSize(type: HomeWidgetType, size: TileSize): TileSize {
    val quantized = size.boxQuantized()
    return if ((type == HomeWidgetType.DRIVE_MODES || type == HomeWidgetType.STORAGE) &&
        (quantized.gridRows() > 3 || quantized.spanCols() > 8)
    ) {
        tileSizeForCells(8, quantized.gridRows().coerceAtMost(3))
    } else quantized
}

internal fun sanitizeHomeTilesLayout(
    widgets: List<HomeWidget>,
    pinned: List<PinnedItem>,
    pageCount: Int,
    priorityWidgetId: String? = null,
    priorityPinnedPackage: String? = null
): Pair<List<HomeWidget>, List<PinnedItem>> {
    val lastPage = (pageCount - 1).coerceAtLeast(0)
    val widgetCells = HashMap<String, Pair<Int, Int>>()
    val widgetPages = HashMap<String, Int>()
    val pinnedCells = HashMap<String, Pair<Int, Int>>()
    val pinnedPages = HashMap<String, Int>()
    data class Rect(
        val page: Int, val col: Int, var row: Int,
        val span: Int, val rows: Int, val position: Int,
        val priority: Boolean, val apply: (Int, Int, Int) -> Unit
    )
    val rects = mutableListOf<Rect>()
    widgets.forEach { w ->
        val page = w.page.coerceIn(0, lastPage)
        if (w.gridCol < 0 || w.gridRow < 0) {
            widgetPages[w.id] = page
            widgetCells[w.id] = -1 to -1
        } else {
            rects += Rect(
                page, clampGridCol(w.gridCol, w.size.spanCols()),
                w.gridRow.coerceAtLeast(0), w.size.spanCols(), w.size.gridRows(),
                w.position, w.id == priorityWidgetId
            ) { p, c, r -> widgetPages[w.id] = p; widgetCells[w.id] = c to r }
        }
    }
    pinned.forEach { item ->
        val page = item.page.coerceIn(0, lastPage)
        if (item.gridCol < 0 || item.gridRow < 0) {
            pinnedPages[item.packageName] = page
            pinnedCells[item.packageName] = -1 to -1
        } else {
            rects += Rect(
                page, clampGridCol(item.gridCol, item.size.spanCols()),
                item.gridRow.coerceAtLeast(0), item.size.spanCols(), item.size.gridRows(),
                item.position, item.packageName == priorityPinnedPackage
            ) { p, c, r -> pinnedPages[item.packageName] = p; pinnedCells[item.packageName] = c to r }
        }
    }
    val placed = mutableListOf<Rect>()
    rects.sortedWith(
        compareByDescending<Rect> { it.priority }
            .thenBy { it.page }.thenBy { it.row }.thenBy { it.col }.thenBy { it.position }
    ).forEach { rect ->
        while (true) {
            val blockers = placed.filter { other ->
                other.page == rect.page &&
                    rect.col < other.col + other.span && other.col < rect.col + rect.span &&
                    rect.row < other.row + other.rows && other.row < rect.row + rect.rows
            }
            if (blockers.isEmpty()) break
            rect.row = blockers.maxOf { it.row + it.rows }
        }
        placed += rect
        rect.apply(rect.page, rect.col, rect.row)
    }
    val fixedWidgets = widgets.map { w ->
        val cell = widgetCells[w.id] ?: (w.gridCol to w.gridRow)
        w.copy(
            page = widgetPages[w.id] ?: w.page.coerceIn(0, lastPage),
            gridCol = cell.first, gridRow = cell.second
        )
    }
    val fixedPinned = pinned.map { item ->
        val cell = pinnedCells[item.packageName] ?: (item.gridCol to item.gridRow)
        item.copy(
            page = pinnedPages[item.packageName] ?: item.page.coerceIn(0, lastPage),
            gridCol = cell.first, gridRow = cell.second
        )
    }
    return fixedWidgets to fixedPinned
}

internal fun resizeHomeWidgetInLayout(
    widgets: List<HomeWidget>,
    pinned: List<PinnedItem>,
    pageCount: Int,
    id: String,
    size: TileSize
): Pair<List<HomeWidget>, List<PinnedItem>> {
    val updated = widgets.map {
        if (it.id == id) {
            val effective = clampHomeWidgetSize(it.type, size)
            val col = if (it.gridCol >= 0) clampGridCol(it.gridCol, effective.spanCols()) else it.gridCol
            it.copy(size = effective, gridCol = col)
        } else it
    }
    return sanitizeHomeTilesLayout(updated, pinned, pageCount, priorityWidgetId = id)
}

internal fun resizePinnedItemInLayout(
    widgets: List<HomeWidget>,
    pinned: List<PinnedItem>,
    pageCount: Int,
    packageName: String,
    size: TileSize
): Pair<List<HomeWidget>, List<PinnedItem>> {
    val effective = size.boxQuantized()
    val updated = pinned.map {
        if (it.packageName == packageName) {
            val col = if (it.gridCol >= 0) clampGridCol(it.gridCol, effective.spanCols()) else it.gridCol
            it.copy(size = effective, gridCol = col)
        } else it
    }
    return sanitizeHomeTilesLayout(widgets, updated, pageCount, priorityPinnedPackage = packageName)
}

internal fun moveHomeWidgetInLayout(
    widgets: List<HomeWidget>,
    pinned: List<PinnedItem>,
    pageCount: Int,
    id: String,
    newCol: Int,
    newRow: Int,
    newPage: Int = -1
): Pair<List<HomeWidget>, List<PinnedItem>> = moveTileInSharedGrid(
    widgets = widgets,
    pinned = pinned,
    pageCount = pageCount,
    movedKey = id,
    isWidgetMoved = true,
    newCol = newCol,
    newRow = newRow,
    newPage = newPage
)

internal fun movePinnedItemInLayout(
    widgets: List<HomeWidget>,
    pinned: List<PinnedItem>,
    pageCount: Int,
    packageName: String,
    newCol: Int,
    newRow: Int,
    newPage: Int = -1
): Pair<List<HomeWidget>, List<PinnedItem>> = moveTileInSharedGrid(
    widgets = widgets,
    pinned = pinned,
    pageCount = pageCount,
    movedKey = packageName,
    isWidgetMoved = false,
    newCol = newCol,
    newRow = newRow,
    newPage = newPage
)

private data class SharedGridTile(
    val isWidget: Boolean,
    val key: String,
    val page: Int,
    val col: Int,
    val row: Int,
    val spanCols: Int,
    val spanRows: Int,
    val position: Int
)

private fun moveTileInSharedGrid(
    widgets: List<HomeWidget>,
    pinned: List<PinnedItem>,
    pageCount: Int,
    movedKey: String,
    isWidgetMoved: Boolean,
    newCol: Int,
    newRow: Int,
    newPage: Int
): Pair<List<HomeWidget>, List<PinnedItem>> {
    val allTiles = (widgets.map {
        SharedGridTile(
            isWidget = true,
            key = it.id,
            page = it.page,
            col = it.gridCol,
            row = it.gridRow,
            spanCols = it.size.spanCols(),
            spanRows = it.size.gridRows(),
            position = it.position
        )
    } + pinned.map {
        SharedGridTile(
            isWidget = false,
            key = it.packageName,
            page = it.page,
            col = it.gridCol,
            row = it.gridRow,
            spanCols = it.size.spanCols(),
            spanRows = it.size.gridRows(),
            position = it.position
        )
    }).toMutableList()

    val movedIndex = allTiles.indexOfFirst { it.isWidget == isWidgetMoved && it.key == movedKey }
    if (movedIndex == -1) return widgets to pinned

    val lastPage = (pageCount - 1).coerceAtLeast(0)
    val moved = allTiles[movedIndex]
    val oldPage = moved.page.coerceIn(0, lastPage)
    val targetPage = (if (newPage >= 0) newPage else oldPage).coerceIn(0, lastPage)
    val targetCol = clampGridCol(newCol, moved.spanCols)
    val targetRow = newRow.coerceAtLeast(0)
    val oldCol = moved.col
    val oldRow = moved.row

    fun overlapArea(other: SharedGridTile): Int {
        if ((other.isWidget == isWidgetMoved && other.key == movedKey) ||
            other.page.coerceIn(0, lastPage) != targetPage ||
            other.col < 0 || other.row < 0
        ) return 0
        val cols = (minOf(targetCol + moved.spanCols, other.col + other.spanCols) -
            maxOf(targetCol, other.col)).coerceAtLeast(0)
        val rows = (minOf(targetRow + moved.spanRows, other.row + other.spanRows) -
            maxOf(targetRow, other.row)).coerceAtLeast(0)
        return cols * rows
    }

    var swappedKey: Pair<Boolean, String>? = null
    if (oldCol >= 0 && oldRow >= 0) {
        allTiles.indices.filter { overlapArea(allTiles[it]) > 0 }
            .maxByOrNull { overlapArea(allTiles[it]) }
            ?.let { otherIndex ->
                val other = allTiles[otherIndex]
                allTiles[otherIndex] = other.copy(
                    page = oldPage,
                    col = clampGridCol(oldCol, other.spanCols),
                    row = oldRow
                )
                swappedKey = other.isWidget to other.key
            }
    }
    allTiles[movedIndex] = moved.copy(page = targetPage, col = targetCol, row = targetRow)

    val affectedPages = setOf(targetPage, oldPage)
    val resolvedByKey = HashMap<Pair<Boolean, String>, SharedGridTile>()
    allTiles.forEach { resolvedByKey[it.isWidget to it.key] = it.copy(page = it.page.coerceIn(0, lastPage)) }

    affectedPages.forEach { p ->
        val pagePlaced = resolvedByKey.values.filter { it.page == p && it.col >= 0 && it.row >= 0 }
        val priorityTile = if (p == targetPage) {
            resolvedByKey[isWidgetMoved to movedKey]
        } else {
            swappedKey?.let { resolvedByKey[it] }?.takeIf { it.page == p && it.col >= 0 && it.row >= 0 }
        }
        val ordered = buildList {
            if (priorityTile != null) add(priorityTile)
            addAll(
                pagePlaced.filterNot {
                    priorityTile != null && it.isWidget == priorityTile.isWidget && it.key == priorityTile.key
                }.sortedWith(
                    compareBy<SharedGridTile>({ it.row }, { it.col }, { if (it.isWidget) 0 else 1 }, { it.position })
                )
            )
        }
        val occupied = mutableSetOf<Pair<Int, Int>>()
        fun footprintFree(col: Int, row: Int, spanCols: Int, spanRows: Int): Boolean {
            if (col < 0 || row < 0 || col + spanCols > HOME_GRID_COLUMNS) return false
            for (c in col until col + spanCols) {
                for (r in row until row + spanRows) if ((c to r) in occupied) return false
            }
            return true
        }
        fun occupy(col: Int, row: Int, spanCols: Int, spanRows: Int) {
            for (c in col until col + spanCols) {
                for (r in row until row + spanRows) occupied += c to r
            }
        }
        ordered.forEach { tile ->
            val spanCols = tile.spanCols.coerceIn(1, HOME_GRID_COLUMNS)
            val spanRows = tile.spanRows.coerceAtLeast(1)
            var col = clampGridCol(tile.col, spanCols)
            var row = tile.row.coerceAtLeast(0)
            if (!footprintFree(col, row, spanCols, spanRows)) {
                var found: Pair<Int, Int>? = null
                var r = row
                while (found == null && r < row + 64) {
                    var c = if (r == row) col else 0
                    while (c + spanCols <= HOME_GRID_COLUMNS) {
                        if (footprintFree(c, r, spanCols, spanRows)) {
                            found = c to r
                            break
                        }
                        c++
                    }
                    r++
                }
                val (fc, fr) = found ?: (0 to row)
                col = fc
                row = fr
            }
            occupy(col, row, spanCols, spanRows)
            resolvedByKey[tile.isWidget to tile.key] = tile.copy(col = col, row = row)
        }
    }

    val nextWidgets = widgets.map { w ->
        val r = resolvedByKey.getValue(true to w.id)
        w.copy(page = r.page, gridCol = r.col, gridRow = r.row)
    }.sortedWith(compareBy({ it.page }, { it.gridRow }, { it.gridCol }, { it.position }))
        .mapIndexed { i, w -> w.copy(position = i) }

    val nextPinned = pinned.map { item ->
        val r = resolvedByKey.getValue(false to item.packageName)
        item.copy(page = r.page, gridCol = r.col, gridRow = r.row)
    }.sortedWith(compareBy({ it.page }, { it.gridRow }, { it.gridCol }, { it.position }))
        .mapIndexed { i, item -> item.copy(position = i) }

    return nextWidgets to nextPinned
}

