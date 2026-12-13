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
    val onClick: () -> Unit
)

/**
 * The Home Y menu. [contextualWhere]/[contextualTitle]/[contextualRows]
 * are the band for whatever holds focus (a widget's own rows, a
 * focused game or app's rows, or nothing — the empty-home variant
 * omits the band entirely); Build, Layout and Pages sit below it.
 * One sheet serves both Y entry points.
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
    onDismiss: () -> Unit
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

    MenuSheet(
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
                    style = sans(12f, 600, MenuSheetColors.Faint),
                    maxLines = 1
                )
            }
        },
        header = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(accent)
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(15.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        CcIcons.Home,
                        contentDescription = null,
                        tint = accent.readableOn(),
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        "Home",
                        style = riftTitle(25f, 700, MenuSheetColors.Text),
                        maxLines = 1
                    )
                    Text(
                        "Page ${currentPage + 1} of ${pages.size}",
                        style = mono(12f, 600, MenuSheetColors.Muted),
                        maxLines = 1
                    )
                }
            }
        }
    ) {
        // Contextual band: why you pressed Y, at the top.
        if (contextualRows.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .padding(top = 18.dp)
                    .background(accent.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                    .border(1.dp, accent.copy(alpha = 0.38f), RoundedCornerShape(18.dp))
                    .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 18.dp)
            ) {
                contextualWhere?.let {
                    Text(
                        it.uppercase(),
                        style = mono(10f, 700, accent, 0.19f),
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
                contextualTitle?.let {
                    Text(
                        it,
                        style = riftTitle(17f, 700, MenuSheetColors.Text),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                if (contextualRows.size == 1) {
                    val row = contextualRows.single()
                    MenuActionRow(
                        icon = row.icon,
                        label = row.label,
                        sublabel = row.sublabel,
                        chevron = row.chevron,
                        toggle = row.toggle,
                        monoValue = row.monoValue,
                        primary = row.primary,
                        enabled = row.enabled,
                        firstFocus = firstFocus,
                        onClick = {
                            row.onClick()
                            if (row.dismissOnClick) onDismiss()
                        }
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        contextualRows.chunked(2).forEachIndexed { rowIndex, pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pair.forEachIndexed { colIndex, row ->
                                    MenuActionRow(
                                        icon = row.icon,
                                        label = row.label,
                                        sublabel = row.sublabel,
                                        chevron = row.chevron,
                                        toggle = row.toggle,
                                        monoValue = row.monoValue,
                                        primary = row.primary,
                                        enabled = row.enabled,
                                        modifier = Modifier.weight(1f),
                                        firstFocus = if (rowIndex == 0 && colIndex == 0) firstFocus else null,
                                        onClick = {
                                            row.onClick()
                                            if (row.dismissOnClick) onDismiss()
                                        }
                                    )
                                }
                                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val twoColumns = maxWidth >= 840.dp
            val buildAndLayout: @Composable () -> Unit = {
                SheetSection(
                    title = "Build",
                    note = "What sits on this home.",
                    first = true
                ) {
                    SheetButton(
                        "Add widget", CcIcons.Plus,
                        onClick = { onAddWidget(); onDismiss() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)
                            .then(
                                if (contextualRows.isEmpty()) Modifier.focusRequester(firstFocus)
                                else Modifier
                            ),
                        primary = true
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    MenuActionRow(
                        icon = CcIcons.Pencil,
                        label = "Edit home",
                        sublabel = "Move, resize and remove tiles",
                        chevron = true,
                        onClick = { onEditHome(); onDismiss() }
                    )
                }
                SheetSection(
                    title = "Layout",
                    value = layoutMode.label,
                    note = "How Home moves when it outgrows the screen."
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HomeLayoutMode.entries.forEach { mode ->
                            val selected = mode == layoutMode
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 66.dp)
                                    .background(
                                        if (selected) accent.copy(alpha = 0.16f) else MenuSheetColors.Row,
                                        RoundedCornerShape(15.dp)
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) accent.copy(alpha = 0.72f) else MenuSheetColors.Line,
                                        RoundedCornerShape(15.dp)
                                    )
                                    .clip(RoundedCornerShape(15.dp))
                                    .clickable { onLayoutModeSelected(mode) }
                                    .focusOutline()
                                    .padding(start = 10.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LayoutDiagram(mode, selected)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        mode.label,
                                        style = sans(15f, 800, MenuSheetColors.Text),
                                        maxLines = 1
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        when (mode) {
                                            HomeLayoutMode.SCROLL_DOWN -> "One long home — rows keep going"
                                            HomeLayoutMode.SCROLL_RIGHT -> "Columns run sideways"
                                            HomeLayoutMode.PAGES -> "Separate pages, each with its own tiles"
                                        },
                                        style = sans(11.5f, 600, MenuSheetColors.Faint),
                                        maxLines = 1
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .background(
                                            if (selected) accent else Color.Transparent,
                                            CircleShape
                                        )
                                        .border(
                                            1.5.dp,
                                            if (selected) accent else MenuSheetColors.DashBorder,
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            CcIcons.Check,
                                            contentDescription = null,
                                            tint = accent.readableOn(),
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            val pagesColumn: @Composable (Boolean) -> Unit = { pagesFirst ->
                SheetSection(
                    title = "Pages",
                    value = "${currentPage + 1} / ${pages.size}",
                    note = "Tap a page to jump to it.",
                    first = pagesFirst
                ) {
                    // Thumbnails: a 4x3 mini-grid per page, filled
                    // cells = its tile count (capped at 12).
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
                                                if (isCurrent) accent.copy(alpha = 0.16f)
                                                else MenuSheetColors.Row,
                                                RoundedCornerShape(15.dp)
                                            )
                                            .border(
                                                if (isCurrent) 2.dp else 1.dp,
                                                if (isCurrent) accent else MenuSheetColors.Line,
                                                RoundedCornerShape(15.dp)
                                            )
                                            .clip(RoundedCornerShape(15.dp))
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
                    Text(
                        "MANAGE PAGES",
                        style = mono(10f, 700, MenuSheetColors.Faint, 0.19f)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        pages.forEachIndexed { index, page ->
                            val isCurrent = index == currentPage
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp)
                                    .background(MenuSheetColors.Row, RoundedCornerShape(12.dp))
                                    .border(1.dp, MenuSheetColors.Line, RoundedCornerShape(12.dp))
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectPage(index); onDismiss() }
                                    .focusOutline()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    CcIcons.Dots,
                                    contentDescription = null,
                                    tint = MenuSheetColors.Faint,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    page.name,
                                    style = sans(13.5f, 800, MenuSheetColors.Text),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isCurrent) {
                                    Box(
                                        modifier = Modifier
                                            .background(accent, RoundedCornerShape(999.dp))
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            "Current",
                                            style = sans(10.5f, 800, accent.readableOn())
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                }
                                Text(
                                    "${tileCounts.getOrElse(index) { 0 }} tiles",
                                    style = mono(11.5f, 600, MenuSheetColors.Faint),
                                    maxLines = 1
                                )
                            }
                        }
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
                                else MenuSheetColors.Line,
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
            if (twoColumns) {
                Row(modifier = Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Max)) {
                    Column(
                        modifier = Modifier
                            .weight(0.94f)
                            .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 22.dp)
                    ) { buildAndLayout() }
                    Box(
                        Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(MenuSheetColors.Line)
                    )
                    Column(
                        modifier = Modifier
                            .weight(1.06f)
                            .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 22.dp)
                    ) { pagesColumn(true) }
                }
            } else {
                Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp)) {
                    buildAndLayout()
                    pagesColumn(false)
                }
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
                                    fillIndex % 4 == 3 -> OverclockedColors.Pink.copy(alpha = 0.38f)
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
