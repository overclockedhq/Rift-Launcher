package com.overclocked.launcher.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.data.HomeLayoutMode
import com.overclocked.launcher.data.HomePage
import com.overclocked.launcher.data.HomePageKind
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.focusOutline
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * 0.5.5 home pages host. Wraps the existing unified home grid once
 * per page — tile sizing, spacing and placement inside a page are
 * exactly the pre-pages home; this only decides how pages are
 * reached:
 * - SCROLL_DOWN: the original home, page 0 only (extra pages and
 *   their tiles are kept, just not shown in this mode).
 * - SCROLL_RIGHT: pages side by side on one canvas scrolling right,
 *   next page peeking in.
 * - PAGES: full-screen pages flipped by swipe (LB/RB is handled in
 *   MainActivity; RB from the last page still goes to the library).
 * The last pager/column slot is an "add a page" ghost; choosing a
 * template is the caller's job ([onAddPage]).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomePagesHost(
    mode: HomeLayoutMode,
    pages: List<HomePage>,
    currentPage: Int,
    onPageChange: (Int) -> Unit,
    editing: Boolean,
    onAddPage: (HomePageKind) -> Unit,
    onDeletePage: (Int) -> Unit,
    modifier: Modifier = Modifier,
    pageContent: @Composable (Int) -> Unit
) {
    val pageCount = pages.size.coerceAtLeast(1)
    when (mode) {
        HomeLayoutMode.SCROLL_DOWN -> {
            Box(modifier = modifier) { pageContent(0) }
        }
        HomeLayoutMode.PAGES -> {
            val pagerState = rememberPagerState(
                initialPage = currentPage.coerceIn(0, pageCount - 1),
                pageCount = { pageCount + 1 }
            )
            // LB/RB (MainActivity) and template adds move currentPage;
            // follow it. Swipes report back through settledPage.
            LaunchedEffect(currentPage, pageCount) {
                val target = currentPage.coerceIn(0, pageCount - 1)
                if (pagerState.currentPage != target) pagerState.animateScrollToPage(target)
            }
            LaunchedEffect(pagerState) {
                snapshotFlow { pagerState.settledPage }
                    .distinctUntilChanged()
                    .collect { settled ->
                        if (settled < pageCount && settled != currentPage) onPageChange(settled)
                    }
            }
            Box(modifier = modifier) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    if (page < pageCount) {
                        pageContent(page)
                    } else {
                        AddPageGhost(onAddPage = onAddPage)
                    }
                }
                PageDots(
                    count = pageCount + 1,
                    current = pagerState.currentPage,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp)
                )
                if (editing && currentPage > 0) {
                    TextButton(
                        onClick = { onDeletePage(currentPage) },
                        modifier = Modifier.align(Alignment.TopEnd).padding(top = 44.dp, end = 16.dp)
                            .focusOutline()
                    ) {
                        Text("Delete this page", color = OverclockedColors.TextMuted)
                    }
                }
            }
        }
        HomeLayoutMode.SCROLL_RIGHT -> {
            BoxWithConstraints(modifier = modifier) {
                val pageWidth = maxWidth * 0.92f
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(rememberScrollState())
                ) {
                    for (page in 0 until pageCount) {
                        Box(modifier = Modifier.width(pageWidth).fillMaxHeight()) {
                            pageContent(page)
                        }
                    }
                    Box(modifier = Modifier.width(pageWidth).fillMaxHeight()) {
                        AddPageGhost(onAddPage = onAddPage)
                    }
                }
            }
        }
    }
}

@Composable
private fun PageDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { index ->
            Box(
                modifier = Modifier
                    .size(if (index == current) 8.dp else 6.dp)
                    .clip(CircleShape)
                    .background(
                        if (index == current) LocalAccentColor.current
                        else Color.White.copy(alpha = 0.35f)
                    )
            )
        }
    }
}

/**
 * The ghost page to the right of the last page: pick a template.
 * Templates pre-load ordinary widgets; every tile can be removed
 * in edit mode, and a blank page takes apps, pictures and games.
 */
@Composable
private fun AddPageGhost(onAddPage: (HomePageKind) -> Unit) {
    Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = OverclockedColors.Card),
            modifier = Modifier.fillMaxWidth(0.7f)
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    "Add a page",
                    style = OverclockedTypography.titleLarge,
                    color = OverclockedColors.TextPrimary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Templates just pre-load widgets — remove any tile, or the whole page, any time.",
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted
                )
                Spacer(Modifier.height(16.dp))
                AddPageOption(
                    title = "Achievements page",
                    subtitle = "Points and per-game progress widgets",
                    onClick = { onAddPage(HomePageKind.ACHIEVEMENTS) }
                )
                AddPageOption(
                    title = "Widgets page",
                    subtitle = "Stats, quick settings and favorites widgets",
                    onClick = { onAddPage(HomePageKind.WIDGETS) }
                )
                AddPageOption(
                    title = "Blank page",
                    subtitle = "Start empty — add apps, pictures and games",
                    onClick = { onAddPage(HomePageKind.BLANK) }
                )
            }
        }
    }
}

@Composable
private fun AddPageOption(title: String, subtitle: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().focusOutline()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(title, style = OverclockedTypography.titleMedium, color = OverclockedColors.TextPrimary)
            Text(subtitle, style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextMuted)
        }
    }
    Spacer(Modifier.height(8.dp))
}
