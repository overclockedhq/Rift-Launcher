package com.overclocked.launcher.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.combinedClickable as foundationCombinedClickable
import androidx.compose.foundation.clickable as foundationClickable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.AppCategory
import com.overclocked.launcher.data.ControllerType
import com.overclocked.launcher.data.DrawerLayout
import com.overclocked.launcher.data.InstalledApp
import com.overclocked.launcher.data.isGame
import com.overclocked.launcher.ui.components.AppIconTile
import com.overclocked.launcher.ui.components.LocalResumeUi
import com.overclocked.launcher.ui.components.ResumeChip
import com.overclocked.launcher.ui.components.IndicatorVariant
import com.overclocked.launcher.ui.components.RunningIndicator
import com.overclocked.launcher.ui.components.registerResumeTile
import com.overclocked.launcher.ui.components.rememberResumeMotionReduced
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.focusOutline
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The filters shown in the drawer: the four named categories, plus All. */
private val DRAWER_FILTERS = listOf(
    AppCategory.ALL,
    AppCategory.EMULATORS,
    AppCategory.GAMES,
    AppCategory.MEDIA,
    AppCategory.TOOLS
)

private val ALL_APPS_LETTERS = ('A'..'Z').toList()
private val AllAppsEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val AllAppsText = Color(0xFFF2F0F5)
private val AllAppsSecondary = Color(0xFFC9C6D2)
private val AllAppsMuted = Color(0xFF9A98A6)
private val AllAppsLabel = Color(0xFFE5E2EB)
private val AllAppsLetter = Color(0xFFD0CDD8)
private val AllAppsLetterMissing = Color(0xFFB8B5C2)
private val AllAppsCount = Color(0xFFB5B2C0)
private val AllAppsCard = Color(0xFF1C1B21)

private enum class AllAppsZone { GRID, FILTERS, ALPHA }

