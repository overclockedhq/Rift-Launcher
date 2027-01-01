package com.overclocked.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable as foundationClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.overclocked.launcher.controlcenter.CcIcons
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.GameHomeLook
import com.overclocked.launcher.data.HomeArtFace
import com.overclocked.launcher.data.HomeBackground
import com.overclocked.launcher.data.HomeLayoutMode
import com.overclocked.launcher.data.HomePage
import com.overclocked.launcher.data.HomePageKind
import com.overclocked.launcher.data.resolvedFace
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import com.overclocked.launcher.ui.theme.readableOn
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Shared with MainActivity so LT/RT jump sections while these menus are open. */
object XyTriggerBus {
    @Volatile var ownsTriggers: Boolean = false
    @Volatile var onTrigger: ((Int) -> Unit)? = null
}

private val XyEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val XyCloseEase = CubicBezierEasing(0.4f, 0f, 0.8f, 0.5f)
private val XyBg = Color(0xFF121116)
private val XyText = Color(0xFFF2F1F5)
private val XyMuted = Color(0xFF8F8D99)
private val XyLine = Color.White.copy(alpha = 0.08f)
private val XyHintGreen = Color(0xFF75C99A)
private val XyOnAccent = Color(0xFF171116)

internal enum class CtxSlot { OPTIONS, ORGANIZE, ARTWORK, ADD, LOOK, FALLBACK }

internal val LocalXyFocusOverlayReady = androidx.compose.runtime.compositionLocalOf { false }

internal data class XyPreviewArt(
    val coverPath: String? = null,
    val heroPath: String? = null,
    val logoPath: String? = null,
    val wallpaperPath: String? = null,
    val homeBackground: HomeBackground? = null,
    val neighborArt: List<Pair<String, String?>> = emptyList(),
    val jumpTitle: String = "Need for Speed Underground 2",
    val jumpArtPath: String? = null,
)

