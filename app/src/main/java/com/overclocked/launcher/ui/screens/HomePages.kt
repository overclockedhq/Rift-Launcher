package com.overclocked.launcher.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.border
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
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.launch
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.data.HomeLayoutMode
import com.overclocked.launcher.data.HomePage
import com.overclocked.launcher.data.HomePageKind
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.components.dashedBorder
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.distinctUntilChanged

val LocalHomePageSettled = compositionLocalOf { true }

/**
 * 0.5.5 home pages host. Wraps the existing unified home grid once
 * per page — tile sizing, spacing and placement inside a page are
 * exactly the pre-pages home; this only decides how pages are
 * reached:
 * - SCROLL_DOWN: the original home, page 0 only (extra pages and
 *   their tiles are kept, just not shown in this mode).
 * - SCROLL_RIGHT: one continuous canvas scrolling right — the
 *   home extended, no page boundaries or snapping.
 * - PAGES: full-screen pages flipped by swipe only — LB/RB always
 *   cycle the bottom tabs, never the pages (Chris, Dec 11).
 * The last pager/column slot is an "add a page" ghost; choosing a
 * template is the caller's job ([onAddPage]).
 */
@OptIn(ExperimentalFoundationApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun HomePagesHost(
    mode: HomeLayoutMode,
    pages: List<HomePage>,
    currentPage: Int,
    onPageChange: (Int) -> Unit,
    editing: Boolean,
    // R3 hotfix (Dec 20, 2026): arithmetic grid travel
    // for the settled page — returns true when the press
    // was claimed onto a tile primary / empty cell. The
    // pager asks this before spatial search so D-pad
    // travel is cell-by-cell; only an unclaimed press
    // (grid edge, inner control, stats strip) falls to
    // moveFocus and the edge-flip.
    pageDirectionHandler: (Int, androidx.compose.ui.focus.FocusDirection) -> Boolean =
        { _, _ -> false },
    onAddPage: (HomePageKind) -> Unit,
    onDeletePage: (Int) -> Unit,
    modifier: Modifier = Modifier,
    horizontalMoveTarget: Triple<Float, Float, Int>? = null,
    isPickupActive: Boolean = false,
    externalHorizontalScrollState: ScrollState? = null,
    pageContent: @Composable (Int) -> Unit,
    // Scroll right only: the whole home as ONE continuous canvas
    // (all pages' tiles on a single wide grid), rendered once —
    // no per-page boxes, no peek, no page-width snapping.
    continuousContent: @Composable () -> Unit = {}
) {
    val pageCount = pages.size.coerceAtLeast(1)
    when (mode) {
        HomeLayoutMode.SCROLL_DOWN -> {
            // The page fills the host. UnifiedHomeScreen owns the
            // vertical scroll; an unbounded child made that column
            // as tall as its content, so max scroll stayed 0 and
            // edit-mode follow never moved the viewport.
            Box(modifier = modifier.fillMaxSize()) {
                Box(modifier = Modifier.fillMaxSize()) { pageContent(0) }
            }
        }
        HomeLayoutMode.PAGES -> {
            // currentPage may equal pageCount: the add-a-page ghost,
            // reached by swiping past the last page (or the overview).
            val pagerState = rememberPagerState(
                initialPage = currentPage.coerceIn(0, pageCount),
                pageCount = { pageCount + 1 }
            )
            // rememberUpdatedState: keying this effect on pagerState
            // alone captured the FIRST currentPage forever, so after
            // an external jump the tracker compared against a stale
            // page and stopped reporting real swipes — currentPage
            // (and with it the add-widget target page) drifted from
            // the page on screen after the first add.
            val currentPageState by rememberUpdatedState(currentPage)
            val onPageChangeState by rememberUpdatedState(onPageChange)
            val editingState by rememberUpdatedState(editing)
            val pagerScope = androidx.compose.runtime.rememberCoroutineScope()
            // B1 (Dec 20 retest, crash-class): rapid page bouncing
            // froze and crashed. Root causes found in this host:
            // (1) every flip launched its own animateScrollToPage
            // while the follow-effect launched another, so two
            // animations fought and the pager never settled;
            // (2) edge flips were computed from pagerState.
            // currentPage mid-animation, so a fast second press
            // stepped from the in-flight page and skipped one
            // (Chris: 1→3, never landing on 2); (3) focus search
            // ran against half-scrolled pages. The fix is one
            // transition controller: every programmatic page move
            // goes through requestPage, which cancels the previous
            // animation and coalesces to the latest target — one
            // page per press from the last intent, never stacked
            // animations. While a transition runs, directional
            // keys only adjust the target; focus search waits for
            // the settle. Every transition logs through
            // RiftEditFocus so Chris's retest names any survivor.
            var transitionTarget by remember { mutableStateOf<Int?>(null) }
            var transitionJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
            var lastReportedPage by remember { mutableStateOf(currentPage.coerceIn(0, pageCount)) }
            fun requestPage(targetRaw: Int, source: String) {
                val target = targetRaw.coerceIn(0, pageCount)
                if (transitionTarget == null && target == pagerState.settledPage) return
                if (transitionTarget == target) return
                transitionTarget = target
                transitionJob?.cancel()
                com.overclocked.launcher.ui.components.RiftEditFocus.log(
                    "pages transition -> $target ($source) settled=${pagerState.settledPage}"
                )
                transitionJob = pagerScope.launch {
                    try {
                        pagerState.animateScrollToPage(target)
                    } finally {
                        if (transitionTarget == target) transitionTarget = null
                        com.overclocked.launcher.ui.components.RiftEditFocus.log(
                            "pages transition done target=$target settled=${pagerState.settledPage}"
                        )
                    }
                }
            }
            // Template adds / overview jumps move currentPage; follow
            // it. Swipes report back through settledPage. The echo
            // guard: a currentPage equal to the last page this host
            // itself reported is our own settle echo, not an
            // external jump — animating for it was half of the B1
            // fight.
            LaunchedEffect(currentPage, pageCount) {
                val target = currentPage.coerceIn(0, pageCount)
                if (target != lastReportedPage && target != transitionTarget) {
                    requestPage(target, "external")
                }
            }
            LaunchedEffect(pagerState) {
                snapshotFlow { pagerState.settledPage }
                    .distinctUntilChanged()
                    .collect { settled ->
                        // Clamp: a page deletion can shrink the
                        // count under a settled index; never report
                        // a page the host no longer has (the ghost
                        // at pageCount is the one valid overflow).
                        val clamped = settled.coerceIn(0, pageCount)
                        lastReportedPage = clamped
                        if (transitionTarget == clamped) transitionTarget = null
                        com.overclocked.launcher.ui.components.RiftEditFocus.log(
                            "pages settled=$settled clamped=$clamped current=$currentPageState"
                        )
                        if (clamped != currentPageState) onPageChangeState(clamped)
                    }
            }
            // Note 10 (Dec 19, crash-class): stick/D-pad page
            // flips. Focus search alone desynced from the pager —
            // it could target a tile on a page that was not
            // composed yet (crash) or land nowhere (focus stuck
            // on the old page). Now: the pager composes one page
            // beyond the viewport so a neighbor tile always
            // exists before focus can target it, and a directional
            // press at the page edge flips the page explicitly
            // when focus search finds nothing further that way.
            // When search DOES cross into the composed neighbor
            // page, the pager is scrolled to the page focus
            // actually landed on (tracked per page below), so
            // focus and pager can never disagree. MainActivity
            // then lands focus on the incoming page's content
            // once the page settles. The handler only acts while
            // focus is inside the pager (a sheet or dialog owning
            // focus never flips pages behind it) and stands down
            // in edit mode, where the frame navigation owns
            // directions. Directional repeats are rate-limited
            // like UnifiedHomeScreen's (Note 3): this handler
            // consumes left/right before that limiter sees them,
            // so it applies the same 110ms pacing itself.
            var pagerHasFocus by remember { mutableStateOf(false) }
            var focusedPage by remember { mutableStateOf(-1) }
            var lastPagerMoveMs by remember { mutableStateOf(0L) }
            val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
            Box(
                modifier = modifier
                    .onFocusChanged { pagerHasFocus = it.hasFocus }
                    .onPreviewKeyEvent { event ->
                        if (editingState) {
                            if ((transitionTarget != null || pagerState.isScrollInProgress) &&
                                event.type == androidx.compose.ui.input.key.KeyEventType.KeyDown
                            ) {
                                val code = event.nativeKeyEvent.keyCode
                                if (code == android.view.KeyEvent.KEYCODE_DPAD_RIGHT ||
                                    code == android.view.KeyEvent.KEYCODE_DPAD_LEFT ||
                                    code == android.view.KeyEvent.KEYCODE_DPAD_UP ||
                                    code == android.view.KeyEvent.KEYCODE_DPAD_DOWN
                                ) {
                                    return@onPreviewKeyEvent true
                                }
                            }
                            return@onPreviewKeyEvent false
                        }
                        if (!pagerHasFocus) return@onPreviewKeyEvent false
                        if (event.type != androidx.compose.ui.input.key.KeyEventType.KeyDown) {
                            return@onPreviewKeyEvent false
                        }
                        val keyCode = event.nativeKeyEvent.keyCode
                        val horizontal = keyCode == android.view.KeyEvent.KEYCODE_DPAD_RIGHT ||
                            keyCode == android.view.KeyEvent.KEYCODE_DPAD_LEFT
                        val vertical = keyCode == android.view.KeyEvent.KEYCODE_DPAD_UP ||
                            keyCode == android.view.KeyEvent.KEYCODE_DPAD_DOWN
                        if (!horizontal && !vertical) return@onPreviewKeyEvent false
                        // B1: while a page transition runs, no focus
                        // search against the moving layout. Left/
                        // right adjust the coalesced target by
                        // exactly one page from the last intent;
                        // up/down are consumed until the settle
                        // lands focus on the incoming page.
                        val inFlight = transitionTarget
                        if (inFlight != null || pagerState.isScrollInProgress) {
                            if (horizontal) {
                                val step = if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_RIGHT) 1 else -1
                                requestPage((inFlight ?: pagerState.settledPage) + step, "step-in-flight")
                            }
                            return@onPreviewKeyEvent true
                        }
                        val direction = when (keyCode) {
                            android.view.KeyEvent.KEYCODE_DPAD_RIGHT ->
                                androidx.compose.ui.focus.FocusDirection.Right
                            android.view.KeyEvent.KEYCODE_DPAD_LEFT ->
                                androidx.compose.ui.focus.FocusDirection.Left
                            android.view.KeyEvent.KEYCODE_DPAD_UP ->
                                androidx.compose.ui.focus.FocusDirection.Up
                            else -> androidx.compose.ui.focus.FocusDirection.Down
                        }
                        // Note 3 pacing: first presses always
                        // pass; held-stick repeats move at most
                        // once per 110ms so focus settles visibly
                        // instead of overshooting across pages.
                        val nowMs = event.nativeKeyEvent.eventTime
                        if (event.nativeKeyEvent.repeatCount > 0 &&
                            nowMs - lastPagerMoveMs < 110L
                        ) {
                            return@onPreviewKeyEvent true
                        }
                        lastPagerMoveMs = nowMs
                        // R3 hotfix: arithmetic grid travel
                        // first — claim the neighbor tile
                        // primary / empty cell on the
                        // settled page. Unclaimed presses
                        // (grid edge, inner control, stats
                        // strip) fall through: vertical to
                        // the tile handlers below, horizontal
                        // to spatial search + edge-flip.
                        if (pageDirectionHandler(pagerState.settledPage, direction)) {
                            com.overclocked.launcher.ui.components.RiftEditFocus.log(
                                "pages $direction grid-claimed (settled ${pagerState.settledPage})"
                            )
                            return@onPreviewKeyEvent true
                        }
                        if (!horizontal) return@onPreviewKeyEvent false
                        if (focusManager.moveFocus(direction)) {
                            // Focus may have crossed into the
                            // composed neighbor page. Sync the
                            // pager to the page focus landed on
                            // (checked after a beat in case the
                            // focus-change callbacks land async).
                            // With every grid cell focusable
                            // (Bug 17), a crossing means the edge
                            // cell was focused — one page, never
                            // a leap over a sparse page.
                            pagerScope.launch {
                                kotlinx.coroutines.delay(50)
                                val landed = focusedPage
                                if (landed in 0..pageCount &&
                                    landed != pagerState.settledPage
                                ) {
                                    requestPage(landed, "focus-crossed")
                                }
                            }
                            com.overclocked.launcher.ui.components.RiftEditFocus.log(
                                "pages $direction moved (settled ${pagerState.settledPage})"
                            )
                            return@onPreviewKeyEvent true
                        }
                        // Edge flip: exactly one page from the
                        // SETTLED page (never the mid-animation
                        // currentPage — that was the 1→3 skip).
                        val step = if (direction == androidx.compose.ui.focus.FocusDirection.Right) 1 else -1
                        val target = (pagerState.settledPage + step).coerceIn(0, pageCount)
                        if (target == pagerState.settledPage) {
                            com.overclocked.launcher.ui.components.RiftEditFocus.log(
                                "pages $direction at edge of ${pagerState.settledPage} (no page that way)"
                            )
                            return@onPreviewKeyEvent true
                        }
                        requestPage(target, "edge-flip")
                        true
                    }
            ) {
                HorizontalPager(
                    state = pagerState,
                    // Compose the neighboring page before focus can
                    // target its tiles (Note 10 guard).
                    beyondViewportPageCount = 1,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    // Track which page holds focus so a focus
                    // crossing can pull the pager with it.
                    // B1/Bug 8: neighbor pages are composed for
                    // the swipe, but their tiles must not be
                    // focus-search targets — a crossing into a
                    // neighbor let bring-into-view scroll the
                    // pager and write the wrong page back as
                    // current (the page-1 jump, and half the
                    // rapid-bounce feedback loop). Only the
                    // settled page's group can take focus;
                    // stepping to a neighbor goes through the
                    // transition controller, one page per press.
                    Box(
                        Modifier
                            .fillMaxSize()
                            .focusGroup()
                            .then(
                                if (page != pagerState.settledPage) {
                                    Modifier.focusProperties {
                                        enter = { androidx.compose.ui.focus.FocusRequester.Cancel }
                                    }
                                } else Modifier
                            )
                            .onFocusChanged { if (it.hasFocus) focusedPage = page }
                    ) {
                        val pageSettled = (page == pagerState.settledPage) &&
                            transitionTarget == null &&
                            !pagerState.isScrollInProgress
                        CompositionLocalProvider(LocalHomePageSettled provides pageSettled) {
                            if (page < pageCount) {
                                pageContent(page)
                            } else {
                                AddPageGhost(onAddPage = onAddPage)
                            }
                        }
                    }
                }
                PageDots(
                    count = pageCount + 1,
                    current = pagerState.currentPage,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp)
                )
                if (editing && currentPage in 1 until pageCount) {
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
            // One continuous extended canvas (Chris, Dec 12): the
            // home just gets longer to the right — fluid scroll,
            // tiles adjacent across the old page seams with normal
            // tile spacing, no page boundary and no page gap. The
            // canvas content (UnifiedHomeScreen at canvas width)
            // owns the grid; this host only scrolls it and reports
            // which page-width slice is on screen so the picker
            // and overview still target the right area. The
            // add-a-page card sits at the canvas end: choosing a
            // template extends the canvas by one page-width.
            BoxWithConstraints(modifier = modifier) {
                val screenWidth = maxWidth
                val scrollState = externalHorizontalScrollState ?: rememberScrollState()
                val density = LocalDensity.current
                val pageWidthPx = with(density) { screenWidth.toPx() }
                val currentPageState by rememberUpdatedState(currentPage)
                val isPickupActiveState by rememberUpdatedState(isPickupActive)
                LaunchedEffect(scrollState, pageWidthPx, pageCount) {
                    snapshotFlow { scrollState.value }
                        .distinctUntilChanged()
                        .collect { offset ->
                            if (pageWidthPx > 0f) {
                                val page = (offset / pageWidthPx).roundToInt()
                                    .coerceIn(0, pageCount - 1)
                                if (page != currentPageState) onPageChange(page)
                            }
                        }
                }
                // Follow external jumps (overview, template add)
                // and land on the current slice when the mode is
                // entered, without fighting the user's scrolling.
                // No snapping: the scroll itself stays fluid.
                var landed by remember { mutableStateOf(false) }
                LaunchedEffect(currentPage, pageWidthPx) {
                    if (pageWidthPx <= 0f) return@LaunchedEffect
                    val target = (currentPage.coerceIn(0, pageCount - 1) * pageWidthPx).roundToInt()
                    if (!landed) {
                        landed = true
                        if (scrollState.value != target) scrollState.scrollTo(target)
                    } else if (!isPickupActiveState && !scrollState.isScrollInProgress &&
                        abs(scrollState.value - target) > pageWidthPx / 2
                    ) {
                        scrollState.animateScrollTo(target)
                    }
                }
                LaunchedEffect(horizontalMoveTarget, scrollState.maxValue, pageWidthPx) {
                    val target = horizontalMoveTarget ?: return@LaunchedEffect
                    if (pageWidthPx <= 0f) return@LaunchedEffect
                    val leftPx = target.first
                    val rightPx = target.second
                    val tileWidth = (rightPx - leftPx).coerceAtLeast(0f)
                    val baseMarginPx = with(density) { 48.dp.toPx() }
                    val effectiveMargin = minOf(
                        baseMarginPx,
                        ((pageWidthPx - tileWidth) / 2f).coerceAtLeast(0f)
                    )
                    val visibleLeft = scrollState.value + effectiveMargin
                    val visibleRight = scrollState.value + pageWidthPx - effectiveMargin
                    val desired = when {
                        tileWidth >= pageWidthPx ->
                            leftPx.roundToInt().coerceIn(0, scrollState.maxValue)
                        rightPx > visibleRight ->
                            (rightPx - (pageWidthPx - effectiveMargin)).roundToInt()
                                .coerceIn(0, scrollState.maxValue)
                        leftPx < visibleLeft ->
                            (leftPx - effectiveMargin).roundToInt()
                                .coerceIn(0, scrollState.maxValue)
                        else -> scrollState.value
                    }
                    if (desired != scrollState.value) {
                        scrollState.animateScrollTo(desired)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(scrollState)
                ) {
                    continuousContent()
                    Box(modifier = Modifier.width(screenWidth * 0.55f).fillMaxHeight()) {
                        AddPageGhost(onAddPage = onAddPage)
                    }
                }
            }
        }
    }
}

@Composable
private fun PageDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    // Home refresh (Dec 19, 2026): the active page is an
    // accent pill, the rest quiet dots.
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(count) { index ->
            if (index == current) {
                Box(
                    modifier = Modifier
                        .width(18.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(LocalAccentColor.current)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.35f))
                )
            }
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
        // Home refresh (Dec 19, 2026): dashed accent ghost.
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.04f)),
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .dashedBorder(
                    LocalAccentColor.current.copy(alpha = 0.6f),
                    RoundedCornerShape(20.dp)
                )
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
                AddPageTemplateCards(onAddPage)
            }
        }
    }
}