/**
 * App drawer as a full-screen tab. Default Rift look follows the approved
 * All Apps redesign: text category tabs, a six-column icon grid, and the
 * A-Z rail. Custom theme full layouts and the dual-screen Apps grid stay
 * on their own screens.
 *
 * Existing actions stay: tap to launch, long-press or Y for the options
 * menu, category filters, hidden-app lists supplied by the caller, A-Z
 * sort, icon packs and custom artwork through [AppIconTile]. Search is
 * not on this tab; category filters remain the way to narrow the list.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
fun AppDrawerTab(
    apps: List<InstalledApp>,
    @Suppress("UNUSED_PARAMETER") layout: DrawerLayout,
    @Suppress("UNUSED_PARAMETER") onLayoutSelected: (DrawerLayout) -> Unit,
    controllerType: ControllerType = ControllerType.XBOX_360,
    onLaunchApp: (InstalledApp) -> Unit,
    onPinApp: (InstalledApp) -> Unit,
    onSetCategory: (InstalledApp, AppCategory?) -> Unit,
    appGameOverrides: Map<String, Boolean> = emptyMap(),
    onSetAppGame: (InstalledApp, Boolean) -> Unit = { _, _ -> },
    onAppInfo: (InstalledApp) -> Unit,
    onUninstall: (InstalledApp) -> Unit,
    onEditAppArtwork: (InstalledApp) -> Unit = {},
    onResetAppArtwork: (InstalledApp) -> Unit = {},
    yPressRequests: Int = 0,
    xPressRequests: Int = 0,
    favoriteAppPackages: Set<String> = emptySet(),
    onToggleFavoriteApp: (InstalledApp) -> Unit = {},
    pinnedAppPackages: Set<String> = emptySet(),
    onEditAppMetadata: (InstalledApp) -> Unit = {},
    onRegisterEntryClaim: ((() -> Boolean)?) -> Unit = {},
    @Suppress("UNUSED_PARAMETER") bottomClearance: Dp = 0.dp,
    /** Null keeps the mockup default of 6 columns, reduced on narrower screens. */
    gridColumns: Int? = null,
    /** Null keeps the mockup 128 px icon, scaled with the 1920 canvas. */
    iconSizePx: Float? = null,
    /** Render-test hook: settle the first app in the focused look. */
    previewFocusFirst: Boolean = false,
    modifier: Modifier = Modifier
) {
    @Suppress("UNUSED_VARIABLE")
    val unusedController = controllerType
    var category by remember { mutableStateOf(AppCategory.ALL) }
    var menuApp by remember { mutableStateOf<InstalledApp?>(null) }
    val menuIconBounds = remember { mutableStateMapOf<String, androidx.compose.ui.geometry.Rect>() }
    var hiddenFlightPkg by remember { mutableStateOf<String?>(null) }
    var focusedApp by remember { mutableStateOf<InstalledApp?>(null) }
    var lastMenuPkg by remember { mutableStateOf<String?>(null) }
    val appFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    val emptyFocus = remember { FocusRequester() }
    val filterFocus = remember { FocusRequester() }
    val alphaFocus = remember { FocusRequester() }
    var zone by remember { mutableStateOf(AllAppsZone.GRID) }
    var filterEpoch by remember { mutableIntStateOf(0) }
    var filterDir by remember { mutableIntStateOf(1) }
    var focusedIndex by remember { mutableIntStateOf(0) }

    val filtered = remember(apps, category) {
        apps.filter { app -> category == AppCategory.ALL || app.category == category }
    }
    val counts = remember(apps) {
        DRAWER_FILTERS.associateWith { cat ->
            if (cat == AppCategory.ALL) apps.size else apps.count { it.category == cat }
        }
    }

    androidx.compose.runtime.LaunchedEffect(yPressRequests) {
        if (yPressRequests > 0 && focusedApp != null) {
            menuApp = focusedApp
        }
    }

    androidx.compose.runtime.LaunchedEffect(menuApp) {
        val current = menuApp
        if (current != null) {
            lastMenuPkg = current.packageName
        } else {
            val restorePkg = lastMenuPkg ?: return@LaunchedEffect
            lastMenuPkg = null
            kotlinx.coroutines.delay(60)
            runCatching { appFocusRequesters[restorePkg]?.requestFocus() }
        }
    }

    val gridState: LazyGridState = rememberLazyGridState()
    val sliderScope = rememberCoroutineScope()
    val currentFiltered by rememberUpdatedState(filtered)
    val claimEntry: () -> Boolean = {
        val list = currentFiltered
        if (list.isEmpty()) {
            runCatching { emptyFocus.requestFocus(); true }.getOrDefault(false)
        } else if (gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0) {
            sliderScope.launch { gridState.scrollToItem(0) }
            false
        } else {
            val firstPkg = list.first().packageName
            runCatching {
                appFocusRequesters.getOrPut(firstPkg) { FocusRequester() }.requestFocus()
                true
            }.getOrDefault(false)
        }
    }
    val currentClaimEntry by rememberUpdatedState(claimEntry)
    DisposableEffect(Unit) {
        onRegisterEntryClaim { currentClaimEntry() }
        onDispose { onRegisterEntryClaim(null) }
    }

    val firstIndexForLetter: Map<Char, Int> = remember(filtered) {
        val map = mutableMapOf<Char, Int>()
        filtered.forEachIndexed { index, app ->
            val initial = app.label.firstOrNull()?.uppercaseChar() ?: return@forEachIndexed
            if (initial in 'A'..'Z') map.putIfAbsent(initial, index)
        }
        map
    }
    fun resolveLetter(letter: Char): Int {
        firstIndexForLetter[letter]?.let { return it }
        for (c in (letter + 1)..'Z') firstIndexForLetter[c]?.let { return it }
        for (c in (letter - 1) downTo 'A') firstIndexForLetter[c]?.let { return it }
        return 0
    }

    var scrubbing by remember { mutableStateOf(false) }
    var scrubLetter by remember { mutableStateOf<Char?>(null) }
    var bubbleLetter by remember { mutableStateOf<Char?>(null) }
    var bubbleApp by remember { mutableStateOf<InstalledApp?>(null) }
    var bubbleCount by remember { mutableIntStateOf(0) }
    var bubbleActual by remember { mutableStateOf('A') }
    var bubbleY by remember { mutableStateOf(0.dp) }
    val motionReduced = rememberResumeMotionReduced()

    fun letterOf(app: InstalledApp?): Char {
        val initial = app?.label?.firstOrNull()?.uppercaseChar()
        return if (initial != null && initial in 'A'..'Z') initial else 'A'
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val scale = maxWidth.value / 1920f
        fun px(v: Float): Dp = (v * scale).dp
        fun sp(v: Float): TextUnit = with(density) { (v * scale).dp.toSp() }
        val iconPx = iconSizePx ?: 128f
        val iconSize = px(iconPx)
        val iconRadius = px(iconPx * 30f / 128f)
        val rowHeight = px(232f)
        val defaultColumns = gridColumns ?: run {
            val viewport = (maxWidth - px(112f) - px(40f)).value
            val cell = (iconSize + px(48f)).value
            (viewport / cell).toInt().coerceIn(3, 6)
        }
        val columns = (gridColumns ?: defaultColumns).coerceIn(3, 8)

        fun setFilter(next: AppCategory, animate: Boolean) {
            val from = DRAWER_FILTERS.indexOf(category).coerceAtLeast(0)
            val to = DRAWER_FILTERS.indexOf(next).coerceAtLeast(0)
            if (to == from) return
            filterDir = if (to >= from) 1 else -1
            category = next
            focusedIndex = 0
            if (animate) filterEpoch += 1
            sliderScope.launch { gridState.scrollToItem(0) }
        }

        fun jumpToLetter(letter: Char, keepAlpha: Boolean, showBubble: Boolean) {
            if (filtered.isEmpty()) return
            val idx = resolveLetter(letter).coerceIn(0, filtered.lastIndex)
            val app = filtered[idx]
            val actual = letterOf(app)
            focusedIndex = idx
            focusedApp = app
            scrubLetter = letter
            if (showBubble) {
                bubbleLetter = letter
                bubbleApp = app
                bubbleActual = actual
                bubbleCount = filtered.count { letterOf(it) == actual }
            }
            sliderScope.launch {
                val row = idx / columns
                gridState.scrollToItem(row * columns)
                runCatching { appFocusRequesters.getOrPut(app.packageName) { FocusRequester() }.requestFocus() }
                if (keepAlpha) {
                    zone = AllAppsZone.ALPHA
                    runCatching { alphaFocus.requestFocus() }
                } else {
                    zone = AllAppsZone.GRID
                }
            }
        }

        // Jan 1 (Chris): X does nothing in All Apps. It used to jump
        // focus to the A-Z rail and highlight the current letter,
        // which opened nothing and didn't enable scrolling from
        // there — just a weird highlight. The rail stays reachable
        // intentionally via D-pad Left from the first grid column.
        // xPressRequests is a session counter (MainActivity bumps it
        // on every physical X press; Home uses it for its X menu),
        // so keep advancing the handled count and swallow presses
        // here instead of acting on them. Dec 31 stale-press seeding
        // is preserved by the entry-value initial count.
        var handledXPressRequests by remember { mutableIntStateOf(xPressRequests) }
        androidx.compose.runtime.LaunchedEffect(xPressRequests) {
            if (xPressRequests > handledXPressRequests) {
                handledXPressRequests = xPressRequests
            }
        }

        androidx.compose.runtime.LaunchedEffect(previewFocusFirst, filtered) {
            if (previewFocusFirst && filtered.isNotEmpty()) {
                val first = filtered.first()
                focusedApp = first
                focusedIndex = 0
                delay(40)
                runCatching { appFocusRequesters.getOrPut(first.packageName) { FocusRequester() }.requestFocus() }
            }
        }

        val currentLetter = scrubLetter ?: letterOf(focusedApp ?: filtered.getOrNull(focusedIndex))

        LaunchedEffect(focusedIndex, columns, motionReduced, filtered.size) {
            if (filtered.isEmpty()) return@LaunchedEffect
            val target = focusedIndex.coerceIn(0, filtered.lastIndex)
            gridState.scrollRowsAnimated(target, columns, motionReduced)
        }

        val sheetOpen = menuApp != null
        val sheetScale by animateFloatAsState(if (sheetOpen) 0.98f else 1f, tween(if (motionReduced) 100 else 320, easing = AllAppsEase), label = "sheet-scale")
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = sheetScale
                    scaleY = sheetScale
                }
                .onPreviewKeyEvent { event ->
                    if (menuApp != null) return@onPreviewKeyEvent false
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val key = event.key
                    val repeat = event.nativeKeyEvent.repeatCount
                    fun cycleFilter(step: Int) {
                        val i = DRAWER_FILTERS.indexOf(category).coerceAtLeast(0)
                        val next = (i + step).coerceIn(0, DRAWER_FILTERS.lastIndex)
                        setFilter(DRAWER_FILTERS[next], animate = true)
                    }
                    when (key) {
                        Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight -> {
                            if (zone == AllAppsZone.FILTERS) {
                                when (key) {
                                    Key.DirectionLeft -> cycleFilter(-1)
                                    Key.DirectionRight -> cycleFilter(1)
                                    Key.DirectionDown -> {
                                        zone = AllAppsZone.GRID
                                        filtered.getOrNull(focusedIndex)?.let { app ->
                                            runCatching {
                                                appFocusRequesters.getOrPut(app.packageName) { FocusRequester() }.requestFocus()
                                            }
                                        }
                                    }
                                    else -> Unit
                                }
                                true
                            } else if (zone == AllAppsZone.ALPHA) {
                                val i = ALL_APPS_LETTERS.indexOf(scrubLetter ?: currentLetter).coerceAtLeast(0)
                                when (key) {
                                    Key.DirectionUp -> jumpToLetter(ALL_APPS_LETTERS[(i - 1).coerceAtLeast(0)], true, true)
                                    Key.DirectionDown -> jumpToLetter(ALL_APPS_LETTERS[(i + 1).coerceAtMost(25)], true, true)
                                    Key.DirectionRight, Key.DirectionLeft -> {
                                        scrubbing = false
                                        bubbleLetter = null
                                        zone = AllAppsZone.GRID
                                        filtered.getOrNull(focusedIndex)?.let { app ->
                                            runCatching {
                                                appFocusRequesters.getOrPut(app.packageName) { FocusRequester() }.requestFocus()
                                            }
                                        }
                                    }
                                    else -> Unit
                                }
                                true
                            } else if (key == Key.DirectionUp && focusedIndex < columns) {
                                zone = AllAppsZone.FILTERS
                                runCatching { filterFocus.requestFocus() }
                                true
                            } else if (key == Key.DirectionLeft && focusedIndex % columns == 0 && filtered.isNotEmpty()) {
                                jumpToLetter(letterOf(filtered.getOrNull(focusedIndex)), keepAlpha = true, showBubble = true)
                                scrubbing = true
                                true
                            } else {
                                false
                            }
                        }
                        Key.ButtonB, Key.Back, Key.Escape -> {
                            if (zone == AllAppsZone.ALPHA || zone == AllAppsZone.FILTERS) {
                                scrubbing = false
                                bubbleLetter = null
                                zone = AllAppsZone.GRID
                                filtered.getOrNull(focusedIndex)?.let { app ->
                                    runCatching {
                                        appFocusRequesters.getOrPut(app.packageName) { FocusRequester() }.requestFocus()
                                    }
                                }
                                true
                            } else false
                        }
                        Key.ButtonA, Key.Enter, Key.DirectionCenter -> {
                            if (zone == AllAppsZone.ALPHA || zone == AllAppsZone.FILTERS) {
                                scrubbing = false
                                bubbleLetter = null
                                zone = AllAppsZone.GRID
                                filtered.getOrNull(focusedIndex)?.let { app ->
                                    runCatching {
                                        appFocusRequesters.getOrPut(app.packageName) { FocusRequester() }.requestFocus()
                                    }
                                }
                                true
                            } else false
                        }
                        // X is a no-op in All Apps (Chris, Jan 1): consume
                        // it if it ever reaches Compose so it can't fall
                        // through to focus search / the A-Z rail. Physical
                        // X is normally swallowed earlier by MainActivity's
                        // counter; the options sheet (menuApp != null)
                        // returns false above, so its X handling is kept.
                        // Keyboard letter keys (incl. "X") still jump below.
                        Key.ButtonX -> true
                        Key.LeftBracket -> { if (repeat == 0) cycleFilter(-1); true }
                        Key.RightBracket -> { if (repeat == 0) cycleFilter(1); true }
                        else -> {
                            val ch = event.nativeKeyEvent.unicodeChar.toChar().uppercaseChar()
                            if (ch in 'A'..'Z' && repeat == 0) {
                                jumpToLetter(ch, keepAlpha = false, showBubble = true)
                                scrubbing = true
                                sliderScope.launch {
                                    delay(900)
                                    if (zone != AllAppsZone.ALPHA) {
                                        scrubbing = false
                                        bubbleLetter = null
                                        scrubLetter = null
                                    }
                                }
                                true
                            } else false
                        }
                    }
                }
        ) {
            AllAppsScrim()

            // Header: title, live count, text tabs. Bounds follow the 1920 canvas.
            Row(
                modifier = Modifier
                    .offset(x = px(148f), y = px(82f))
                    .width(px(1680f))
                    .height(px(142f))
                    .drawWithContent {
                        drawContent()
                        drawLine(
                            color = AllAppsText.copy(alpha = 0.18f),
                            start = Offset(0f, size.height),
                            end = Offset(size.width, size.height),
                            strokeWidth = px(1f).toPx()
                        )
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "All Apps",
                        style = riftTitle(sp(60f).value, 600, AllAppsText).copy(
                            letterSpacing = with(density) { px(-2f).toSp() },
                            lineHeight = sp(60f)
                        )
                    )
                    Spacer(Modifier.height(px(12f)))
                    Text(
                        text = if (category != AppCategory.ALL) {
                            "Showing ${filtered.size} of ${apps.size} apps · Sorted A-Z"
                        } else {
                            "${apps.size} installed · Sorted A-Z"
                        },
                        style = sans(sp(19f).value, 500, AllAppsSecondary)
                    )
                }
                AllAppsFilterTabs(
                    selected = category,
                    counts = counts,
                    zoneFocused = zone == AllAppsZone.FILTERS,
                    focusRequester = filterFocus,
                    scale = scale,
                    density = density,
                    motionReduced = motionReduced,
                    onSelect = { cat ->
                        zone = AllAppsZone.GRID
                        setFilter(cat, animate = true)
                    },
                    onFocused = { zone = AllAppsZone.FILTERS }
                )
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .offset(x = px(112f), y = px(240f))
                        .width(px(1768f))
                        .height(px(716f)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(px(16f)))
                            .focusRequester(emptyFocus)
                            .focusOutline(px(16f))
                            .focusable()
                            .padding(horizontal = px(20f), vertical = px(14f))
                    ) {
                        Text(
                            "No apps in this category yet.",
                            style = sans(sp(24f).value, 500, AllAppsSecondary)
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .offset(x = px(112f), y = px(240f))
                        .width(px(1768f))
                        .height(px(716f))
                        .graphicsLayer { clip = false }
                        .focusProperties { canFocus = menuApp == null }
                ) {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(columns),
                        modifier = Modifier
                            .fillMaxSize()
                            .focusProperties { canFocus = menuApp == null },
                        contentPadding = PaddingValues(
                            start = px(20f),
                            end = px(20f),
                            top = px(8f),
                            bottom = px(12f)
                        )
                    ) {
                        itemsIndexed(
                            filtered,
                            key = { _, app -> app.packageName },
                            contentType = { _, _ -> "app" }
                        ) { index, app ->
                            GridAppTile(
                                app = app,
                                index = index,
                                columns = columns,
                                iconSize = iconSize,
                                iconRadius = iconRadius,
                                rowHeight = rowHeight,
                                labelSize = sp(21f),
                                scale = scale,
                                focusedPreview = previewFocusFirst && index == 0,
                                motionReduced = motionReduced,
                                filterEpoch = filterEpoch,
                                filterDir = filterDir,
                                onClick = { onLaunchApp(app) },
                                onLongClick = { menuApp = app },
                                onFocused = {
                                    focusedApp = app
                                    focusedIndex = index
                                    zone = AllAppsZone.GRID
                                    if (!scrubbing) scrubLetter = null
                                },
                                onHoverFocus = {
                                    sliderScope.launch {
                                        runCatching {
                                            appFocusRequesters.getOrPut(app.packageName) { FocusRequester() }.requestFocus()
                                        }
                                    }
                                },
                                onIconBounds = { menuIconBounds[app.packageName] = it },
                                hideIcon = hiddenFlightPkg == app.packageName,
                                modifier = Modifier
                                    .focusRequester(
                                        appFocusRequesters.getOrPut(app.packageName) { FocusRequester() }
                                    )
                                    .focusProperties { canFocus = menuApp == null }
                            )
                        }
                    }
                    AllAppsViewportFade(scale)
                }
            }

            if (filtered.isNotEmpty()) {
                AllAppsAlphabetRail(
                    letters = ALL_APPS_LETTERS,
                    present = firstIndexForLetter.keys,
                    // No letter highlighted until the rail is actually
                    // touched or deliberately navigated to (Dec 31).
                    current = if (scrubbing || zone == AllAppsZone.ALPHA) currentLetter else null,
                    scrubbing = scrubbing,
                    scale = scale,
                    density = density,
                    motionReduced = motionReduced,
                    zoneFocused = zone == AllAppsZone.ALPHA,
                    focusRequester = alphaFocus,
                    onLetter = { letter, _ ->
                        scrubbing = true
                        jumpToLetter(letter, keepAlpha = false, showBubble = true)
                    },
                    onScrubEnd = {
                        scrubbing = false
                        bubbleLetter = null
                        if (zone != AllAppsZone.ALPHA) scrubLetter = null
                    },
                    onBubbleY = { bubbleY = it }
                )
            }

            val shownLetter = bubbleLetter
            val shownApp = bubbleApp
            if (shownLetter != null && shownApp != null && (scrubbing || zone == AllAppsZone.ALPHA)) {
                AllAppsLetterBubble(
                    letter = shownLetter,
                    appName = shownApp.label,
                    count = bubbleCount,
                    actual = bubbleActual,
                    scale = scale,
                    density = density,
                    modifier = Modifier.offset(x = px(132f), y = bubbleY)
                )
            }
        }
    }

    menuApp?.let { target ->
        val isFav = target.packageName in favoriteAppPackages
        val customArt = com.overclocked.launcher.ui.components.LocalAppArtwork.current[target.packageName]
        com.overclocked.launcher.ui.components.AllAppsMenuSheet(
            app = target,
            isFavorite = isFav,
            isGame = target.isGame(appGameOverrides),
            isPinned = target.packageName in pinnedAppPackages,
            hasCustomArtwork = customArt != null,
            onLaunch = { onLaunchApp(target) },
            onToggleFavorite = { onToggleFavoriteApp(target) },
            onTogglePin = { onPinApp(target) },
            onEditArtwork = { onEditAppArtwork(target) },
            onEditMetadata = { onEditAppMetadata(target) },
            onSetGame = { game -> onSetAppGame(target, game) },
            onSetCategory = { cat -> onSetCategory(target, cat) },
            onResetArtwork = { onResetAppArtwork(target) },
            onAppInfo = { onAppInfo(target) },
            onUninstall = { onUninstall(target) },
            onDismiss = { menuApp = null },
            sourceBounds = menuIconBounds[target.packageName],
            onSourceHidden = { hidden -> hiddenFlightPkg = if (hidden) target.packageName else null },
        )
    }
}