/**
 * Wide two-column Game / Home / App options panel. Matches Sally's
 * 1920 canvas: live preview on the left, opaque panel on the right.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
internal fun XyWideMenuHost(
    homeMode: Boolean,
    widgetMode: Boolean = false,
    title: String,
    subtitle: String,
    headerThumb: @Composable () -> Unit,
    contextualRows: List<CtxRow>,
    arrangeRows: List<CtxRow>,
    addRows: List<CtxRow>,
    pages: List<HomePage>,
    currentPage: Int,
    tileCounts: List<Int>,
    layoutMode: HomeLayoutMode,
    sizeLabel: String,
    sizeOptions: List<String>?,
    sizeSelectedIndex: Int,
    onSizeSelected: ((Int) -> Unit)?,
    look: GameHomeLook?,
    onLook: ((GameHomeLook) -> Unit)?,
    moveToPageCurrent: Int?,
    onMoveToPage: ((Int) -> Unit)?,
    wallpaperLabel: String?,
    onWallpaper: (() -> Unit)?,
    tileTransparencyIndex: Int,
    onTileTransparency: ((Int) -> Unit)?,
    onLayoutModeSelected: (HomeLayoutMode) -> Unit,
    onSelectPage: (Int) -> Unit,
    onDeletePage: (Int) -> Unit,
    onAddPage: (HomePageKind) -> Unit,
    onPagesOverview: () -> Unit,
    onAddWidget: () -> Unit,
    onEditHome: () -> Unit,
    preview: XyPreviewArt,
    previewSettled: Boolean = false,
    previewFocus: String? = null,
    homeGridPreview: (@Composable (Int, HomeLayoutMode, Int) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val inspection = LocalInspectionMode.current
    val settled = previewSettled || inspection
    val body: @Composable () -> Unit = {
        XyWideMenuBody(
            homeMode = homeMode,
            widgetMode = widgetMode,
            title = title,
            subtitle = subtitle,
            headerThumb = headerThumb,
            contextualRows = contextualRows,
            arrangeRows = arrangeRows,
            addRows = addRows,
            pages = pages,
            currentPage = currentPage,
            tileCounts = tileCounts,
            layoutMode = layoutMode,
            sizeLabel = sizeLabel,
            sizeOptions = sizeOptions,
            sizeSelectedIndex = sizeSelectedIndex,
            onSizeSelected = onSizeSelected,
            look = look,
            onLook = onLook,
            moveToPageCurrent = moveToPageCurrent,
            onMoveToPage = onMoveToPage,
            wallpaperLabel = wallpaperLabel,
            onWallpaper = onWallpaper,
            tileTransparencyIndex = tileTransparencyIndex,
            onTileTransparency = onTileTransparency,
            onLayoutModeSelected = onLayoutModeSelected,
            onSelectPage = onSelectPage,
            onDeletePage = onDeletePage,
            onAddPage = onAddPage,
            onPagesOverview = onPagesOverview,
            onAddWidget = onAddWidget,
            onEditHome = onEditHome,
            preview = preview,
            settled = settled,
            previewFocus = previewFocus,
            homeGridPreview = homeGridPreview,
            onDismiss = onDismiss,
        )
    }
    if (settled) {
        body()
    } else {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false, dismissOnClickOutside = false),
        ) { body() }
    }
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun XyWideMenuBody(
    homeMode: Boolean,
    widgetMode: Boolean = false,
    title: String,
    subtitle: String,
    headerThumb: @Composable () -> Unit,
    contextualRows: List<CtxRow>,
    arrangeRows: List<CtxRow>,
    addRows: List<CtxRow>,
    pages: List<HomePage>,
    currentPage: Int,
    tileCounts: List<Int>,
    layoutMode: HomeLayoutMode,
    sizeLabel: String,
    sizeOptions: List<String>?,
    sizeSelectedIndex: Int,
    onSizeSelected: ((Int) -> Unit)?,
    look: GameHomeLook?,
    onLook: ((GameHomeLook) -> Unit)?,
    moveToPageCurrent: Int?,
    onMoveToPage: ((Int) -> Unit)?,
    wallpaperLabel: String?,
    onWallpaper: (() -> Unit)?,
    tileTransparencyIndex: Int,
    onTileTransparency: ((Int) -> Unit)?,
    onLayoutModeSelected: (HomeLayoutMode) -> Unit,
    onSelectPage: (Int) -> Unit,
    onDeletePage: (Int) -> Unit,
    onAddPage: (HomePageKind) -> Unit,
    onPagesOverview: () -> Unit,
    onAddWidget: () -> Unit,
    onEditHome: () -> Unit,
    preview: XyPreviewArt,
    settled: Boolean,
    previewFocus: String?,
    homeGridPreview: (@Composable (Int, HomeLayoutMode, Int) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val accent = LocalAccentColor.current
    val reduce = LocalReduceEffects.current || settled
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val context = LocalContext.current

    val optionRows = contextualRows.filter { it.slot == "options" || it.slot.isEmpty() }
        .filter { it.label !in resetLabels }
    val artworkRows = (contextualRows + arrangeRows).filter { it.slot == "artwork" || it.label in resetLabels }
    val organizeRows = arrangeRows.filter { it.slot != "artwork" && it.label !in resetLabels }
    val fallbackRows = (contextualRows + arrangeRows + addRows).filter { row ->
        row.slot == "fallback" && row !in optionRows && row !in artworkRows && row !in organizeRows && row !in addRows
    }

    val openRow = (optionRows + contextualRows).firstOrNull { it.primary || it.label == "Open" }
    val detailRow = (optionRows + contextualRows).firstOrNull { it.label == "Game details" }
    val favoriteRow = (optionRows + contextualRows).firstOrNull { it.label == "Favorite" || it.label == "Favorited" }
    val leftOptionRows = optionRows.filter { it != openRow && it != detailRow && it != favoriteRow }

    var savedSize by remember { mutableStateOf(sizeSelectedIndex) }
    var savedLook by remember { mutableStateOf(look ?: GameHomeLook.AUTO) }
    var savedTransparency by remember { mutableStateOf(tileTransparencyIndex) }
    var savedLayout by remember { mutableStateOf(layoutMode) }
    LaunchedEffect(sizeSelectedIndex) { savedSize = sizeSelectedIndex }
    LaunchedEffect(look) { if (look != null) savedLook = look }
    LaunchedEffect(tileTransparencyIndex) { savedTransparency = tileTransparencyIndex }
    LaunchedEffect(layoutMode) { savedLayout = layoutMode }

    var previewSize by remember {
        mutableStateOf(previewFocus?.takeIf { it.startsWith("size-") }?.removePrefix("size-")?.toIntOrNull()?.takeIf { it != sizeSelectedIndex })
    }
    var previewLook by remember {
        mutableStateOf(
            previewFocus?.takeIf { it.startsWith("style-") }?.removePrefix("style-")?.toIntOrNull()
                ?.let { GameHomeLook.entries.getOrNull(it) }
                ?.takeIf { it != (look ?: GameHomeLook.AUTO) },
        )
    }
    var previewTransparency by remember {
        mutableStateOf(previewFocus?.takeIf { it.startsWith("tr-") }?.removePrefix("tr-")?.toIntOrNull()?.takeIf { it != tileTransparencyIndex })
    }
    var previewLayout by remember {
        mutableStateOf(
            previewFocus?.takeIf { it.startsWith("layout-") }?.removePrefix("layout-")?.toIntOrNull()
                ?.let { HomeLayoutMode.entries.getOrNull(it) }
                ?.takeIf { it != layoutMode },
        )
    }
    var previewPage by remember { mutableStateOf<Int?>(null) }
    var previewReset by remember { mutableStateOf<String?>(null) }
    var previewAddKind by remember { mutableStateOf<HomePageKind?>(null) }
    var deleteArmed by remember { mutableStateOf(false) }
    var savedFlash by remember { mutableStateOf(false) }
    var sectionPulse by remember { mutableStateOf<String?>(null) }
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(currentPage) { deleteArmed = false }

    val initialFocus = previewFocus ?: when {
        homeMode -> "addwidget"
        widgetMode && sizeOptions != null -> "size-$savedSize"
        openRow != null -> "open"
        else -> leftOptionRows.firstOrNull()?.let { rowId(it) } ?: contextualRows.firstOrNull()?.let { rowId(it) } ?: "tab-0"
    }
    var focusId by remember { mutableStateOf(initialFocus) }
    val bounds = remember { mutableStateMapOf<String, Rect>() }
    val requesters = remember { mutableMapOf<String, FocusRequester>() }
    fun requester(id: String) = requesters.getOrPut(id) { FocusRequester() }
    val rootFocus = remember { FocusRequester() }

    val shownSize = previewSize ?: savedSize
    val shownLook = previewLook ?: savedLook
    val shownTransparency = previewTransparency ?: savedTransparency
    val shownLayout = previewLayout ?: savedLayout
    val shownPage = previewPage ?: currentPage
    val choiceFocused = focusId.startsWith("size-") || focusId.startsWith("style-") ||
        focusId.startsWith("tr-") || focusId.startsWith("layout-")
    val previewing = previewSize != null || previewLook != null || previewTransparency != null ||
        previewLayout != null || previewPage != null || previewReset != null || previewAddKind != null

    fun clearPreview() {
        previewSize = null
        previewLook = null
        previewTransparency = null
        previewLayout = null
        previewPage = null
        previewReset = null
        previewAddKind = null
    }

    fun flashSaved() {
        savedFlash = true
        scope.launch {
            delay(1600)
            savedFlash = false
        }
    }

    fun closeThen(after: () -> Unit = {}) {
        if (closing) return
        closing = true
        clearPreview()
        scope.launch {
            if (!reduce) delay(220)
            after()
            onDismiss()
        }
    }

    val tabs = when {
        homeMode -> listOf("add" to "Add", "look" to "Look", "layout" to "Layout", "pages" to "Pages")
        widgetMode -> listOf("options" to "Options", "organize" to "Arrange")
        else -> listOf("options" to "Options", "style" to "Pin style", "organize" to "Organize")
    }

    fun tabFor(id: String): Int {
        if (id.startsWith("tab-")) return id.removePrefix("tab-").toIntOrNull() ?: 0
        if (homeMode) {
            return when {
                id.startsWith("layout-") || id == "layout" -> 2
                id.startsWith("page-") || id.startsWith("new-") || id == "overview" || id == "delete" || id == "pages" -> 3
                id == "wallpaper" || id.startsWith("tr-") || id == "look" -> 1
                else -> 0
            }
        }
        return when {
            id.startsWith("size-") || id.startsWith("style-") || id.startsWith("reset-") || id == "style" -> 1
            id.startsWith("move-") || id in organizeRows.map { rowId(it) } || id == "organize" -> 2
            else -> 0
        }
    }

    fun jumpSection(index: Int) {
        val wrapped = (index + tabs.size) % tabs.size
        val target = when (tabs[wrapped].first) {
            "add" -> "addwidget"
            "look" -> "wallpaper"
            "layout" -> "layout-${savedLayout.ordinal}"
            "pages" -> "page-$currentPage"
            "options" -> if (openRow != null) "open" else leftOptionRows.firstOrNull()?.let { rowId(it) } ?: "tab-0"
            "style" -> if (sizeOptions != null) "size-$savedSize" else "style-${savedLook.ordinal}"
            else -> organizeRows.firstOrNull()?.let { rowId(it) } ?: "tab-0"
        }
        focusId = target
        sectionPulse = tabs[wrapped].first
        runCatching { requester(target).requestFocus() }
        scope.launch {
            delay(650)
            if (sectionPulse == tabs[wrapped].first) sectionPulse = null
        }
    }

    DisposableEffect(Unit) {
        XyTriggerBus.ownsTriggers = true
        XyTriggerBus.onTrigger = { step -> jumpSection(tabFor(focusId) + step) }
        onDispose {
            XyTriggerBus.ownsTriggers = false
            XyTriggerBus.onTrigger = null
        }
    }

    val panelProgress = remember { Animatable(if (settled || reduce) 1f else 0f) }
    val dimProgress = remember { Animatable(if (settled || reduce) 1f else 0f) }
    val previewProgress = remember { Animatable(if (settled || reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!settled && !reduce) {
            launch { dimProgress.animateTo(1f, tween(360, easing = XyEase)) }
            launch {
                delay(60)
                previewProgress.animateTo(1f, tween(380, easing = XyEase))
            }
            panelProgress.animateTo(1f, tween(380, easing = XyEase))
        } else {
            panelProgress.snapTo(1f)
            dimProgress.snapTo(1f)
            previewProgress.snapTo(1f)
        }
        delay(50)
        runCatching { requester(focusId).requestFocus() }
    }
    LaunchedEffect(closing) {
        if (closing && !reduce) {
            launch { previewProgress.animateTo(0f, tween(220, easing = XyCloseEase)) }
            launch { dimProgress.animateTo(0f, tween(220, easing = XyCloseEase)) }
            panelProgress.animateTo(0f, tween(220, easing = XyCloseEase))
        }
    }

    fun applyFocusedChoice() {
        when {
            focusId.startsWith("size-") -> {
                val i = focusId.removePrefix("size-").toInt()
                savedSize = i
                onSizeSelected?.invoke(i)
                previewSize = null
                flashSaved()
            }
            focusId.startsWith("style-") -> {
                val picked = GameHomeLook.entries[focusId.removePrefix("style-").toInt()]
                savedLook = picked
                onLook?.invoke(picked)
                previewLook = null
                flashSaved()
            }
            focusId.startsWith("tr-") -> {
                val i = focusId.removePrefix("tr-").toInt()
                savedTransparency = i
                onTileTransparency?.invoke(i)
                previewTransparency = null
                flashSaved()
            }
            focusId.startsWith("layout-") -> {
                val mode = HomeLayoutMode.entries[focusId.removePrefix("layout-").toInt()]
                savedLayout = mode
                onLayoutModeSelected(mode)
                previewLayout = null
                flashSaved()
            }
        }
    }

    fun activate(id: String, fromTouch: Boolean) {
        if (id.startsWith("tab-")) {
            jumpSection(id.removePrefix("tab-").toInt())
            return
        }
        if (id.startsWith("size-") || id.startsWith("style-") || id.startsWith("tr-") || id.startsWith("layout-")) {
            if (fromTouch) {
                focusId = id
                when {
                    id.startsWith("size-") -> previewSize = id.removePrefix("size-").toInt()
                    id.startsWith("style-") -> previewLook = GameHomeLook.entries[id.removePrefix("style-").toInt()]
                    id.startsWith("tr-") -> previewTransparency = id.removePrefix("tr-").toInt()
                    id.startsWith("layout-") -> previewLayout = HomeLayoutMode.entries[id.removePrefix("layout-").toInt()]
                }
            }
            applyFocusedChoice()
            return
        }
        if (id.startsWith("move-")) {
            val i = id.removePrefix("move-").toInt()
            if (i == moveToPageCurrent) return
            onMoveToPage?.invoke(i)
            closeThen()
            return
        }
        if (id.startsWith("page-")) {
            onSelectPage(id.removePrefix("page-").toInt())
            closeThen()
            return
        }
        if (id.startsWith("new-")) {
            val kind = listOf(HomePageKind.ACHIEVEMENTS, HomePageKind.WIDGETS, HomePageKind.BLANK)[id.removePrefix("new-").toInt()]
            onAddPage(kind)
            closeThen()
            return
        }
        when (id) {
            "addwidget" -> { onAddWidget(); closeThen() }
            "overview" -> { onPagesOverview(); closeThen() }
            "wallpaper" -> { onWallpaper?.invoke(); closeThen() }
            "delete" -> {
                val canDelete = currentPage > 0 && pages.size > 1
                if (!canDelete) return
                if (!deleteArmed) {
                    deleteArmed = true
                } else {
                    onDeletePage(currentPage)
                    closeThen()
                }
            }
            else -> {
                val row = (contextualRows + arrangeRows + addRows).firstOrNull { rowId(it) == id } ?: return
                row.onClick()
                if (row.dismissOnClick) closeThen() else flashSaved()
            }
        }
    }

    fun onFocusId(id: String) {
        if (settled && previewFocus != null) return
        if (id != focusId) deleteArmed = false
        focusId = id
        clearPreview()
        when {
            id.startsWith("size-") -> previewSize = id.removePrefix("size-").toInt().takeIf { it != savedSize }
            id.startsWith("style-") -> {
                val picked = GameHomeLook.entries[id.removePrefix("style-").toInt()]
                previewLook = picked.takeIf { it != savedLook }
            }
            id.startsWith("tr-") -> previewTransparency = id.removePrefix("tr-").toInt().takeIf { it != savedTransparency }
            id.startsWith("layout-") -> previewLayout = HomeLayoutMode.entries[id.removePrefix("layout-").toInt()].takeIf { it != savedLayout }
            id.startsWith("page-") -> previewPage = id.removePrefix("page-").toInt().takeIf { it != currentPage }
            id.startsWith("reset-") -> previewReset = id
            id.startsWith("new-") -> previewAddKind = listOf(HomePageKind.ACHIEVEMENTS, HomePageKind.WIDGETS, HomePageKind.BLANK)[id.removePrefix("new-").toInt()]
            id.startsWith("move-") -> previewPage = id.removePrefix("move-").toInt()
        }
        if (id.startsWith("size-") && previewSize == null) previewSize = null
    }

    val coverBmp = rememberArtworkBitmap(context, preview.coverPath, 480)
    val heroBmp = rememberArtworkBitmap(context, preview.heroPath, 640)
    val logoBmp = rememberArtworkBitmap(context, preview.logoPath, 480)
    val wallBmp = rememberArtworkBitmap(context, preview.wallpaperPath, 1080)
    val jumpBmp = rememberArtworkBitmap(context, preview.jumpArtPath, 640)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Odin-class landscape is 832 dp wide, under the old 840 dp
        // stack breakpoint. Keep the two-column panel on every
        // landscape handheld so the recorded states fit without scrolling.
        val twoCol = maxWidth > maxHeight
        val previewW = if (twoCol) canvasPx(660f) else 0.dp
        val panelW = if (twoCol) maxWidth - previewW else maxWidth
        val padH = canvasPx(52f)
        val previewShiftPx = canvasPxValue(24f)
        val focusBarPx = canvasPxValue(3f)

        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0xFF0A090E).copy(alpha = 0.58f * dimProgress.value))
                .pointerInput(Unit) { detectTapGestures { closeThen() } },
        )

        if (twoCol) {
            Box(
                Modifier
                    .width(previewW)
                    .fillMaxHeight()
                    .graphicsLayer {
                        alpha = previewProgress.value
                        translationX = if (reduce) 0f else (1f - previewProgress.value) * -previewShiftPx
                        val s = if (reduce) 1f else 0.97f + 0.03f * previewProgress.value
                        scaleX = s
                        scaleY = s
                    },
            ) {
                XyLivePreview(
                    homeMode = homeMode || widgetMode,
                    wallBmp = wallBmp,
                    homeBackground = preview.homeBackground,
                    coverBmp = coverBmp,
                    heroBmp = heroBmp,
                    logoBmp = logoBmp,
                    jumpBmp = jumpBmp,
                    jumpTitle = preview.jumpTitle,
                    neighbors = preview.neighborArt.map { it.first to rememberArtworkBitmap(context, it.second, 240) },
                    title = title,
                    sizeIndex = shownSize,
                    look = shownLook,
                    transparency = shownTransparency,
                    layout = shownLayout,
                    page = shownPage,
                    pageCount = pages.size.coerceAtLeast(1),
                    pageName = pages.getOrNull(shownPage)?.name ?: "Home",
                    pageTiles = tileCounts.getOrElse(shownPage) { 0 },
                    previewing = previewing,
                    resetFocus = previewReset,
                    addKind = previewAddKind,
                    hidden = contextualRows.any { it.label == "Unhide" },
                    focusId = focusId,
                    pages = pages,
                    homeGridPreview = homeGridPreview,
                )
            }
        }

        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .width(panelW)
                .fillMaxHeight()
                .graphicsLayer {
                    translationX = if (reduce) 0f else (1f - panelProgress.value) * size.width
                    alpha = if (reduce) panelProgress.value else 1f
                }
                .background(XyBg)
                .drawBehind {
                    drawLine(Color.White.copy(alpha = 0.12f), Offset(0f, 0f), Offset(0f, size.height), strokeWidth = 1.dp.toPx())
                }
                .pointerInput(Unit) { detectTapGestures { } }
                .focusRequester(rootFocus)
                .focusProperties { exit = { FocusRequester.Cancel } }
                .focusGroup()
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (e.key) {
                        Key.ButtonL2 -> { jumpSection(tabFor(focusId) - 1); true }
                        Key.ButtonR2 -> { jumpSection(tabFor(focusId) + 1); true }
                        Key.Back, Key.ButtonB, Key.Escape -> {
                            if (deleteArmed) deleteArmed = false else closeThen()
                            true
                        }
                        Key.DirectionCenter, Key.Enter, Key.ButtonA -> {
                            activate(focusId, fromTouch = false)
                            true
                        }
                        else -> false
                    }
                },
        ) {
            val headerH = canvasPx(176f)
            val tabsH = canvasPx(60f)
            val footerH = canvasPx(80f)
            Column(Modifier.fillMaxSize()) {
                XyEnter(0, reduce, settled) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(headerH)
                            .padding(horizontal = padH, vertical = canvasPx(24f)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (homeMode) {
                            Icon(CcIcons.Home, null, tint = accent, modifier = Modifier.size(canvasPx(48f)))
                            Spacer(Modifier.width(canvasPx(22f)))
                        } else if (widgetMode) {
                            Box(
                                Modifier.size(canvasPx(72f)),
                                contentAlignment = Alignment.Center,
                            ) { headerThumb() }
                            Spacer(Modifier.width(canvasPx(22f)))
                        } else {
                            Box(
                                Modifier
                                    .size(canvasPx(112f))
                                    .clip(RoundedCornerShape(canvasPx(12f)))
                                    .background(Color(0xFF1A1920)),
                                contentAlignment = Alignment.Center,
                            ) { headerThumb() }
                            Spacer(Modifier.width(canvasPx(26f)))
                        }
                        Column(Modifier.weight(1f)) {
                            XyFitTitle(
                                text = title,
                                homeMode = homeMode,
                            )
                            Spacer(Modifier.height(canvasPx(8f)))
                            Text(subtitle, style = sans(canvasSp(18f), 500, XyMuted), maxLines = 2)
                        }
                        Text(
                            if (homeMode) "HOME OPTIONS" else if (widgetMode) "WIDGET OPTIONS" else "GAME OPTIONS",
                            style = mono(canvasSp(14f), 500, XyMuted, 0.10f),
                        )
                    }
                }
                XyEnter(1, reduce, settled) {
                    XySectionTabs(
                        tabs = tabs.map { it.second },
                        active = tabFor(focusId),
                        pulse = sectionPulse,
                        requester = { requester("tab-$it") },
                        onFocus = { onFocusId("tab-$it") },
                        onJump = { jumpSection(it) },
                        focusedId = focusId,
                        bounds = bounds,
                    )
                }
                var bodyOrigin by remember { mutableStateOf(Offset.Zero) }
                var bodyPlaced by remember { mutableStateOf(false) }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = padH)
                        .onGloballyPositioned {
                            bodyOrigin = it.boundsInRoot().topLeft
                            bodyPlaced = true
                        },
                ) {
                    val indicator = bounds[focusId]
                    val overlayReady = indicator != null && bodyPlaced &&
                        focusId != "open" && focusId != "addwidget" && !focusId.startsWith("tab-")
                    if (overlayReady && indicator != null) {
                        val targetX = indicator.left - bodyOrigin.x
                        val targetY = indicator.top - bodyOrigin.y
                        val targetW = indicator.width
                        val targetH = indicator.height
                        val overlayX = remember { Animatable(targetX) }
                        val overlayY = remember { Animatable(targetY) }
                        val overlayW = remember { Animatable(targetW) }
                        val overlayH = remember { Animatable(targetH) }
                        var overlayPrimed by remember { mutableStateOf(false) }
                        LaunchedEffect(targetX, targetY, targetW, targetH, reduce) {
                            if (!overlayPrimed) {
                                overlayX.snapTo(targetX)
                                overlayY.snapTo(targetY)
                                overlayW.snapTo(targetW)
                                overlayH.snapTo(targetH)
                                overlayPrimed = true
                            } else {
                                val spec = tween<Float>(if (reduce) 100 else 180, easing = XyEase)
                                launch { overlayX.animateTo(targetX, spec) }
                                launch { overlayY.animateTo(targetY, spec) }
                                launch { overlayW.animateTo(targetW, spec) }
                                overlayH.animateTo(targetH, spec)
                            }
                        }
                        Box(
                            Modifier
                                .offset { IntOffset(overlayX.value.roundToInt(), overlayY.value.roundToInt()) }
                                .size(with(density) { overlayW.value.toDp() }, with(density) { overlayH.value.toDp() })
                                .background(
                                    Brush.horizontalGradient(listOf(accent.copy(alpha = 0.17f), accent.copy(alpha = 0.03f))),
                                    RoundedCornerShape(topEnd = canvasPx(5f), bottomEnd = canvasPx(5f)),
                                )
                                .drawBehind { drawRect(accent, size = androidx.compose.ui.geometry.Size(focusBarPx, size.height)) },
                        )
                    }
                    androidx.compose.runtime.CompositionLocalProvider(LocalXyFocusOverlayReady provides overlayReady) {
                    val scroll = !twoCol
                    Column(
                        Modifier
                            .fillMaxSize()
                            .then(if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                    ) {
                        if (homeMode) {
                            XyHomeBody(
                                twoCol = twoCol,
                                addRows = addRows,
                                fallbackRows = fallbackRows,
                                wallpaperLabel = wallpaperLabel,
                                transparency = savedTransparency,
                                layout = savedLayout,
                                shownLayout = shownLayout,
                                pages = pages,
                                currentPage = currentPage,
                                tileCounts = tileCounts,
                                deleteArmed = deleteArmed,
                                focusId = focusId,
                                bounds = bounds,
                                requester = ::requester,
                                onFocus = ::onFocusId,
                                onActivate = { activate(it, true) },
                                pulse = sectionPulse,
                                reduce = reduce,
                                settled = settled,
                            )
                        } else if (!widgetMode) {
                            XyGameBody(
                                twoCol = twoCol,
                                openRow = openRow,
                                detailRow = detailRow,
                                favoriteRow = favoriteRow,
                                leftOptionRows = leftOptionRows,
                                organizeRows = organizeRows,
                                artworkRows = artworkRows,
                                fallbackRows = fallbackRows,
                                sizeLabel = sizeLabel,
                                sizeOptions = sizeOptions,
                                savedSize = savedSize,
                                look = savedLook,
                                shownLook = shownLook,
                                coverPath = preview.coverPath,
                                heroPath = preview.heroPath,
                                logoPath = preview.logoPath,
                                pages = pages,
                                moveToPageCurrent = moveToPageCurrent,
                                focusId = focusId,
                                bounds = bounds,
                                requester = ::requester,
                                onFocus = ::onFocusId,
                                onActivate = { activate(it, true) },
                                pulse = sectionPulse,
                                reduce = reduce,
                                settled = settled,
                            )
                        } else if (widgetMode) {
                            XyWidgetBody(
                                twoCol = twoCol,
                                contextualRows = contextualRows,
                                arrangeRows = arrangeRows,
                                fallbackRows = fallbackRows,
                                sizeLabel = sizeLabel,
                                sizeOptions = sizeOptions,
                                savedSize = savedSize,
                                pages = pages,
                                moveToPageCurrent = moveToPageCurrent,
                                focusId = focusId,
                                bounds = bounds,
                                requester = ::requester,
                                onFocus = ::onFocusId,
                                onActivate = { activate(it, true) },
                            )
                        }
                    }
                    } // LocalXyFocusOverlayReady
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(footerH)
                        .drawBehind { drawLine(XyLine, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
                        .padding(horizontal = padH),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(canvasPx(25f)),
                ) {
                    XyHint("A", if (choiceFocused) "Apply" else if (focusId == "open") "Open" else "Select", XyHintGreen)
                    XyHint("B", "Back", accent)
                    Text("D-PAD   NAVIGATE", style = mono(canvasSp(13f), 500, XyMuted, 0.06f))
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (savedFlash) "SAVED" else "CHANGES SAVE AUTOMATICALLY",
                        style = mono(canvasSp(13f), 500, if (savedFlash) accent else XyMuted, 0.06f),
                    )
                }
            }
        }
    }
}

private val resetLabels = setOf("Reset box cover", "Reset hero image", "Reset logo", "Reset icon")

internal fun rowId(row: CtxRow): String = row.id.ifBlank {
    row.label.lowercase().replace(' ', '-')
}

@Composable
private fun XyEnter(index: Int, reduce: Boolean, settled: Boolean, content: @Composable () -> Unit) {
    val progress = remember { Animatable(if (settled || reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!settled && !reduce) {
            delay(50L + index * 45L)
            progress.animateTo(1f, tween(340, easing = XyEase))
        } else progress.snapTo(1f)
    }
    Box(
        Modifier.graphicsLayer {
            alpha = progress.value
            translationX = if (reduce) 0f else (1f - progress.value) * 28f * density
        },
    ) { content() }
}

@Composable
private fun XyHint(key: String, label: String, colorIn: Color) {
    val color = xboxHintColor(key) ?: colorIn // Jan 1 item 4 canonical Xbox colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(canvasPx(9f))) {
        Box(
            Modifier
                .height(canvasPx(30f))
                .border(1.dp, color, CircleShape)
                .padding(horizontal = canvasPx(8f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(key, style = riftTitle(canvasSp(14f), 600, color))
        }
        Text(label.uppercase(), style = mono(canvasSp(13f), 500, XyMuted, 0.06f))
    }
}

@Composable
private fun XySectionTabs(
    tabs: List<String>,
    active: Int,
    pulse: String?,
    requester: (Int) -> FocusRequester,
    onFocus: (Int) -> Unit,
    onJump: (Int) -> Unit,
    focusedId: String,
    bounds: MutableMap<String, Rect>,
) {
    val accent = LocalAccentColor.current
    val tabBounds = remember { mutableStateMapOf<Int, Rect>() }
    var barOrigin by remember { mutableStateOf(Offset.Zero) }
    Box(
        Modifier
            .fillMaxWidth()
            .height(canvasPx(60f))
            .padding(horizontal = canvasPx(52f))
            .onGloballyPositioned { barOrigin = it.boundsInRoot().topLeft }
            .drawBehind {
                drawLine(XyLine, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
                drawLine(XyLine, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            },
    ) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = canvasPx(16f)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(canvasPx(38f)),
        ) {
            tabs.forEachIndexed { index, label ->
                val focused = focusedId == "tab-$index"
                Text(
                    label,
                    style = riftTitle(canvasSp(21f), 500, if (index == active || focused) XyText else XyMuted),
                    modifier = Modifier
                        .focusRequester(requester(index))
                        .onFocusChanged { if (it.isFocused) onFocus(index) }
                        .onGloballyPositioned { coords ->
                            val r = coords.boundsInRoot()
                            bounds["tab-$index"] = r
                            tabBounds[index] = r
                        }
                        .foundationClickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onJump(index) }
                        .focusable(),
                )
            }
            Spacer(Modifier.weight(1f))
            Text("LT / RT    SWITCH SECTION", style = mono(canvasSp(13f), 500, XyMuted, 0.04f))
        }
        val target = tabBounds[active]
        if (target != null) {
            val x by animateFloatAsState(target.left - barOrigin.x, tween(260, easing = XyEase), label = "tabx")
            val w by animateFloatAsState(target.width, tween(260, easing = XyEase), label = "tabw")
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .offset { IntOffset(x.roundToInt(), 0) }
                    .width(with(LocalDensity.current) { w.toDp() })
                    .height(canvasPx(3f))
                    .background(accent),
            )
        }
    }
}

@Composable
private fun XyFitTitle(text: String, homeMode: Boolean) {
    val mockupPx = if (homeMode) 52f else 43f
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val tracking = (if (homeMode) -1.6f else -1.2f) * canvasScale()
    val lineHeight = if (homeMode) 56f / 52f else 46f / 43f
    val spPerPx = canvasSp(1f)
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val maxWidthPx = constraints.maxWidth
        fun styleAt(px: Float) = riftTitle(
            px * spPerPx,
            600,
            XyText,
            lineHeight = lineHeight,
        ).copy(letterSpacing = androidx.compose.ui.unit.TextUnit(tracking, androidx.compose.ui.unit.TextUnitType.Sp))
        var sizePx = mockupPx
        val unbounded = androidx.compose.ui.unit.Constraints(maxWidth = androidx.compose.ui.unit.Constraints.Infinity)
        var layout = measurer.measure(text = text, style = styleAt(sizePx), maxLines = 1, softWrap = false, constraints = unbounded)
        if (layout.size.width > maxWidthPx) {
            var lo = 12f
            var hi = mockupPx
            repeat(14) {
                val mid = (lo + hi) / 2f
                val measured = measurer.measure(text = text, style = styleAt(mid), maxLines = 1, softWrap = false, constraints = unbounded)
                if (measured.size.width <= maxWidthPx) lo = mid else hi = mid
            }
            sizePx = lo
        }
        Text(
            text,
            style = styleAt(sizePx),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Visible,
        )
    }
}
