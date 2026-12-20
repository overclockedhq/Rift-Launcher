package com.overclocked.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.overclocked.launcher.ui.theme.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.CcIcons
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.AppCategory
import com.overclocked.launcher.data.HomeLayoutMode
import com.overclocked.launcher.data.HomePage
import com.overclocked.launcher.data.HomePageKind
import com.overclocked.launcher.data.InstalledApp
import com.overclocked.launcher.data.gridRows
import com.overclocked.launcher.data.spanCols
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.readableOn

/**
 * Round 2 (Dec 12, 2026): the Home and All Apps Y menus rebuilt to
 * the approved mockups, in the same wide-sheet language as the
 * console settings sheet (see MenuSheetKit). Presentation only —
 * every action is one the old Y menus already ran. Chris approved
 * all three mockup decisions as mocked: contextual rows on top,
 * All Apps Edit expanded, destructive buttons last — and the
 * top-right B Back button stripped everywhere (the footer hints
 * carry B).
 */

/** One row of the Home sheet's contextual band. */
data class CtxRow(
    val icon: ImageVector,
    val label: String,
    val sublabel: String? = null,
    val chevron: Boolean = false,
    val toggle: Boolean? = null,
    val monoValue: String? = null,
    val primary: Boolean = false,
    val enabled: Boolean = true,
    /** Toggles and steppers stay in the sheet; navigation dismisses. */
    val dismissOnClick: Boolean = true,
    /** Home refresh: destructive row styling + a key-cap badge. */
    val danger: Boolean = false,
    val badge: String? = null,
    /** Fix round: chosen-value row (Source picks) + identity tint. */
    val selected: Boolean = false,
    val tint: Color? = null,
    val onClick: () -> Unit
)

/**
 * Home refresh (Dec 19, 2026): the Home Y sheets as right-side
 * panels (see [HomeRightPanel]). One sheet composable serves
 * the three Y targets, shaped by its parameters:
 * - Y on a widget: Size segmented + the widget's own rows +
 *   Arrange (move / move to page / remove); [showHomeSections]
 *   is false.
 * - Y on a pinned game/app: its rows + pin style picker + pin
 *   size + organize rows; [showHomeSections] is false.
 * - Y on Home itself: Add / Look / Layout / Pages.
 * The [CtxRow] API is unchanged, so MainActivity's row
 * construction keeps working; rows render through
 * [HomeSheetRow] now.
 */