@Composable
private fun AllAppsScrim() {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color(0xB8121116),
                0.22f to Color(0x94121116),
                0.58f to Color(0xA3121116),
                0.86f to Color(0xC2121116),
                1f to Color(0xEB121116)
            )
        )
        drawRect(
            brush = Brush.horizontalGradient(
                0f to Color(0x80121116),
                0.14f to Color.Transparent,
                0.85f to Color.Transparent,
                1f to Color(0x4D121116)
            )
        )
    }
}

@Composable
private fun AllAppsViewportFade(scale: Float) {
    val top = (12f * scale).dp
    val bottom = (18f * scale).dp
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(top)
                .align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(Color(0xCC121116), Color.Transparent)))
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(bottom)
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC121116))))
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AllAppsFilterTabs(
    selected: AppCategory,
    counts: Map<AppCategory, Int>,
    zoneFocused: Boolean,
    focusRequester: FocusRequester,
    scale: Float,
    density: Density,
    motionReduced: Boolean,
    onSelect: (AppCategory) -> Unit,
    onFocused: () -> Unit
) {
    fun px(v: Float) = (v * scale).dp
    fun sp(v: Float) = with(density) { (v * scale).dp.toSp() }
    val accent = LocalAccentColor.current
    var rowWidth by remember { mutableIntStateOf(0) }
    var rowRootX by remember { mutableStateOf(0f) }
    var indicatorX by remember { mutableStateOf(0f) }
    var indicatorW by remember { mutableStateOf(0f) }
    val animX by animateFloatAsState(
        targetValue = indicatorX,
        animationSpec = tween(if (motionReduced) 0 else 260, easing = AllAppsEase),
        label = "filter-x"
    )
    val animW by animateFloatAsState(
        targetValue = indicatorW,
        animationSpec = tween(if (motionReduced) 0 else 260, easing = AllAppsEase),
        label = "filter-w"
    )
    Box(
        Modifier
            .fillMaxHeight()
            .onGloballyPositioned {
                rowWidth = it.size.width
                rowRootX = it.positionInRoot().x
            }
            .focusRequester(focusRequester)
            .onFocusChanged { if (it.isFocused) onFocused() }
            .focusable()
    ) {
        Row(
            Modifier.fillMaxHeight().padding(top = px(24f)),
            horizontalArrangement = Arrangement.spacedBy(px(12f)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DRAWER_FILTERS.forEach { cat ->
                val active = cat == selected
                val interaction = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .foundationClickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = { onSelect(cat) }
                        )
                        .onGloballyPositioned { coords ->
                            if (active) {
                                val pad = with(density) { px(24f).toPx() }
                                indicatorX = coords.positionInRoot().x - rowRootX + pad
                                indicatorW = (coords.size.width.toFloat() - pad * 2f).coerceAtLeast(pad)
                            }
                        }
                        .padding(horizontal = px(24f)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(px(11f))
                    ) {
                        Text(
                            cat.label,
                            style = riftTitle(
                                sp(28f).value,
                                if (active) 600 else 500,
                                if (active) AllAppsText else AllAppsSecondary
                            ).copy(letterSpacing = with(density) { px(-0.4f).toSp() })
                        )
                        Text(
                            (counts[cat] ?: 0).toString(),
                            style = mono(
                                sp(15f).value,
                                400,
                                if (active) accent.copy(alpha = 0.92f) else AllAppsCount
                            )
                        )
                    }
                }
            }
        }
        if (zoneFocused) {
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .padding(vertical = px(17f))
                    .width(with(density) { rowWidth.toDp() })
                    .fillMaxHeight()
                    .border(px(2f), AllAppsText, RoundedCornerShape(px(10f)))
            )
        }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .offset { IntOffset(animX.roundToInt(), 0) }
                .width(with(density) { animW.toDp().coerceAtLeast(px(24f)) })
                .height(px(4f))
                .background(accent, RoundedCornerShape(topStart = px(2f), topEnd = px(2f)))
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun AllAppsAlphabetRail(
    letters: List<Char>,
    present: Set<Char>,
    current: Char?,
    scrubbing: Boolean,
    scale: Float,
    density: Density,
    motionReduced: Boolean,
    zoneFocused: Boolean,
    focusRequester: FocusRequester,
    onLetter: (Char, Boolean) -> Unit,
    onScrubEnd: () -> Unit,
    onBubbleY: (Dp) -> Unit
) {
    fun px(v: Float) = (v * scale).dp
    fun sp(v: Float) = with(density) { (v * scale).dp.toSp() }
    val accent = LocalAccentColor.current
    val center = current?.let { letters.indexOf(it) } ?: -1
    var railTop by remember { mutableStateOf(0f) }
    var railHeight by remember { mutableStateOf(1f) }
    Box(
        modifier = Modifier
            .offset(x = px(26f), y = px(244f))
            .width(px(66f))
            .height(px(704f))
            .focusRequester(focusRequester)
            .focusable()
            .onGloballyPositioned {
                railTop = it.positionInRoot().y
                railHeight = it.size.height.toFloat().coerceAtLeast(1f)
            }
            .pointerInput(letters) {
                detectTapGestures(
                    onPress = { offset ->
                        val idx = ((offset.y / size.height) * letters.size).toInt().coerceIn(0, letters.lastIndex)
                        onLetter(letters[idx], false)
                        try {
                            awaitRelease()
                        } finally {
                            onScrubEnd()
                        }
                    }
                )
            }
            .pointerInput(letters) {
                detectDragGestures(
                    onDragStart = { offset ->
                        val idx = ((offset.y / size.height) * letters.size).toInt().coerceIn(0, letters.lastIndex)
                        onLetter(letters[idx], true)
                    },
                    onDrag = { change, _ ->
                        val idx = ((change.position.y / size.height) * letters.size).toInt().coerceIn(0, letters.lastIndex)
                        onLetter(letters[idx], true)
                    },
                    onDragEnd = onScrubEnd,
                    onDragCancel = onScrubEnd
                )
            }
            .pointerInput(letters) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: continue
                        if (change.pressed && (event.type == PointerEventType.Move || event.type == PointerEventType.Press)) {
                            val idx = ((change.position.y / size.height) * letters.size).toInt().coerceIn(0, letters.lastIndex)
                            onLetter(letters[idx], true)
                        } else if (!change.pressed && (event.type == PointerEventType.Release || event.type == PointerEventType.Exit)) {
                            onScrubEnd()
                        }
                    }
                }
            }
    ) {
        if (zoneFocused) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = px(-10f))
                    .width(px(3f))
                    .fillMaxHeight()
                    .background(AllAppsText.copy(alpha = 0.16f), RoundedCornerShape(px(2f)))
            )
        }
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            letters.forEachIndexed { i, letter ->
                val d = abs(i - center)
                val w = if (d <= 3) ((1.0 + cos(PI * d / 4.0)) / 2.0).toFloat() else 0f
                val live = scrubbing || zoneFocused
                val targetScale = if (live) 1f + (if (scrubbing) 0.9f else 0.55f) * w else 1f
                val targetShift = if (live) (if (scrubbing) 25f else 12f) * w * scale else 0f
                val animScale by animateFloatAsState(
                    targetScale,
                    tween(if (motionReduced) 0 else 220, easing = AllAppsEase),
                    label = "az-scale-$letter"
                )
                val animShift by animateFloatAsState(
                    targetShift,
                    tween(if (motionReduced) 0 else 220, easing = AllAppsEase),
                    label = "az-shift-$letter"
                )
                val presentLetter = letter in present
                val color = when {
                    live && i == center -> accent
                    scrubbing && d in 1..2 -> AllAppsText
                    presentLetter -> AllAppsLetter
                    else -> AllAppsLetterMissing.copy(alpha = 0.43f)
                }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            if (i == center) {
                                val y = coords.positionInRoot().y + coords.size.height / 2f - railTop
                                onBubbleY(with(density) { (px(244f).toPx() + y - px(52f).toPx()).toDp() })
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = letter.toString(),
                        style = mono(sp(16f).value, if (live && i == center) 700 else 500, color),
                        modifier = Modifier.graphicsLayer {
                            translationX = animShift
                            scaleX = animScale
                            scaleY = animScale
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AllAppsLetterBubble(
    letter: Char,
    appName: String,
    count: Int,
    actual: Char,
    scale: Float,
    density: Density,
    modifier: Modifier = Modifier
) {
    fun px(v: Float) = (v * scale).dp
    fun sp(v: Float) = with(density) { (v * scale).dp.toSp() }
    val accent = LocalAccentColor.current
    Row(
        modifier
            .background(AllAppsCard.copy(alpha = 0.96f), RoundedCornerShape(px(24f)))
            .border(px(1f), AllAppsText.copy(alpha = 0.15f), RoundedCornerShape(px(24f)))
            .padding(start = px(24f), end = px(30f), top = px(14f), bottom = px(14f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(px(20f))
    ) {
        Text(
            letter.toString(),
            style = riftTitle(sp(62f).value, 600, accent),
            modifier = Modifier.width(px(48f)),
            textAlign = TextAlign.Center
        )
        Box(Modifier.width(px(1f)).height(px(48f)).background(AllAppsText.copy(alpha = 0.16f)))
        Column {
            Text(appName, style = sans(sp(22f).value, 600, AllAppsText), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(px(5f)))
            Text(
                if (letter == actual) {
                    "$count ${if (count == 1) "app" else "apps"} starting with $actual"
                } else {
                    "No $letter apps · showing $actual"
                },
                style = mono(sp(14f).value, 400, AllAppsSecondary)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
private fun GridAppTile(
    app: InstalledApp,
    index: Int,
    columns: Int,
    iconSize: Dp,
    iconRadius: Dp,
    rowHeight: Dp,
    labelSize: TextUnit,
    scale: Float,
    focusedPreview: Boolean,
    motionReduced: Boolean,
    filterEpoch: Int,
    filterDir: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onFocused: () -> Unit,
    onHoverFocus: () -> Unit,
    onIconBounds: (androidx.compose.ui.geometry.Rect) -> Unit = {},
    hideIcon: Boolean = false,
    modifier: Modifier = Modifier
) {
    fun px(v: Float) = (v * scale).dp
    val accent = LocalAccentColor.current
    val resumeUi = LocalResumeUi.current
    val resumeIndicator = resumeUi?.indicatorVisible(null, app.packageName) == true
    var focused by remember { mutableStateOf(focusedPreview) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val lift by animateFloatAsState(
        targetValue = when {
            pressed -> 0.96f
            focused -> 1.10f
            else -> 1f
        },
        animationSpec = tween(if (motionReduced) 0 else if (pressed) 200 else 260, easing = AllAppsEase),
        label = "icon-scale"
    )
    val liftY by animateFloatAsState(
        targetValue = when {
            pressed -> -2f * scale
            focused -> -6f * scale
            else -> 0f
        },
        animationSpec = tween(if (motionReduced) 0 else 260, easing = AllAppsEase),
        label = "icon-lift"
    )
    val labelY by animateFloatAsState(
        targetValue = if (focused) 7f * scale else 0f,
        animationSpec = tween(if (motionReduced) 0 else 260, easing = AllAppsEase),
        label = "label-y"
    )
    val shine = remember { Animatable(0f) }
    LaunchedEffect(focused, motionReduced) {
        if (focused) {
            if (motionReduced) {
                shine.snapTo(0f)
            } else {
                shine.snapTo(0f)
                shine.animateTo(1f, tween(300, easing = AllAppsEase))
            }
        } else {
            shine.snapTo(0f)
        }
    }
    val row = index / columns
    val enter = remember(filterEpoch) { Animatable(if (filterEpoch == 0 || motionReduced || row > 3) 1f else 0f) }
    LaunchedEffect(filterEpoch, motionReduced) {
        if (filterEpoch == 0 || motionReduced || row > 3) {
            enter.snapTo(1f)
        } else {
            enter.snapTo(0f)
            delay(min(row, 3) * 20L)
            enter.animateTo(1f, tween(240, easing = AllAppsEase))
        }
    }

    Column(
        modifier = modifier
            .height(rowHeight)
            .graphicsLayer {
                alpha = enter.value
                translationX = (1f - enter.value) * filterDir * 32f * scale
                translationY = (1f - enter.value) * 10f * scale
            }
            .onFocusChanged {
                focused = it.isFocused || focusedPreview
                if (it.isFocused) onFocused()
            }
            .pointerInput(app.packageName) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type == PointerEventType.Enter) {
                            onHoverFocus()
                        }
                    }
                }
            }
            .foundationCombinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(top = px(30f)),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer {
                    translationY = liftY
                    scaleX = lift
                    scaleY = lift
                    clip = false
                }
                .focusOutline(cornerRadius = iconRadius, focused = focused, outset = px(8f))
                .onGloballyPositioned { onIconBounds(it.boundsInRoot()) }
                .registerResumeTile("app:${app.packageName}"),
            contentAlignment = Alignment.Center
        ) {
            val shape = RoundedCornerShape(iconRadius)
            Box(Modifier.size(iconSize).clip(shape).graphicsLayer { alpha = if (hideIcon) 0f else 1f }) {
                AppIconTile(app.label, app.icon, iconSize, packageName = app.packageName)
                if (focused && shine.value > 0f && shine.value < 1f) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                translationX = (-0.9f + shine.value * 2.2f) * iconSize.toPx()
                                rotationZ = 25f
                                alpha = when {
                                    shine.value < 0.25f -> shine.value / 0.25f
                                    shine.value > 0.7f -> (1f - shine.value) / 0.3f
                                    else -> 1f
                                }
                            }
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color.Transparent, Color.White.copy(alpha = 0.4f), Color.Transparent)
                                )
                            )
                    )
                }
            }
            if (resumeIndicator && resumeUi != null) {
                RunningIndicator(
                    modifier = Modifier.size(iconSize),
                    sealStartMs = resumeUi.sealStartFor(null, app.packageName),
                    variant = IndicatorVariant.ICON,
                    focused = focused,
                    seed = app.packageName,
                    packageName = app.packageName,
                    cornerRadiusPx = with(androidx.compose.ui.platform.LocalDensity.current) { iconRadius.toPx() },
                )
                if (focused) {
                    ResumeChip(Modifier.size(iconSize), compact = true)
                }
            }
        }
        Spacer(Modifier.height(px(22f)))
        Text(
            text = app.label,
            style = sans(
                labelSize.value,
                if (focused) 700 else 500,
                if (focused) Color.White else AllAppsLabel
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(horizontal = px(8f))
                .graphicsLayer { translationY = labelY }
        )
    }
}

private suspend fun LazyGridState.scrollRowsAnimated(
    targetIndex: Int,
    columns: Int,
    motionReduced: Boolean
) {
    if (motionReduced) {
        scrollToItem(targetIndex)
        return
    }
    val visible = layoutInfo.visibleItemsInfo
    val target = visible.find { it.index == targetIndex }
    if (target != null) {
        val top = target.offset.y
        val bottom = top + target.size.height
        val start = layoutInfo.viewportStartOffset
        val end = layoutInfo.viewportEndOffset
        val delta = when {
            top < start -> (top - start).toFloat()
            bottom > end -> (bottom - end).toFloat()
            else -> 0f
        }
        if (delta != 0f) animateScrollBy(delta, tween(280, easing = AllAppsEase))
    } else {
        val rowH = visible.firstOrNull()?.size?.height?.toFloat()
        if (rowH != null && rowH > 0f) {
            val rowDelta = targetIndex / columns - firstVisibleItemIndex / columns
            animateScrollBy(rowDelta * rowH, tween(280, easing = AllAppsEase))
        }
        scrollToItem(targetIndex)
    }
}
