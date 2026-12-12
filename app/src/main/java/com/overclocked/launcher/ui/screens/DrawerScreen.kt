package com.overclocked.launcher.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.overclocked.launcher.ui.theme.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import com.overclocked.launcher.ui.components.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overclocked.launcher.data.AppCategory
import com.overclocked.launcher.data.ControllerType
import com.overclocked.launcher.data.DrawerLayout
import com.overclocked.launcher.data.InstalledApp
import com.overclocked.launcher.data.isGame
import com.overclocked.launcher.ui.components.Kicker
import com.overclocked.launcher.ui.components.MenuOption
import com.overclocked.launcher.ui.components.OptionsMenuSheet
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.darker
import com.overclocked.launcher.ui.theme.readableOn
import kotlinx.coroutines.launch

/** The filters shown in the drawer — the four named categories, plus All. */
private val DRAWER_FILTERS = listOf(
    AppCategory.ALL,
    AppCategory.EMULATORS,
    AppCategory.GAMES,
    AppCategory.MEDIA,
    AppCategory.TOOLS
)

/**
 * App drawer as a full-screen TAB (v0.1.11): it used to be a
 * bottom-sheet overlay that slid up over the home screen (X /
 * swipe-down to dismiss). It is now a real tab navigated to like
 * the Games tab — tap Apps in the dock (or RB/LB through it) and
 * it fills the screen: A–Z, category filters (Emulators /
 * Game Apps / Media / Tools), real icons, long-press to set a
 * category. The sheet, its slide-up animation, the drag-handle
 * pill, the overscroll-to-dismiss and the X-only dismiss are all
 * gone; Home / dock navigation takes you back, like any tab.
 *
 * The category filters sit in the header row, right of the title
 * (v0.2.2, item 31 — the search bar that used to sit there is
 * gone, and the filters no longer collapse on scroll).
 *
 * v0.2.0, item 6 — grid only: the layout switcher (List / Grid /
 * Compact) is gone, along with the List and Compact rendering paths.
 * The grid is the only layout. The [layout] / [onLayoutSelected]
 * parameters are kept (unused) so the call site in MainActivity still
 * compiles — the choice is simply no longer offered anywhere in the
 * UI. [DrawerLayout] itself stays too: it is persisted in DataStore
 * (the `drawer_layout` key, decoded with a GRID fallback) and the
 * same enum drives the Games tab's console-games layout, so deleting
 * it would break stored values and another screen.
 *
 * v0.2.0, item 6 — space reclaimed: the bottom footer strip (hairline
 * divider + status/hints row) is gone and bottom padding is tightened,
 * so roughly one more row of apps fits. The filtered count the footer
 * used to show now lives in the header subtitle instead.
 *
 * Tapping an app launches it. The whole list scrolls inside the
 * tab, so no app stays hidden behind UI chrome. The category
 * filters sit on the RIGHT of the header, with the A–Z list below.
 * Every app shows its REAL icon (loaded via PackageManager).
 *
 * v0.1.12, item 4 — Apps tab overhaul: bigger Cocoon-style grid
 * tiles (8 columns, 72dp icons, 12sp labels), an A–Z fast-scroll
 * slider on the LEFT edge (drag with a finger, a bubble shows the
 * letter, the list jumps to the first app with that initial), and
 * minimal padding so the content runs to the edges (10dp sides;
 * bottom tightened to 4dp in v0.2.0, item 6).
 *
 * Long-press an app for an options menu (open, pin to home, set
 * category, app info, uninstall). "Set category" opens the category
 * picker — the choice persists and beats the automatic guess, which
 * stays the default for everything else.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppDrawerTab(
    apps: List<InstalledApp>,
    // v0.2.0, item 6: grid is the only layout now — these two are
    // kept (unused) for call-site compatibility only; the layout
    // choice is no longer offered anywhere in the UI.
    @Suppress("UNUSED_PARAMETER") layout: DrawerLayout,
    @Suppress("UNUSED_PARAMETER") onLayoutSelected: (DrawerLayout) -> Unit,
    controllerType: ControllerType = ControllerType.XBOX_360,
    onLaunchApp: (InstalledApp) -> Unit,
    onPinApp: (InstalledApp) -> Unit,
    onSetCategory: (InstalledApp, AppCategory?) -> Unit,
    // v0.3.3: Game-vs-App classification (playtime counts games only).
    appGameOverrides: Map<String, Boolean> = emptyMap(),
    onSetAppGame: (InstalledApp, Boolean) -> Unit = { _, _ -> },
    onAppInfo: (InstalledApp) -> Unit,
    onUninstall: (InstalledApp) -> Unit,
    /** Build 35: pick a SteamGridDB picture for an app's icon. */
    onEditAppArtwork: (InstalledApp) -> Unit = {},
    onResetAppArtwork: (InstalledApp) -> Unit = {},
    yPressRequests: Int = 0,
    favoriteAppPackages: Set<String> = emptySet(),
    onToggleFavoriteApp: (InstalledApp) -> Unit = {},
    onEditAppMetadata: (InstalledApp) -> Unit = {},
    bottomClearance: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    // v0.2.2, item 31: search is gone entirely — no query state,
    // no search bar, no search predicate. Filtering is by category
    // only; the filters live in the header row (below).
    var category by remember { mutableStateOf(AppCategory.ALL) }
    var categoryTarget by remember { mutableStateOf<InstalledApp?>(null) }
    var menuApp by remember { mutableStateOf<InstalledApp?>(null) }
    var focusedApp by remember { mutableStateOf<InstalledApp?>(null) }
    var editSubmenuApp by remember { mutableStateOf<InstalledApp?>(null) }

    androidx.compose.runtime.LaunchedEffect(yPressRequests) {
        if (yPressRequests > 0 && focusedApp != null) {
            menuApp = focusedApp
        }
    }

    val filtered = apps.filter { app ->
        category == AppCategory.ALL || app.category == category
    }

    // Scroll state for the (only) grid.
    val gridState: LazyGridState = rememberLazyGridState()

    // A–Z fast-scroll (v0.1.12, item 4): the first index in the
    // filtered list for each initial ('#' = starts with a digit or
    // symbol, and sorts first). Letters with no apps are still
    // shown, muted — dragging to one jumps to the nearest letter
    // that has apps.
    val sliderLetters = remember { listOf('#') + ('A'..'Z').toList() }
    val firstIndexForLetter: Map<Char, Int> = remember(filtered) {
        val map = mutableMapOf<Char, Int>()
        filtered.forEachIndexed { index, app ->
            val initial = app.label.firstOrNull()?.uppercaseChar() ?: '#'
            val key = if (initial in 'A'..'Z') initial else '#'
            map.putIfAbsent(key, index)
        }
        map
    }
    val sliderScope = rememberCoroutineScope()
    var dragLetter by remember { mutableStateOf<Char?>(null) }
    fun jumpToLetter(letter: Char) {
        dragLetter = letter
        val target = when (letter) {
            '#' -> firstIndexForLetter['#'] ?: 0
            else -> (letter..'Z').firstNotNullOfOrNull { firstIndexForLetter[it] }
                ?: ('A'..letter).reversed().firstNotNullOfOrNull { firstIndexForLetter[it] }
                ?: firstIndexForLetter['#']
        }
        if (target != null) {
            sliderScope.launch {
                gridState.scrollToItem(target)
            }
        }
    }

    // Tab root: full-screen content like the Games tab — clears the
    // fixed status bar (48dp) and the floating dock (bottomClearance,
    // added as a spacer at the end). v0.1.12: minimal padding so the
    // content runs to the edges (10dp sides); v0.2.0, item 6: bottom
    // padding tightened to 4dp so roughly one more row of apps fits.
    // The left 30dp strip belongs to the A–Z slider, so the content
    // starts after it.
    Box(modifier = modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 34.dp, end = 10.dp, top = 48.dp, bottom = 4.dp)
    ) {
        // Header: "All Apps" title, live installed count + A–Z
        // label, and the category filters on the right. No X button
        // — this is a tab now; Home / dock navigation takes you back.
        // v0.2.2, item 31: the search bar that sat here is gone; the
        // category filters moved up into its row, so the space shows
        // filters instead and the list starts higher. The filters no
        // longer collapse on scroll — they are the header now.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "All Apps",
                    style = OverclockedTypography.titleLarge.copy(
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = OverclockedColors.TextPrimary
                )
                // v0.2.0, item 6: the footer strip is gone, so the
                // filtered count it used to show lives here instead.
                Text(
                    text = if (category != AppCategory.ALL) {
                        "Showing ${filtered.size} of ${apps.size} apps · Sorted A–Z"
                    } else {
                        "${apps.size} installed · Sorted A–Z"
                    },
                    style = OverclockedTypography.bodyMedium.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = OverclockedColors.TextMuted
                )
            }
            // Category filters (item 8): mockup pills — transparent,
            // hairline border, selected = light pill with dark text.
            // A horizontal row that scrolls if the five pills ever
            // outgrow the space beside the title.
            // v0.3.0: the redesign's segmented pill track.
            Box(Modifier.weight(1f)) {
                com.overclocked.launcher.ui.components.SegTrack {
                    DRAWER_FILTERS.forEach { cat ->
                        com.overclocked.launcher.ui.components.SegPill(cat.label, cat == category, onClick = { category = cat })
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        // The app list itself — grid only (v0.2.0, item 6): the
        // mockup's 8-column icon grid. Empty state matches the
        // mockup's centered note.
        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                // v0.2.2, item 31: search is gone, so the empty
                // state is category-only — no "try a different
                // search" wording.
                Text(
                    "No apps in this category yet.",
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted
                )
            }
        } else {
            // The app grid itself (v0.1.12, item 4): 8 columns
            // of bigger Cocoon-style tiles — 72dp icons, 12sp
            // labels — so each app has more presence and more
            // apps fit across a landscape screen.
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(6),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.packageName }, contentType = { "app" }) { app ->
                    GridAppTile(
                        app = app,
                        onClick = { onLaunchApp(app) },
                        onLongClick = { menuApp = app },
                        modifier = Modifier.onFocusChanged { if (it.isFocused) focusedApp = app }
                    )
                }
            }
        }

        // v0.2.0, item 6: the footer strip is gone — no hairline
        // divider at the bottom of the list, no status/hints row —
        // so that space goes to showing more apps. The filtered
        // count now lives in the header subtitle; the tab hints
        // (tap to open, long-press for options) are covered by the
        // same hints on the Games tab.
        // Clearance so the last content scrolls above the floating dock.
        Spacer(modifier = Modifier.height(bottomClearance))
    }

    // A–Z fast-scroll slider (v0.1.12, item 4): a narrow strip on
    // the LEFT edge, letters top to bottom ('#' first, then A–Z).
    // Drag with a finger — the letter under the finger shows in a
    // bubble and the list jumps to the first app with that initial.
    // Letters present in the list are accent; the rest are muted.
    if (filtered.isNotEmpty()) {
        val accent = LocalAccentColor.current
        // v0.2.1, item 24: the rail used to fill the whole height, so
        // '#' and 'A' slid up under the pinned 48dp status bar. It is
        // now padded clear of the bar (60dp top, 8dp bottom) so every
        // letter sits fully below it. The padding insets the Column,
        // so the drag detector lives on the Column itself — its
        // size.height is the letters' own span, which is what the
        // letter mapping divides by (padding on the outer Box alone
        // would leave the Box's size.height at full height and shift
        // every letter's hit zone down by the top inset).
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .padding(top = 60.dp, bottom = 8.dp)
                .width(30.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(filtered) {
                        var dragY = 0f
                        detectDragGestures(
                            onDragStart = { offset ->
                                dragY = offset.y
                                val idx = ((dragY / size.height) * sliderLetters.size)
                                    .toInt().coerceIn(0, sliderLetters.size - 1)
                                jumpToLetter(sliderLetters[idx])
                            },
                            onDrag = { _, dragAmount ->
                                dragY = (dragY + dragAmount.y)
                                    .coerceIn(0f, size.height.toFloat())
                                val idx = ((dragY / size.height) * sliderLetters.size)
                                    .toInt().coerceIn(0, sliderLetters.size - 1)
                                jumpToLetter(sliderLetters[idx])
                            },
                            onDragEnd = { dragLetter = null },
                            onDragCancel = { dragLetter = null }
                        )
                    },
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                sliderLetters.forEach { letter ->
                    val present = firstIndexForLetter.containsKey(letter)
                    Text(
                        text = letter.toString(),
                        style = OverclockedTypography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = if (present) FontWeight.Bold else FontWeight.Normal
                        ),
                        color = if (present) accent
                        else OverclockedColors.TextMuted.copy(alpha = 0.45f)
                    )
                }
            }
            // Letter bubble while dragging — sits just right of the
            // slider so the finger never covers it.
            dragLetter?.let { letter ->
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = 34.dp)
                        .size(44.dp)
                        .background(accent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = letter.toString(),
                        style = OverclockedTypography.titleLarge,
                        color = accent.readableOn()
                    )
                }
            }
        }
    }
    }

    // Long-press options menu for one app.
    menuApp?.let { target ->
        val isFav = target.packageName in favoriteAppPackages
        OptionsMenuSheet(
            title = target.label,
            subtitle = target.packageName,
            options = listOf(
                MenuOption("Launch") { menuApp = null; onLaunchApp(target) },
                MenuOption("Edit…") { menuApp = null; editSubmenuApp = target },
                MenuOption(if (isFav) "Unfavorite" else "Favorite") {
                    menuApp = null
                    onToggleFavoriteApp(target)
                },
                MenuOption("Pin to home") { menuApp = null; onPinApp(target) },
                MenuOption("App info") { menuApp = null; onAppInfo(target) },
                MenuOption("Uninstall") { menuApp = null; onUninstall(target) }
            ),
            onDismiss = { menuApp = null }
        )
    }

    editSubmenuApp?.let { target ->
        val customArt = com.overclocked.launcher.ui.components.LocalAppArtwork.current[target.packageName]
        OptionsMenuSheet(
            title = "Edit ${target.label}",
            subtitle = target.packageName,
            options = listOf(
                MenuOption("Edit artwork (SteamGridDB)") { editSubmenuApp = null; onEditAppArtwork(target) },
                MenuOption("Edit metadata…") { editSubmenuApp = null; onEditAppMetadata(target) },
                MenuOption(
                    if (target.isGame(appGameOverrides)) "Mark as app" else "Mark as game"
                ) { editSubmenuApp = null; onSetAppGame(target, !target.isGame(appGameOverrides)) },
                MenuOption("Set category…") { editSubmenuApp = null; categoryTarget = target },
            ) + (if (customArt != null) listOf(
                MenuOption("Reset artwork") { editSubmenuApp = null; onResetAppArtwork(target) }
            ) else emptyList()),
            onDismiss = { editSubmenuApp = null }
        )
    }

    // Category picker for one app (long-press → Set category…).
    categoryTarget?.let { target ->
        CategoryPickerSheet(
            app = target,
            onPick = { picked ->
                onSetCategory(target, picked)
                categoryTarget = null
            },
            onDismiss = { categoryTarget = null }
        )
    }
}