/**
 * Add-a-page as a dialog, for the Y / edit-mode "Home layout &
 * pages" menu — the ghost page alone was undiscoverable from
 * scroll-down mode, where it never renders.
 */
@Composable
fun AddPageTemplateDialog(onAddPage: (HomePageKind) -> Unit, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = OverclockedColors.Card),
            modifier = Modifier.fillMaxWidth(0.86f)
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
                AddPageTemplateCards { kind -> onAddPage(kind); onDismiss() }
                Spacer(Modifier.height(12.dp))
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End).focusOutline()
                ) {
                    Text("Cancel", color = OverclockedColors.TextMuted)
                }
            }
        }
    }
}

/** The three templates as separate outlined square cards. */
@Composable
private fun AddPageTemplateCards(onAddPage: (HomePageKind) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AddPageOption(
            title = "Achievements",
            subtitle = "Points and per-game progress widgets",
            modifier = Modifier.weight(1f),
            onClick = { onAddPage(HomePageKind.ACHIEVEMENTS) }
        )
        AddPageOption(
            title = "Widgets",
            subtitle = "Stats, quick settings and favorites widgets",
            modifier = Modifier.weight(1f),
            onClick = { onAddPage(HomePageKind.WIDGETS) }
        )
        AddPageOption(
            title = "Blank",
            subtitle = "Start empty — add apps, pictures and games",
            modifier = Modifier.weight(1f),
            onClick = { onAddPage(HomePageKind.BLANK) }
        )
    }
}