@Composable
fun HomeMenuSheet(
    contextualWhere: String?,
    contextualTitle: String?,
    contextualRows: List<CtxRow>,
    layoutMode: HomeLayoutMode,
    onLayoutModeSelected: (HomeLayoutMode) -> Unit,
    pages: List<HomePage>,
    currentPage: Int,
    tileCounts: List<Int>,
    onSelectPage: (Int) -> Unit,
    onDeletePage: (Int) -> Unit,
    onAddPage: (HomePageKind) -> Unit,
    onPagesOverview: () -> Unit,
    onAddWidget: () -> Unit,
    onEditHome: () -> Unit,
    onDismiss: () -> Unit,
    headerKicker: String? = null,
    headerTitle: String? = null,
    headerSub: String? = null,
    headerThumb: (@Composable () -> Unit)? = null,
    showHomeSections: Boolean = true,
    sizeLabel: String = "Size",
    sizeOptions: List<String>? = null,
    sizeSelectedIndex: Int = 1,
    onSizeSelected: ((Int) -> Unit)? = null,
    pinStyleSection: (@Composable () -> Unit)? = null,
    arrangeLabel: String = "Arrange",
    arrangeRows: List<CtxRow> = emptyList(),
    moveToPageCurrent: Int? = null,
    onMoveToPage: ((Int) -> Unit)? = null,
    addRows: List<CtxRow> = emptyList(),
    wallpaperLabel: String? = null,
    onWallpaper: (() -> Unit)? = null,
    tileTransparencyIndex: Int = 1,
    onTileTransparency: ((Int) -> Unit)? = null
) {
    val accent = LocalAccentColor.current
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(50)
        runCatching { firstFocus.requestFocus() }
    }
    // Delete-this-page two-tap confirm, armed in the sheet.
    var deleteArmed by remember { mutableStateOf(false) }
    LaunchedEffect(currentPage) { deleteArmed = false }
    // First focus lands on the first contextual row when there
    // is one, else the size segmented, else Add widget.
    val sizeFirst = contextualRows.isEmpty() && sizeOptions != null

    HomeRightPanel(
        onDismiss = onDismiss,
        footerHints = listOf(
            ControllerHint("A", "Select", MenuSheetColors.Green),
            ControllerHint("B", "Back", OverclockedColors.Bad),
            ControllerHint("Stick / D-pad", "Navigate", null)
        ),
        footerRightContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HintGlyph("LB", null)
                Spacer(Modifier.width(5.dp))
                HintGlyph("RB", null)
                Spacer(Modifier.width(7.dp))
                Text(
                    "cycle the bottom dock — never home pages",
                    style = sans(11.5f, 600, MenuSheetColors.Faint),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        header = {
            HomePanelHeader(
                kicker = headerKicker ?: contextualWhere ?: "Home options",
                title = headerTitle ?: contextualTitle ?: "Home",
                sub = headerSub ?: "Page ${currentPage + 1} of ${pages.size}",
                thumb = headerThumb ?: {
                    Icon(
                        CcIcons.Home,
                        contentDescription = null,
                        tint = accent.readableOn(),
                        modifier = Modifier.size(26.dp)
                    )
                }
            )
        }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Size: S/M/L segmented wired to the real grid resize.
            if (sizeOptions != null && onSizeSelected != null) {
                Column {
                    HomeSectionLabel(sizeLabel, sizeOptions.getOrNull(sizeSelectedIndex))
                    Spacer(Modifier.height(10.dp))
                    HomeSegmented(
                        options = sizeOptions,
                        selectedIndex = sizeSelectedIndex,
                        onSelect = onSizeSelected,
                        firstFocus = if (sizeFirst) firstFocus else null
                    )
                }
            }

            // The focused item's own rows.
            if (contextualRows.isNotEmpty()) {
                Column {
                    HomeSectionLabel(contextualWhere ?: "Options")
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        contextualRows.forEachIndexed { index, row ->
                            HomeSheetRow(
                                icon = row.icon,
                                label = row.label,
                                sublabel = row.sublabel,
                                badge = row.badge,
                                chevron = row.chevron,
                                toggle = row.toggle,
                                monoValue = row.monoValue,
                                primary = row.primary,
                                enabled = row.enabled,
                                danger = row.danger,
                                selected = row.selected,
                                tint = row.tint,
                                firstFocus = if (index == 0) firstFocus else null,
                                onClick = {
                                    row.onClick()
                                    if (row.dismissOnClick) onDismiss()
                                }
                            )
                        }
                    }
                }
            }

            // Pin style picker (Y on a pinned game/app).
            pinStyleSection?.invoke()

            // Arrange / Organize rows + Move to page chips.
            if (arrangeRows.isNotEmpty() || onMoveToPage != null) {
                Column {
                    HomeSectionLabel(arrangeLabel)
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        arrangeRows.forEach { row ->
                            HomeSheetRow(
                                icon = row.icon,
                                label = row.label,
                                sublabel = row.sublabel,
                                badge = row.badge,
                                chevron = row.chevron,
                                toggle = row.toggle,
                                monoValue = row.monoValue,
                                primary = row.primary,
                                enabled = row.enabled,
                                danger = row.danger,
                                selected = row.selected,
                                tint = row.tint,
                                onClick = {
                                    row.onClick()
                                    if (row.dismissOnClick) onDismiss()
                                }
                            )
                        }
                    }
                    if (onMoveToPage != null && pages.size > 1) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "MOVE TO PAGE",
                            style = mono(10f, 700, MenuSheetColors.Faint, 0.19f)
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pages.forEachIndexed { index, page ->
                                SheetPill(
                                    label = page.name,
                                    selected = index == moveToPageCurrent,
                                    enabled = index != moveToPageCurrent,
                                    onClick = { onMoveToPage(index); onDismiss() }
                                )
                            }
                        }
                    }
                }
            }

            if (showHomeSections) {
                // Add: widget / app or game / picture / edit.
                Column {
                    HomeSectionLabel("Add")
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HomeSheetRow(
                            icon = CcIcons.Plus,
                            label = "Add widget",
                            sublabel = "Every widget previews itself",
                            primary = true,
                            firstFocus = if (contextualRows.isEmpty() && !sizeFirst) firstFocus else null,
                            onClick = { onAddWidget(); onDismiss() }
                        )
                        addRows.forEach { row ->
                            HomeSheetRow(
                                icon = row.icon,
                                label = row.label,
                                sublabel = row.sublabel,
                                badge = row.badge,
                                chevron = row.chevron,
                                toggle = row.toggle,
                                monoValue = row.monoValue,
                                primary = row.primary,
                                enabled = row.enabled,
                                danger = row.danger,
                                selected = row.selected,
                                tint = row.tint,
                                onClick = {
                                    row.onClick()
                                    if (row.dismissOnClick) onDismiss()
                                }
                            )
                        }
                        HomeSheetRow(
                            icon = CcIcons.Pencil,
                            label = "Edit tiles",
                            sublabel = "Move, resize and remove tiles",
                            chevron = true,
                            onClick = { onEditHome(); onDismiss() }
                        )
                    }
                }

                // Look: wallpaper + tile transparency.
                Column {
                    HomeSectionLabel("Look")
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HomeSheetRow(
                            icon = CcIcons.ImageIcon,
                            label = "Wallpaper",
                            sublabel = "Behind the whole launcher",
                            monoValue = wallpaperLabel,
                            chevron = true,
                            onClick = { onWallpaper?.invoke(); onDismiss() }
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "TILE TRANSPARENCY",
                        style = mono(10f, 700, MenuSheetColors.Faint, 0.19f)
                    )
                    Spacer(Modifier.height(8.dp))
                    HomeSegmented(
                        options = listOf("Solid", "Glass", "Clear"),
                        selectedIndex = tileTransparencyIndex,
                        onSelect = { onTileTransparency?.invoke(it) }
                    )
                }

                // Layout: all three modes preserved (Chris,
                // Dec 19) — Down / Right / Pages segmented with
                // the mini diagrams under it.
                Column {
                    HomeSectionLabel("Layout", layoutMode.label)
                    Spacer(Modifier.height(10.dp))
                    HomeSegmented(
                        options = listOf("Down", "Right", "Pages"),
                        selectedIndex = when (layoutMode) {
                            HomeLayoutMode.SCROLL_DOWN -> 0
                            HomeLayoutMode.SCROLL_RIGHT -> 1
                            HomeLayoutMode.PAGES -> 2
                        },
                        onSelect = { index ->
                            onLayoutModeSelected(
                                when (index) {
                                    0 -> HomeLayoutMode.SCROLL_DOWN
                                    1 -> HomeLayoutMode.SCROLL_RIGHT
                                    else -> HomeLayoutMode.PAGES
                                }
                            )
                        }
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HomeLayoutMode.entries.forEach { mode ->
                            val selected = mode == layoutMode
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(
                                        if (selected) accent.copy(alpha = 0.10f)
                                        else Color.White.copy(alpha = 0.035f),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) accent
                                        else Color.White.copy(alpha = 0.09f),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onLayoutModeSelected(mode) }
                                    .focusOutline()
                                    .padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                LayoutDiagram(mode, selected)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    when (mode) {
                                        HomeLayoutMode.SCROLL_DOWN -> "One long home"
                                        HomeLayoutMode.SCROLL_RIGHT -> "Columns run sideways"
                                        HomeLayoutMode.PAGES -> "Separate pages"
                                    },
                                    style = sans(10.5f, 700, MenuSheetColors.Faint),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Pages: mini-grids (coral cell = hero), add-page
                // templates, delete (Page 1 locked).
                Column {
                    HomeSectionLabel("Pages", "${currentPage + 1} / ${pages.size}")
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        pages.chunked(3).forEach { rowPages ->
                            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                rowPages.forEach { page ->
                                    val index = pages.indexOf(page)
                                    val isCurrent = index == currentPage
                                    val tiles = tileCounts.getOrElse(index) { 0 }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .background(
                                                if (isCurrent) accent.copy(alpha = 0.10f)
                                                else Color.White.copy(alpha = 0.035f),
                                                RoundedCornerShape(12.dp)
                                            )
                                            .border(
                                                if (isCurrent) 2.dp else 1.dp,
                                                if (isCurrent) accent
                                                else Color.White.copy(alpha = 0.09f),
                                                RoundedCornerShape(12.dp)
                                            )
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onSelectPage(index); onDismiss() }
                                            .focusOutline()
                                            .padding(10.dp)
                                    ) {
                                        PageThumbGrid(tiles)
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            page.name,
                                            style = riftTitle(13.5f, 700, MenuSheetColors.Text),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            if (isCurrent) "CURRENT · $tiles TILES" else "$tiles TILES",
                                            style = mono(
                                                10.5f, 600,
                                                if (isCurrent) accent else MenuSheetColors.Faint
                                            ),
                                            maxLines = 1
                                        )
                                    }
                                }
                                repeat(3 - rowPages.size) { Spacer(modifier = Modifier.weight(1f)) }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(9.dp))
                    SheetButton(
                        "Pages overview", CcIcons.Layers,
                        onClick = { onPagesOverview(); onDismiss() },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        "ADD PAGE",
                        style = mono(10f, 700, MenuSheetColors.Faint, 0.19f)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SheetButton(
                            "Achievements", CcIcons.Trophy,
                            onClick = { onAddPage(HomePageKind.ACHIEVEMENTS); onDismiss() },
                            modifier = Modifier.weight(1f)
                        )
                        SheetButton(
                            "Widgets", CcIcons.GridIcon,
                            onClick = { onAddPage(HomePageKind.WIDGETS); onDismiss() },
                            modifier = Modifier.weight(1f)
                        )
                        SheetButton(
                            "Blank", CcIcons.Plus,
                            onClick = { onAddPage(HomePageKind.BLANK); onDismiss() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    // Delete this page: two-tap confirm; Page 1's
                    // button stays visible, disabled, with its reason.
                    val canDelete = currentPage > 0 && pages.size > 1
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 46.dp)
                            .background(
                                if (canDelete) MenuSheetColors.Danger.copy(alpha = 0.10f)
                                else Color.Transparent,
                                RoundedCornerShape(12.dp)
                            )
                            .border(
                                1.dp,
                                if (canDelete) MenuSheetColors.Danger.copy(alpha = 0.45f)
                                else Color.White.copy(alpha = 0.09f),
                                RoundedCornerShape(12.dp)
                            )
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = canDelete) {
                                if (deleteArmed) {
                                    onDeletePage(currentPage)
                                    onDismiss()
                                } else {
                                    deleteArmed = true
                                }
                            }
                            .focusOutline()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            CcIcons.Trash,
                            contentDescription = null,
                            tint = if (canDelete) MenuSheetColors.Danger else MenuSheetColors.Faint,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            when {
                                !canDelete -> "Page 1 cannot be deleted"
                                deleteArmed ->
                                    "Delete ${pages.getOrNull(currentPage)?.name ?: "page"} and its ${tileCounts.getOrElse(currentPage) { 0 }} tiles? Tap again"
                                else -> "Delete this page"
                            },
                            style = sans(
                                13f, 800,
                                if (canDelete) MenuSheetColors.Danger else MenuSheetColors.Faint
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/** S/M/L options for a widget type (Cluster Tune and Storage stop at M). */
fun homeSizeOptionsFor(type: com.overclocked.launcher.data.HomeWidgetType): List<String> =
    if (type == com.overclocked.launcher.data.HomeWidgetType.DRIVE_MODES ||
        type == com.overclocked.launcher.data.HomeWidgetType.STORAGE
    ) {
        listOf("S", "M")
    } else {
        listOf("S", "M", "L")
    }

/**
 * S/M/L options for one placed widget: the storage stat stops
 * at M like the Storage widget (fix round clamp); every other
 * widget follows its type.
 */
fun homeSizeOptionsForWidget(widget: com.overclocked.launcher.data.HomeWidget): List<String> =
    if (widget.type == com.overclocked.launcher.data.HomeWidgetType.STAT &&
        widget.target == "storage"
    ) {
        listOf("S", "M")
    } else {
        homeSizeOptionsFor(widget.type)
    }

/** The picker's size class for a widget type. */
fun homeSizeClassLabel(type: com.overclocked.launcher.data.HomeWidgetType): String = when (type) {
    com.overclocked.launcher.data.HomeWidgetType.GAME,
    com.overclocked.launcher.data.HomeWidgetType.APP,
    com.overclocked.launcher.data.HomeWidgetType.BATTERY_FORECAST,
    com.overclocked.launcher.data.HomeWidgetType.TODAY_SESSION,
    com.overclocked.launcher.data.HomeWidgetType.UPDATES,
    com.overclocked.launcher.data.HomeWidgetType.ACHIEVEMENT_GAME,
    com.overclocked.launcher.data.HomeWidgetType.PICK_FOR_ME -> "Square"
    com.overclocked.launcher.data.HomeWidgetType.STAT -> "Stat"
    else -> "Wide"
}

/** The S/M/L grid preset for a widget type (picker presets). */
fun homeSizePreset(
    type: com.overclocked.launcher.data.HomeWidgetType,
    index: Int
): com.overclocked.launcher.data.TileSize = when (homeSizeClassLabel(type)) {
    "Square" -> when (index) {
        0 -> com.overclocked.launcher.data.TileSize(1f / 6f, 96f)
        2 -> com.overclocked.launcher.data.TileSize(3f / 6f, 288f)
        else -> com.overclocked.launcher.data.TileSize(2f / 6f, 192f)
    }
    "Stat" -> when (index) {
        0 -> com.overclocked.launcher.data.TileSize(1f / 6f, 96f)
        2 -> com.overclocked.launcher.data.TileSize(2f / 6f, 192f)
        else -> com.overclocked.launcher.data.TileSize(2f / 6f, 96f)
    }
    else -> when (index) {
        0 -> com.overclocked.launcher.data.TileSize(2f / 6f, 192f)
        2 -> com.overclocked.launcher.data.TileSize(4f / 6f, 288f)
        else -> com.overclocked.launcher.data.TileSize(4f / 6f, 192f)
    }
}

/** The nearest S/M/L index for a widget's stored footprint. */
fun homeSizeIndexFor(widget: com.overclocked.launcher.data.HomeWidget): Int {
    val options = homeSizeOptionsForWidget(widget)
    val span = widget.size.spanCols()
    val rows = widget.size.gridRows()
    var best = 0
    var bestDist = Int.MAX_VALUE
    options.indices.forEach { index ->
        val preset = homeSizePreset(widget.type, index)
        val dist = kotlin.math.abs(span - preset.spanCols()) +
            kotlin.math.abs(rows - preset.gridRows())
        if (dist < bestDist) {
            bestDist = dist
            best = index
        }
    }
    return best
}

/**
 * The pin style picker (home refresh): Box art / Hero / Logo
 * preview cards with live art from the real slots and a
 * CURRENT badge on the selected look. Selecting applies live
 * through the caller's setGameHomeLook / setAppHomeLook.
 */
@Composable
fun HomePinStyleSection(
    current: com.overclocked.launcher.data.GameHomeLook,
    coverPath: String?,
    heroPath: String?,
    logoPath: String?,
    onSelect: (com.overclocked.launcher.data.GameHomeLook) -> Unit
) {
    val accent = LocalAccentColor.current
    val context = androidx.compose.ui.platform.LocalContext.current
    Column {
        HomeSectionLabel("Pin style", current.label)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            com.overclocked.launcher.data.GameHomeLook.entries.forEach { look ->
                val selected = look == current
                // Fix round (Note 9): the Auto card previews
                // the face Auto resolves to at this card's own
                // wide aspect (hero + logo), so the pick reads
                // as live art, not a placeholder.
                val artPath = when (look) {
                    com.overclocked.launcher.data.GameHomeLook.COVER -> coverPath
                    com.overclocked.launcher.data.GameHomeLook.AUTO,
                    com.overclocked.launcher.data.GameHomeLook.HERO,
                    com.overclocked.launcher.data.GameHomeLook.LOGO -> heroPath ?: coverPath
                }
                val art = rememberArtworkBitmap(context, artPath, maxDim = 320)
                val logo = rememberArtworkBitmap(
                    context,
                    if (look == com.overclocked.launcher.data.GameHomeLook.LOGO ||
                        look == com.overclocked.launcher.data.GameHomeLook.AUTO
                    ) logoPath else null,
                    maxDim = 320
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .background(
                            if (selected) accent.copy(alpha = 0.10f)
                            else Color.White.copy(alpha = 0.035f),
                            RoundedCornerShape(12.dp)
                        )
                        .border(
                            if (selected) 2.dp else 1.dp,
                            if (selected) accent else Color.White.copy(alpha = 0.09f),
                            RoundedCornerShape(12.dp)
                        )
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(look) }
                        .focusOutline()
                        .padding(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(72.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(
                                androidx.compose.ui.graphics.Brush.linearGradient(
                                    listOf(accent.copy(alpha = 0.28f), Color(0xFF1A1920))
                                )
                            )
                    ) {
                        if (art != null) {
                            androidx.compose.foundation.Image(
                                bitmap = art,
                                contentDescription = look.label,
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().fillMaxHeight()
                            )
                        }
                        if (logo != null) {
                            Box(Modifier.fillMaxWidth().fillMaxHeight().background(Color.Black.copy(alpha = 0.35f)))
                            androidx.compose.foundation.Image(
                                bitmap = logo,
                                contentDescription = look.label,
                                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                modifier = Modifier.fillMaxWidth().fillMaxHeight().padding(10.dp)
                            )
                        }
                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(5.dp)
                                    .background(Color(0xFFF2D06B), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    "CURRENT",
                                    style = mono(8.5f, 800, Color(0xFF2A1D04)),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(7.dp))
                    Text(
                        when (look) {
                            com.overclocked.launcher.data.GameHomeLook.AUTO -> "Auto"
                            com.overclocked.launcher.data.GameHomeLook.COVER -> "Box art"
                            com.overclocked.launcher.data.GameHomeLook.HERO -> "Hero"
                            com.overclocked.launcher.data.GameHomeLook.LOGO -> "Logo"
                        },
                        style = sans(12.5f, 800, MenuSheetColors.Text),
                        maxLines = 1
                    )
                    Text(
                        when (look) {
                            com.overclocked.launcher.data.GameHomeLook.AUTO -> "Adapts to tile size"
                            com.overclocked.launcher.data.GameHomeLook.COVER -> "Cover art fills the pin"
                            com.overclocked.launcher.data.GameHomeLook.HERO -> "Wide key art"
                            com.overclocked.launcher.data.GameHomeLook.LOGO -> "Logo over hero art"
                        },
                        style = sans(10.5f, 600, MenuSheetColors.Faint),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Fix round (Dec 19, 2026, Note 12): the X panel for home tiles
 * that are not flow widgets — strip stats and the Cluster Tune
 * section card. Same Home Options glass pattern as every other
 * X panel: right-side sheet, kicker header, icon-tile rows,
 * hint footer. Rows are [CtxRow]s like [HomeMenuSheet]'s.
 */
@Composable
fun HomeTileOptionsSheet(
    kicker: String,
    title: String,
    sub: String?,
    icon: ImageVector,
    rows: List<CtxRow>,
    sizeOptions: List<String>? = null,
    sizeSelectedIndex: Int = 1,
    onSizeSelected: ((Int) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(50)
        runCatching { firstFocus.requestFocus() }
    }
    HomeRightPanel(
        onDismiss = onDismiss,
        footerHints = listOf(
            ControllerHint("A", "Select", MenuSheetColors.Green),
            ControllerHint("B", "Back", OverclockedColors.Bad),
            ControllerHint("Stick / D-pad", "Navigate", null)
        ),
        header = {
            HomePanelHeader(
                kicker = kicker,
                title = title,
                sub = sub,
                thumb = {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = LocalAccentColor.current.readableOn(),
                        modifier = Modifier.size(26.dp)
                    )
                }
            )
        }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            if (sizeOptions != null && onSizeSelected != null) {
                Column {
                    HomeSectionLabel("Size", sizeOptions.getOrNull(sizeSelectedIndex))
                    Spacer(Modifier.height(10.dp))
                    HomeSegmented(
                        options = sizeOptions,
                        selectedIndex = sizeSelectedIndex,
                        onSelect = onSizeSelected,
                        firstFocus = if (rows.isEmpty()) firstFocus else null
                    )
                }
            }
            if (rows.isNotEmpty()) {
                Column {
                    HomeSectionLabel("Options")
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        rows.forEachIndexed { index, row ->
                            HomeSheetRow(
                                icon = row.icon,
                                label = row.label,
                                sublabel = row.sublabel,
                                badge = row.badge,
                                chevron = row.chevron,
                                toggle = row.toggle,
                                monoValue = row.monoValue,
                                primary = row.primary,
                                enabled = row.enabled,
                                danger = row.danger,
                                selected = row.selected,
                                tint = row.tint,
                                firstFocus = if (index == 0) firstFocus else null,
                                onClick = {
                                    row.onClick()
                                    if (row.dismissOnClick) onDismiss()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Add-to-playlist picker (home refresh): the user's playlists
 * plus a New playlist field, in the Home panel language.
 */
@Composable
fun HomePlaylistPickerSheet(
    gameTitle: String,
    gameId: String,
    playlists: List<com.overclocked.launcher.data.Playlist>,
    onPick: (com.overclocked.launcher.data.Playlist) -> Unit,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(50)
        runCatching { firstFocus.requestFocus() }
    }
    var newName by remember { mutableStateOf("") }
    HomeRightPanel(
        onDismiss = onDismiss,
        header = {
            HomePanelHeader(
                kicker = "Add to playlist",
                title = gameTitle,
                sub = "${playlists.size} ${if (playlists.size == 1) "playlist" else "playlists"}",
                thumb = {
                    Icon(
                        CcIcons.ListIcon,
                        contentDescription = null,
                        tint = LocalAccentColor.current.readableOn(),
                        modifier = Modifier.size(26.dp)
                    )
                }
            )
        }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column {
                HomeSectionLabel("Playlists")
                Spacer(Modifier.height(10.dp))
                if (playlists.isEmpty()) {
                    Text(
                        "No playlists yet — create one below.",
                        style = sans(12.5f, 600, MenuSheetColors.Muted)
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        playlists.forEachIndexed { index, playlist ->
                            val contains = gameId in playlist.gameIds
                            HomeSheetRow(
                                icon = CcIcons.ListIcon,
                                label = playlist.name,
                                sublabel = "${playlist.gameIds.size} ${if (playlist.gameIds.size == 1) "game" else "games"}",
                                monoValue = if (contains) "In playlist" else null,
                                enabled = !contains,
                                firstFocus = if (index == 0) firstFocus else null,
                                onClick = { onPick(playlist); onDismiss() }
                            )
                        }
                    }
                }
            }
            Column {
                HomeSectionLabel("New playlist")
                Spacer(Modifier.height(10.dp))
                StableTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = "Playlist name"
                )
                Spacer(Modifier.height(10.dp))
                HomeSheetRow(
                    icon = CcIcons.Plus,
                    label = "Create and add",
                    sublabel = "Adds $gameTitle to the new playlist",
                    primary = true,
                    enabled = newName.isNotBlank(),
                    onClick = { onCreate(newName.trim()); onDismiss() }
                )
            }
        }
    }
}

/** The layout cards' 58x44 mini diagrams. */
@Composable
private fun LayoutDiagram(mode: HomeLayoutMode, selected: Boolean) {
    val accent = LocalAccentColor.current
    val tileColor = if (selected) accent else MenuSheetColors.RowAlt
    Box(
        modifier = Modifier
            .size(width = 58.dp, height = 44.dp)
            .background(MenuSheetColors.Track, RoundedCornerShape(9.dp))
            .border(1.dp, MenuSheetColors.Line, RoundedCornerShape(9.dp))
            .padding(6.dp)
    ) {
        when (mode) {
            HomeLayoutMode.SCROLL_DOWN -> Column(
                verticalArrangement = Arrangement.spacedBy(3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(3) { DiagramTile(tileColor) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(3) { DiagramTile(tileColor) }
                }
                Icon(
                    androidx.compose.material.icons.Icons.Filled.ArrowDropDown,
                    contentDescription = null,
                    tint = if (selected) accent else MenuSheetColors.Faint,
                    modifier = Modifier.size(12.dp)
                )
            }
            HomeLayoutMode.SCROLL_RIGHT -> Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxHeight()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(2) { DiagramTile(tileColor) }
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(2) { DiagramTile(tileColor) }
                }
                Icon(
                    CcIcons.ChevRight,
                    contentDescription = null,
                    tint = if (selected) accent else MenuSheetColors.Faint,
                    modifier = Modifier.size(12.dp)
                )
            }
            HomeLayoutMode.PAGES -> Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        Modifier
                            .size(width = 18.dp, height = 22.dp)
                            .border(1.5.dp, tileColor, RoundedCornerShape(3.dp))
                    )
                    Box(
                        Modifier
                            .size(width = 18.dp, height = 22.dp)
                            .border(1.5.dp, tileColor, RoundedCornerShape(3.dp))
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        Modifier
                            .size(4.dp)
                            .background(if (selected) accent else MenuSheetColors.Faint, CircleShape)
                    )
                    Box(
                        Modifier
                            .size(4.dp)
                            .background(MenuSheetColors.Faint, CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
private fun DiagramTile(color: Color) {
    Box(
        Modifier
            .size(width = 12.dp, height = 8.dp)
            .background(color, RoundedCornerShape(2.dp))
    )
}

/** A page thumbnail's 4x3 mini-grid: filled cells = tile count. */
@Composable
private fun PageThumbGrid(tileCount: Int) {
    val accent = LocalAccentColor.current
    val filled = tileCount.coerceIn(0, 12)
    // Scattered fill order so the miniature reads like a real page.
    val order = listOf(0, 5, 2, 9, 3, 7, 1, 10, 4, 8, 6, 11)
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(3) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(4) { col ->
                    val cell = row * 4 + col
                    val fillIndex = order.indexOf(cell)
                    val isFilled = fillIndex < filled
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1.25f)
                            .background(
                                when {
                                    !isFilled -> Color(0xFF17161D)
                                    // Home refresh: the first
                                    // filled cell is the coral
                                    // hero cell; the rest read
                                    // as glass tiles.
                                    fillIndex == 0 -> accent
                                    fillIndex % 4 == 3 -> accent.copy(alpha = 0.38f)
                                    else -> MenuSheetColors.RowAlt
                                },
                                RoundedCornerShape(3.5.dp)
                            )
                    )
                }
            }
        }
    }
}

/**
 * The All Apps Y / long-press menu. Launch, Favorite and Pin come
 * first as one actions row; Edit is expanded inline on the left
 * (artwork, metadata, game/app classification, Reset artwork only
 * when custom art exists); Set category and System sit on the
 * right, Uninstall last.
 */
@Composable
fun AllAppsMenuSheet(
    app: InstalledApp,
    isFavorite: Boolean,
    isGame: Boolean,
    isPinned: Boolean,
    hasCustomArtwork: Boolean,
    onLaunch: () -> Unit,
    onToggleFavorite: () -> Unit,
    onTogglePin: () -> Unit,
    onEditArtwork: () -> Unit,
    onEditMetadata: () -> Unit,
    onSetGame: (Boolean) -> Unit,
    onSetCategory: (AppCategory?) -> Unit,
    onResetArtwork: () -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalAccentColor.current
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(50)
        runCatching { firstFocus.requestFocus() }
    }
    // In-place edits reflect immediately; the caller's app snapshot
    // only refreshes on the next list emit.
    var favorite by remember(app.packageName) { mutableStateOf(isFavorite) }
    var pinned by remember(app.packageName) { mutableStateOf(isPinned) }
    var gameFlag by remember(app.packageName) { mutableStateOf(isGame) }
    var category by remember(app.packageName) { mutableStateOf<AppCategory?>(app.category) }

    MenuSheet(
        onDismiss = onDismiss,
        footerHints = listOf(
            ControllerHint("A", "Select", MenuSheetColors.Green),
            ControllerHint("B", "Back", OverclockedColors.Bad),
            ControllerHint("Y", "Menu", MenuSheetColors.Gold),
            ControllerHint("Stick / D-pad", "Navigate", null)
        ),
        header = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(1.dp, MenuSheetColors.Line, RoundedCornerShape(15.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    AppIconTile(app.label, app.icon, 46.dp, packageName = app.packageName)
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        app.label,
                        style = riftTitle(25f, 700, MenuSheetColors.Text),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            app.packageName,
                            style = mono(12f, 500, MenuSheetColors.Faint),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        // Favorite pill.
                        Row(
                            modifier = Modifier
                                .background(
                                    if (favorite) MenuSheetColors.Gold.copy(alpha = 0.13f)
                                    else MenuSheetColors.Row,
                                    RoundedCornerShape(999.dp)
                                )
                                .border(
                                    1.dp,
                                    if (favorite) MenuSheetColors.Gold.copy(alpha = 0.42f)
                                    else MenuSheetColors.Line,
                                    RoundedCornerShape(999.dp)
                                )
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                CcIcons.Star,
                                contentDescription = null,
                                tint = if (favorite) MenuSheetColors.Gold else MenuSheetColors.Faint,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                if (favorite) "Favorite" else "Not a favorite",
                                style = sans(
                                    11.5f, 800,
                                    if (favorite) MenuSheetColors.Gold else MenuSheetColors.Faint
                                ),
                                maxLines = 1
                            )
                        }
                        // Type pill.
                        Box(
                            modifier = Modifier
                                .background(MenuSheetColors.Row, RoundedCornerShape(999.dp))
                                .border(1.dp, MenuSheetColors.Line, RoundedCornerShape(999.dp))
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                if (gameFlag) "Game" else "App",
                                style = sans(11.5f, 800, MenuSheetColors.Faint),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    ) {
        // Primary actions: Launch · Favorite · Pin.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(top = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            SheetButton(
                "Launch", CcIcons.Play,
                onClick = { onLaunch(); onDismiss() },
                modifier = Modifier.weight(1.25f).heightIn(min = 50.dp).focusRequester(firstFocus),
                primary = true
            )
            SheetButton(
                if (favorite) "Unfavorite" else "Favorite", CcIcons.Star,
                onClick = { favorite = !favorite; onToggleFavorite() },
                modifier = Modifier.weight(1f).heightIn(min = 50.dp)
            )
            SheetButton(
                if (pinned) "Pinned to home" else "Pin to home",
                if (pinned) CcIcons.Check else CcIcons.Pin,
                onClick = { pinned = !pinned; onTogglePin() },
                modifier = Modifier.weight(1f).heightIn(min = 50.dp)
            )
        }

        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val twoColumns = maxWidth >= 840.dp
            val editColumn: @Composable () -> Unit = {
                SheetSection(
                    title = "Edit",
                    note = "How ${app.label} looks and what Rift treats it as — no submenu to dig through.",
                    first = true
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MenuSheetColors.Row)
                                .border(1.dp, MenuSheetColors.Line, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            AppIconTile(app.label, app.icon, 40.dp, packageName = app.packageName)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (hasCustomArtwork) "Custom artwork set" else "Stock icon",
                                style = sans(13.5f, 800, MenuSheetColors.Text)
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                if (hasCustomArtwork) "It shows on the squircle tile in All Apps and on Home."
                                else "The app's own icon shows until you pick artwork.",
                                style = sans(12f, 500, MenuSheetColors.Muted, lineHeight = 1.5f)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MenuActionRow(
                            icon = CcIcons.ImageIcon,
                            label = "Edit artwork",
                            sublabel = "SteamGridDB and your own images",
                            chevron = true,
                            onClick = { onEditArtwork(); onDismiss() }
                        )
                        MenuActionRow(
                            icon = CcIcons.Pencil,
                            label = "Edit metadata",
                            sublabel = "Name and details Rift shows",
                            chevron = true,
                            onClick = { onEditMetadata(); onDismiss() }
                        )
                        MenuActionRow(
                            icon = CcIcons.Swap,
                            label = if (gameFlag) "Mark as app" else "Mark as game",
                            sublabel = if (gameFlag) "Currently treated as a game"
                            else "Currently treated as an app",
                            monoValue = if (gameFlag) "GAME" else "APP",
                            onClick = { gameFlag = !gameFlag; onSetGame(gameFlag) }
                        )
                    }
                    if (hasCustomArtwork) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onResetArtwork(); onDismiss() }
                                .focusOutline()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                CcIcons.Refresh,
                                contentDescription = null,
                                tint = MenuSheetColors.Danger,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Reset artwork",
                                style = sans(13f, 800, MenuSheetColors.Danger)
                            )
                        }
                    }
                }
            }
            val rightColumn: @Composable (Boolean) -> Unit = { rightFirst ->
                SheetSection(
                    title = "Set category",
                    value = when (category) {
                        null -> "All"
                        AppCategory.GAMES -> "Games"
                        else -> category?.label
                    },
                    note = "Which All Apps filter ${app.label} lives under.",
                    first = rightFirst
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        SheetPill(
                            label = "All",
                            selected = category == null,
                            onClick = { category = null; onSetCategory(null) }
                        )
                        SheetPill(
                            label = "Emulators",
                            selected = category == AppCategory.EMULATORS,
                            onClick = { category = AppCategory.EMULATORS; onSetCategory(AppCategory.EMULATORS) }
                        )
                        SheetPill(
                            label = "Games",
                            selected = category == AppCategory.GAMES,
                            onClick = { category = AppCategory.GAMES; onSetCategory(AppCategory.GAMES) }
                        )
                    }
                    Spacer(modifier = Modifier.height(7.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        SheetPill(
                            label = "Media",
                            selected = category == AppCategory.MEDIA,
                            onClick = { category = AppCategory.MEDIA; onSetCategory(AppCategory.MEDIA) }
                        )
                        SheetPill(
                            label = "Tools",
                            selected = category == AppCategory.TOOLS,
                            onClick = { category = AppCategory.TOOLS; onSetCategory(AppCategory.TOOLS) }
                        )
                    }
                }
                SheetSection(
                    title = "System",
                    note = "Android's own screens for this app."
                ) {
                    MenuActionRow(
                        icon = CcIcons.Info,
                        label = "App info",
                        sublabel = "Storage, permissions and version",
                        chevron = true,
                        onClick = { onAppInfo(); onDismiss() }
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 46.dp)
                            .background(MenuSheetColors.Danger.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                            .border(1.dp, MenuSheetColors.Danger.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onUninstall(); onDismiss() }
                            .focusOutline()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            CcIcons.Trash,
                            contentDescription = null,
                            tint = MenuSheetColors.Danger,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Uninstall",
                            style = sans(13f, 800, MenuSheetColors.Danger)
                        )
                    }
                }
            }
            if (twoColumns) {
                Row(modifier = Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Max)) {
                    Column(
                        modifier = Modifier
                            .weight(1.04f)
                            .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 22.dp)
                    ) { editColumn() }
                    Box(
                        Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(MenuSheetColors.Line)
                    )
                    Column(
                        modifier = Modifier
                            .weight(0.96f)
                            .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 22.dp)
                    ) { rightColumn(true) }
                }
            } else {
                Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp)) {
                    editColumn()
                    rightColumn(false)
                }
            }
        }
    }
}