/**
 * Square grid tile (v0.1.12, item 4 — bigger Cocoon-style tiles):
 * borderless and transparent — just the real icon (72dp, 18dp
 * corners) and the name underneath, 12sp semibold. Tap launches;
 * long-press opens the options menu (open, pin, set category, app
 * info, uninstall) — pinning lives there, not on the tile.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GridAppTile(
    app: InstalledApp,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Layout A (0.5.5): squircle icon on a tile back that follows
    // the tile-transparency setting, apps front and center.
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(com.overclocked.launcher.ui.theme.tileCardColor())
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .focusOutline()
            .padding(horizontal = 8.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        com.overclocked.launcher.ui.components.AppIconTile(app.label, app.icon, 72.dp, packageName = app.packageName)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = app.label,
            style = OverclockedTypography.bodyMedium.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = OverclockedColors.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/** Bottom sheet to set one app's category by hand (or back to Auto). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryPickerSheet(
    app: InstalledApp,
    onPick: (AppCategory?) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalAccentColor.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        // v0.3.0: glass sheet with an accent hairline, like the control center.
        containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        scrimColor = com.overclocked.launcher.ui.components.ModalVeil,
        sheetMaxWidth = 760.dp,
        modifier = Modifier.then(com.overclocked.launcher.ui.components.sheetEdge())
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            Kicker("Set category")
            Spacer(modifier = Modifier.height(8.dp))
            Text(app.label, style = OverclockedTypography.titleLarge, color = OverclockedColors.TextPrimary)
            Text(
                app.packageName,
                style = OverclockedTypography.bodyMedium,
                color = OverclockedColors.TextMuted
            )
            Spacer(modifier = Modifier.height(16.dp))
            listOf(
                AppCategory.EMULATORS,
                AppCategory.GAMES,
                AppCategory.MEDIA,
                AppCategory.TOOLS
            ).forEach { cat ->
                val selected = app.category == cat
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .focusOutline(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected) accent else OverclockedColors.CardElevated
                    ),
                    onClick = { onPick(cat) }
                ) {
                    Text(
                        text = cat.label,
                        modifier = Modifier.padding(14.dp),
                        style = OverclockedTypography.bodyLarge,
                        color = if (selected) accent.readableOn() else OverclockedColors.TextPrimary
                    )
                }
            }
            Card(
                modifier = Modifier.fillMaxWidth().focusOutline(),
                colors = CardDefaults.cardColors(containerColor = OverclockedColors.CardElevated),
                onClick = { onPick(null) }
            ) {
                Text(
                    text = "Auto. Let the launcher decide",
                    modifier = Modifier.padding(14.dp),
                    style = OverclockedTypography.bodyLarge,
                    color = OverclockedColors.TextPrimary
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