@Composable
private fun AddPageOption(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val accent = LocalAccentColor.current
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .height(148.dp)
            .focusOutline()
            .clip(shape)
            .background(OverclockedColors.CardElevated)
            .border(1.5.dp, accent.copy(alpha = 0.65f), shape)
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                "+",
                style = OverclockedTypography.titleLarge,
                color = accent
            )
            Spacer(Modifier.height(8.dp))
            Text(
                title,
                style = OverclockedTypography.titleMedium,
                color = OverclockedColors.TextPrimary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                subtitle,
                style = OverclockedTypography.bodyMedium,
                color = OverclockedColors.TextMuted
            )
        }
    }
}

/**
 * Pages overview (long-press home background in Pages / Scroll
 * right, or Y -> Home -> Pages overview): every page pulled back
 * side by side as a thumbnail of its tile layout. Tap / A a page
 * to jump to it, x deletes (caller confirms when non-empty; page
 * 1 and the only page can't be deleted), B / tap-out exits.
 * D-pad moves between thumbnails and their x buttons.
 */
@Composable
fun PagesOverviewDialog(
    pages: List<HomePage>,
    currentPage: Int,
    tileCells: List<List<Pair<Int, Int>>>,
    onSelectPage: (Int) -> Unit,
    onDeletePage: (Int) -> Unit,
    onAddPage: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalAccentColor.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = OverclockedColors.Card),
            modifier = Modifier.fillMaxWidth(0.92f)
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    "Pages",
                    style = OverclockedTypography.titleLarge,
                    color = OverclockedColors.TextPrimary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Pick a page to jump to it. x deletes a page.",
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    pages.forEachIndexed { index, page ->
                        val shape = RoundedCornerShape(16.dp)
                        Box(
                            modifier = Modifier
                                .width(220.dp)
                                .height(176.dp)
                                .focusOutline()
                                .clip(shape)
                                .background(OverclockedColors.CardElevated)
                                .border(
                                    if (index == currentPage) 2.dp else 1.dp,
                                    if (index == currentPage) accent
                                    else Color.White.copy(alpha = 0.14f),
                                    shape
                                )
                                .clickable { onSelectPage(index); onDismiss() }
                                .padding(14.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Text(
                                    page.name,
                                    style = OverclockedTypography.titleMedium,
                                    color = OverclockedColors.TextPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    if (index == currentPage) "Current page"
                                    else "Page ${index + 1}",
                                    style = OverclockedTypography.bodyMedium,
                                    color = OverclockedColors.TextMuted
                                )
                                Spacer(Modifier.height(10.dp))
                                // Miniature of the tile layout.
                                Box(modifier = Modifier.fillMaxWidth().height(84.dp)) {
                                    tileCells.getOrNull(index).orEmpty().forEach { (col, row) ->
                                        Box(
                                            modifier = Modifier
                                                .padding(
                                                    start = (col.coerceIn(0, 11) * 15).dp,
                                                    top = (row.coerceIn(0, 5) * 13).dp
                                                )
                                                .size(width = 26.dp, height = 10.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(accent.copy(alpha = 0.55f))
                                        )
                                    }
                                }
                            }
                            if (index > 0 && pages.size > 1) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(34.dp)
                                        .focusOutline()
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.45f))
                                        .clickable { onDeletePage(index) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "×",
                                        style = OverclockedTypography.titleMedium,
                                        color = OverclockedColors.TextPrimary
                                    )
                                }
                            }
                        }
                    }
                    // Add-a-page card at the end of the row.
                    val addShape = RoundedCornerShape(16.dp)
                    Box(
                        modifier = Modifier
                            .width(160.dp)
                            .height(176.dp)
                            .focusOutline()
                            .clip(addShape)
                            .background(OverclockedColors.CardElevated)
                            .border(1.5.dp, accent.copy(alpha = 0.65f), addShape)
                            .clickable { onAddPage(); onDismiss() }
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "+",
                                style = OverclockedTypography.titleLarge,
                                color = accent
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Add page",
                                style = OverclockedTypography.titleMedium,
                                color = OverclockedColors.TextPrimary
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End).focusOutline()
                ) {
                    Text("Close", color = OverclockedColors.TextMuted)
                }
            }
        }
    }
}
