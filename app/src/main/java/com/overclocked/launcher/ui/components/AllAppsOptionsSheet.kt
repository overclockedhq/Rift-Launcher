package com.overclocked.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.focus.focusProperties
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.zIndex
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overclocked.launcher.controlcenter.CcIcons
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.AppCategory
import com.overclocked.launcher.data.InstalledApp
import androidx.compose.foundation.clickable
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SheetEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val CloseEase = CubicBezierEasing(0.4f, 0f, 0.8f, 0.5f)
private val SheetBg = Color(0xFF16151B)
private val SheetInk = Color(0xFFF2F1F5)
private val SheetMuted = Color(0xFF8F8D99)
private val SheetLine = Color.White.copy(alpha = 0.08f)
private val HintGreen = Color(0xFF75C99A)
private val HintGold = Color(0xFFDFBD70)
private val LocalSheetPreview = compositionLocalOf { false }

private enum class SheetFocus {
    LAUNCH, FAVORITE, PIN, ART, META, TREAT, TREAT_SEG, RESET, CATEGORY, CATEGORY_SEG, INFO, UNINSTALL
}

/**
 * Sally All Apps options sheet. Bottom sheet on the 1920 canvas, with the
 * open / close motion from the prototype. Every existing All Apps callback
 * stays wired.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun AllAppsOptionsSheet(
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
    onDismiss: () -> Unit,
    sourceBounds: Rect? = null,
    previewSettled: Boolean = false,
    previewFocus: String = "launch",
    previewExpandTreat: Boolean = false,
    previewExpandCategory: Boolean = false,
    previewFlight: Float? = null,
    previewHeaderBounds: Rect? = null,
    onSourceHidden: (Boolean) -> Unit = {},
) {
    val accent = LocalAccentColor.current
    val reduce = LocalReduceEffects.current || previewSettled
    val scope = rememberCoroutineScope()
    var favorite by remember(app.packageName) { mutableStateOf(isFavorite) }
    var pinned by remember(app.packageName) { mutableStateOf(isPinned) }
    var gameFlag by remember(app.packageName) { mutableStateOf(isGame) }
    var category by remember(app.packageName) { mutableStateOf(app.category) }
    var customArt by remember(app.packageName) { mutableStateOf(hasCustomArtwork) }
    var treatOpen by remember { mutableStateOf(previewExpandTreat) }
    var categoryOpen by remember { mutableStateOf(previewExpandCategory) }
    var focus by remember { mutableStateOf(focusFromPreview(previewFocus)) }
    var closing by remember { mutableStateOf(false) }
    var pinToast by remember { mutableStateOf(false) }
    val bounds = remember { mutableStateMapOf<SheetFocus, Rect>() }
    val rootFocus = remember { FocusRequester() }
    val sheetY = remember { Animatable(if (previewSettled && previewFlight == null) 0f else 1f) }
    val dim = remember { Animatable(if (previewSettled && previewFlight == null) 1f else 0f) }
    val flight = remember { Animatable(previewFlight ?: if (previewSettled) 1f else 0f) }
    var headerBounds by remember { mutableStateOf<Rect?>(null) }
    var flying by remember { mutableStateOf(previewFlight != null || (!previewSettled && sourceBounds != null)) }
    val flightOpenEase = CubicBezierEasing(0.12f, 0.72f, 0.25f, 1f)
    val flightCloseEase = CubicBezierEasing(0.4f, 0f, 0.4f, 1f)

    fun closeThen(after: () -> Unit) {
        if (closing) return
        closing = true
        scope.launch {
            if (!reduce) {
                flying = sourceBounds != null
                onSourceHidden(flying)
                launch { dim.animateTo(0f, tween(200, easing = CloseEase)) }
                launch { if (flying) flight.animateTo(0f, tween(200, easing = flightCloseEase)) }
                sheetY.animateTo(1f, tween(200, easing = CloseEase))
            }
            onSourceHidden(false)
            after()
            onDismiss()
        }
    }

    LaunchedEffect(Unit) {
        if (previewFlight != null) {
            sheetY.snapTo(0f)
            dim.snapTo(1f)
            flying = true
            onSourceHidden(true)
            androidx.compose.runtime.withFrameNanos { }
            androidx.compose.runtime.withFrameNanos { }
            flight.snapTo(previewFlight)
        } else if (!previewSettled && !reduce) {
            launch { dim.animateTo(1f, tween(320, easing = SheetEase)) }
            sheetY.snapTo(1f)
            if (sourceBounds != null) {
                flying = true
                onSourceHidden(true)
                flight.snapTo(0f)
                launch { flight.animateTo(1f, tween(320, easing = flightOpenEase)) }
            }
            sheetY.animateTo(-0.008f, tween(250, easing = CubicBezierEasing(0.12f, 0.72f, 0.25f, 1f)))
            sheetY.animateTo(0f, tween(70, easing = SheetEase))
            flying = false
            onSourceHidden(false)
        } else {
            sheetY.snapTo(0f)
            dim.snapTo(1f)
            flight.snapTo(1f)
            flying = false
        }
        delay(50)
        if (!previewSettled) runCatching { rootFocus.requestFocus() }
    }

    val leftCol = buildList {
        add(SheetFocus.ART); add(SheetFocus.META); add(SheetFocus.TREAT)
        if (treatOpen) add(SheetFocus.TREAT_SEG)
        if (customArt) add(SheetFocus.RESET)
    }
    val rightCol = buildList {
        add(SheetFocus.CATEGORY)
        if (categoryOpen) add(SheetFocus.CATEGORY_SEG)
        add(SheetFocus.INFO); add(SheetFocus.UNINSTALL)
    }
    val top = listOf(SheetFocus.LAUNCH, SheetFocus.FAVORITE, SheetFocus.PIN)

    CompositionLocalProvider(LocalSheetPreview provides previewSettled) {
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0xFF050408).copy(alpha = 0.78f * dim.value))
                .clickable { closeThen {} },
        )
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val twoCol = maxWidth > maxHeight
            val sheetW = if (twoCol) canvasPx(1680f) else maxWidth
            val collapsed = canvasPx(862f)
            val extra = canvasPx(86f) * maxOf(if (treatOpen) 1 else 0, if (categoryOpen) 1 else 0)
            val sheetH = (collapsed + extra).coerceAtMost(maxHeight)
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .width(sheetW)
                    .height(sheetH)
                    .graphicsLayer { translationY = sheetY.value * size.height }
                    .clip(RoundedCornerShape(topStart = canvasPx(28f), topEnd = canvasPx(28f)))
                    .background(SheetBg)
                    .background(
                        Brush.radialGradient(
                            listOf(accent.copy(alpha = 0.09f), Color.Transparent),
                            center = Offset(80f, 0f),
                            radius = 800f,
                        ),
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(topStart = canvasPx(28f), topEnd = canvasPx(28f)))
                    .focusRequester(rootFocus)
                    .focusProperties { exit = { androidx.compose.ui.focus.FocusRequester.Cancel } }
                    .focusGroup()
                    .focusable()
                    .onPreviewKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (e.key) {
                            Key.DirectionUp -> { focus = moveFocus(focus, "up", top, leftCol, rightCol); true }
                            Key.DirectionDown -> { focus = moveFocus(focus, "down", top, leftCol, rightCol); true }
                            Key.DirectionLeft -> {
                                if (focus == SheetFocus.TREAT_SEG) {
                                    gameFlag = false; onSetGame(false)
                                } else if (focus == SheetFocus.CATEGORY_SEG) {
                                    category = prevCategory(category); onSetCategory(category.takeIf { it != AppCategory.ALL })
                                } else focus = moveFocus(focus, "left", top, leftCol, rightCol)
                                true
                            }
                            Key.DirectionRight -> {
                                if (focus == SheetFocus.TREAT_SEG) {
                                    gameFlag = true; onSetGame(true)
                                } else if (focus == SheetFocus.CATEGORY_SEG) {
                                    category = nextCategory(category); onSetCategory(category.takeIf { it != AppCategory.ALL })
                                } else focus = moveFocus(focus, "right", top, leftCol, rightCol)
                                true
                            }
                            Key.ButtonL1, Key.ButtonR1 -> {
                                focus = if (focus in rightCol) leftCol.first() else rightCol.first()
                                true
                            }
                            Key.DirectionCenter, Key.Enter, Key.ButtonA -> {
                                activate(
                                    focus, favorite, pinned, gameFlag, treatOpen, categoryOpen, customArt,
                                    onLaunch = { onLaunch(); closeThen {} },
                                    onFavorite = { favorite = !favorite; onToggleFavorite() },
                                    onPin = {
                                        pinned = !pinned; onTogglePin()
                                        if (pinned) {
                                            pinToast = true
                                            scope.launch { delay(1700); pinToast = false }
                                        }
                                    },
                                    onArt = { onEditArtwork(); closeThen {} },
                                    onMeta = { onEditMetadata(); closeThen {} },
                                    onTreat = { treatOpen = !treatOpen; focus = if (treatOpen) SheetFocus.TREAT_SEG else SheetFocus.TREAT },
                                    onReset = { customArt = false; onResetArtwork(); closeThen {} },
                                    onCategory = { categoryOpen = !categoryOpen; focus = if (categoryOpen) SheetFocus.CATEGORY_SEG else SheetFocus.CATEGORY },
                                    onInfo = { onAppInfo(); closeThen {} },
                                    onUninstall = { onUninstall(); closeThen {} },
                                )
                                true
                            }
                            Key.Back, Key.ButtonB, Key.Escape, Key.ButtonY -> { closeThen {}; true }
                            else -> false
                        }
                    },
            ) {
                Box(Modifier.fillMaxWidth().padding(top = canvasPx(14f)), contentAlignment = Alignment.TopCenter) {
                    Box(Modifier.size(canvasPx(48f), canvasPx(3f)).background(Color.White.copy(alpha = 0.16f), RoundedCornerShape(2.dp)))
                }
                HeaderRow(app, favorite, gameFlag, accent, hideIcon = flying, onIconBounds = { headerBounds = it })
                ActionRow(
                    favorite, pinned, accent, focus,
                    onLaunch = { onLaunch(); closeThen {} },
                    onFavorite = { favorite = !favorite; onToggleFavorite() },
                    onPin = {
                        pinned = !pinned; onTogglePin()
                        if (pinned) {
                            pinToast = true
                            scope.launch { delay(1700); pinToast = false }
                        }
                    },
                    onFocus = { focus = it },
                    bounds = bounds,
                )
                var contentBounds by remember { mutableStateOf<Rect?>(null) }
                Box(Modifier.weight(1f).fillMaxWidth().onGloballyPositioned { contentBounds = it.boundsInRoot() }) {
                    val indicator = bounds[focus]
                    val origin = contentBounds
                    if (indicator != null && origin != null && focus != SheetFocus.LAUNCH) {
                        val x by animateFloatAsState(indicator.left - origin.left, tween(if (reduce) 0 else 250, easing = SheetEase), label = "fx")
                        val y by animateFloatAsState(indicator.top - origin.top, tween(if (reduce) 0 else 250, easing = SheetEase), label = "fy")
                        val w by animateFloatAsState(indicator.width, tween(if (reduce) 0 else 250, easing = SheetEase), label = "fw")
                        val h by animateFloatAsState(indicator.height, tween(if (reduce) 0 else 250, easing = SheetEase), label = "fh")
                        Box(
                            Modifier
                                .zIndex(2f)
                                .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                                .size(with(LocalDensity.current) { w.toDp() }, with(LocalDensity.current) { h.toDp() })
                                .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.15f), accent.copy(alpha = 0.03f))))
                                .drawBehind { drawRect(accent, size = androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height)) },
                        )
                    }
                    if (twoCol) {
                        Row(Modifier.fillMaxSize().padding(start = canvasPx(64f), end = canvasPx(64f), top = canvasPx(26f), bottom = canvasPx(24f))) {
                            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                                EditColumn(app, customArt, gameFlag, treatOpen, accent, focus, bounds, { focus = it },
                                    onArt = { onEditArtwork(); closeThen {} },
                                    onMeta = { onEditMetadata(); closeThen {} },
                                    onTreat = { treatOpen = !treatOpen },
                                    onSetGame = { gameFlag = it; onSetGame(it) },
                                    onReset = { customArt = false; onResetArtwork(); closeThen {} },
                                )
                            }
                            Box(Modifier.padding(horizontal = canvasPx(36f)).width(1.dp).fillMaxHeight().background(SheetLine))
                            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                                RightColumn(category, categoryOpen, accent, focus, bounds, { focus = it },
                                    onCategory = { categoryOpen = !categoryOpen },
                                    onSetCategory = { category = it ?: AppCategory.ALL; onSetCategory(it) },
                                    onInfo = { onAppInfo(); closeThen {} },
                                    onUninstall = { onUninstall(); closeThen {} },
                                )
                            }
                        }
                    } else {
                        Column(Modifier.fillMaxSize().padding(horizontal = canvasPx(32f)).verticalScroll(rememberScrollState())) {
                            EditColumn(app, customArt, gameFlag, treatOpen, accent, focus, bounds, { focus = it },
                                onArt = { onEditArtwork(); closeThen {} },
                                onMeta = { onEditMetadata(); closeThen {} },
                                onTreat = { treatOpen = !treatOpen },
                                onSetGame = { gameFlag = it; onSetGame(it) },
                                onReset = { customArt = false; onResetArtwork(); closeThen {} },
                            )
                            RightColumn(category, categoryOpen, accent, focus, bounds, { focus = it },
                                onCategory = { categoryOpen = !categoryOpen },
                                onSetCategory = { category = it ?: AppCategory.ALL; onSetCategory(it) },
                                onInfo = { onAppInfo(); closeThen {} },
                                onUninstall = { onUninstall(); closeThen {} },
                            )
                        }
                    }
                }
                FooterRow(pinToast, app.label, accent)
            }
        }
        val from = sourceBounds
        val to = headerBounds ?: previewHeaderBounds
        if (flying && from != null && to != null) {
            val t = flight.value
            val x = from.left + (to.left - from.left) * t
            val y = from.top + (to.top - from.top) * t
            val w = from.width + (to.width - from.width) * t
            val h = from.height + (to.height - from.height) * t
            Box(
                Modifier
                    .zIndex(4f)
                    .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                    .size(with(LocalDensity.current) { w.toDp() }, with(LocalDensity.current) { h.toDp() }),
            ) {
                AppIconTile(app.label, app.icon, with(LocalDensity.current) { w.toDp() }, packageName = app.packageName)
            }
        }
    }
    }
}

@Composable
private fun HeaderRow(
    app: InstalledApp,
    favorite: Boolean,
    game: Boolean,
    accent: Color,
    hideIcon: Boolean,
    onIconBounds: (Rect) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().height(canvasPx(172f)).padding(start = canvasPx(64f), end = canvasPx(64f), top = canvasPx(40f), bottom = canvasPx(28f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.onGloballyPositioned { onIconBounds(it.boundsInRoot()) }.graphicsLayer { alpha = if (hideIcon) 0f else 1f }) {
            AppIconTile(app.label, app.icon, canvasPx(104f), packageName = app.packageName)
        }
        Spacer(Modifier.width(canvasPx(28f)))
        Column(Modifier.weight(1f)) {
            Text(app.label, style = riftTitle(canvasSp(50f), 600, SheetInk).copy(letterSpacing = canvasSp(-1.5f).sp, lineHeight = canvasSp(58f).sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(canvasPx(7f)))
            Text(app.packageName, style = mono(canvasSp(18f), 500, SheetMuted), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = canvasPx(900f)))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(canvasPx(28f))) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(SallyStrokeIcons.Star, null, tint = if (favorite) accent else SheetMuted, modifier = Modifier.size(canvasPx(21f)))
                Spacer(Modifier.width(canvasPx(8f)))
                Text(if (favorite) "Favorite" else "Not a favorite", style = sans(canvasSp(20f), 500, if (favorite) accent else SheetMuted))
            }
            Box(Modifier.width(1.dp).height(canvasPx(32f)).background(SheetLine))
            Text(if (game) "Game" else "App", style = riftTitle(canvasSp(24f), 600, accent))
        }
    }
}

@Composable
private fun ActionRow(
    favorite: Boolean,
    pinned: Boolean,
    accent: Color,
    focus: SheetFocus,
    onLaunch: () -> Unit,
    onFavorite: () -> Unit,
    onPin: () -> Unit,
    onFocus: (SheetFocus) -> Unit,
    bounds: MutableMap<SheetFocus, Rect>,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = canvasPx(64f), vertical = canvasPx(24f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(canvasPx(24f)),
    ) {
        val preview = LocalSheetPreview.current
    val launchFocused = focus == SheetFocus.LAUNCH
        Box(
            Modifier
                .size(canvasPx(300f), canvasPx(68f))
                .then(if (launchFocused) Modifier.border(2.dp, SheetInk, RoundedCornerShape(canvasPx(10f))).padding(canvasPx(4f)) else Modifier)
                .clip(RoundedCornerShape(canvasPx(6f)))
                .background(accent)
                .onGloballyPositioned { bounds[SheetFocus.LAUNCH] = it.boundsInRoot() }
                .onFocusChanged { if (it.isFocused && !preview) onFocus(SheetFocus.LAUNCH) }
                .clickable(onClick = onLaunch),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(SallyStrokeIcons.Play, null, tint = Color(0xFF171116), modifier = Modifier.size(canvasPx(22f)))
                Spacer(Modifier.width(canvasPx(8f)))
                Text("Launch", style = riftTitle(canvasSp(23f), 600, Color(0xFF171116)))
            }
        }
        TextAction(
            icon = SallyStrokeIcons.Star,
            label = if (favorite) "Unfavorite" else "Favorite",
            active = favorite,
            focused = focus == SheetFocus.FAVORITE,
            accent = accent,
            minWidth = 270f,
            modifier = Modifier.onGloballyPositioned { bounds[SheetFocus.FAVORITE] = it.boundsInRoot() },
            onFocus = { onFocus(SheetFocus.FAVORITE) },
            onClick = onFavorite,
        )
        TextAction(
            icon = if (pinned) SallyStrokeIcons.Check else SallyStrokeIcons.Pin,
            label = if (pinned) "Pinned to home" else "Pin to home",
            active = pinned,
            focused = focus == SheetFocus.PIN,
            accent = accent,
            minWidth = 310f,
            modifier = Modifier.onGloballyPositioned { bounds[SheetFocus.PIN] = it.boundsInRoot() },
            onFocus = { onFocus(SheetFocus.PIN) },
            onClick = onPin,
        )
    }
}

@Composable
private fun TextAction(
    icon: ImageVector,
    label: String,
    active: Boolean,
    focused: Boolean,
    accent: Color,
    minWidth: Float,
    modifier: Modifier,
    onFocus: () -> Unit,
    onClick: () -> Unit,
) {
    val preview = LocalSheetPreview.current
    Row(
        modifier
            .then(if (focused) Modifier.border(2.dp, SheetInk, RoundedCornerShape(canvasPx(10f))) else Modifier)
            .height(canvasPx(68f))
            .widthIn(min = canvasPx(minWidth))
            .onFocusChanged { if (it.isFocused && !preview) onFocus() }
            .clickable(onClick = onClick)
            .padding(horizontal = canvasPx(12f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (active) accent else SheetInk, modifier = Modifier.size(canvasPx(22f)))
        Spacer(Modifier.width(canvasPx(10f)))
        Text(label, style = riftTitle(canvasSp(23f), 600, if (active) accent else SheetInk))
    }
}

@Composable
private fun EditColumn(
    app: InstalledApp,
    customArt: Boolean,
    gameFlag: Boolean,
    treatOpen: Boolean,
    accent: Color,
    focus: SheetFocus,
    bounds: MutableMap<SheetFocus, Rect>,
    onFocus: (SheetFocus) -> Unit,
    onArt: () -> Unit,
    onMeta: () -> Unit,
    onTreat: () -> Unit,
    onSetGame: (Boolean) -> Unit,
    onReset: () -> Unit,
) {
    SectionHead("EDIT", "Appearance and how Rift treats this app")
    Row(Modifier.fillMaxWidth().height(canvasPx(76f)).padding(horizontal = canvasPx(20f)), verticalAlignment = Alignment.CenterVertically) {
        AppIconTile(app.label, app.icon, canvasPx(48f), packageName = app.packageName)
        Spacer(Modifier.width(canvasPx(18f)))
        Column {
            Text(if (customArt) "Custom artwork set" else "Stock icon", style = sans(canvasSp(26f), 600, SheetInk))
            Spacer(Modifier.height(canvasPx(4f)))
            Text(
                if (customArt) "Shown on the squircle tile in All Apps and on Home." else "The app's own icon shows until you pick artwork.",
                style = sans(canvasSp(19f), 400, SheetMuted),
            )
        }
    }
    SheetRow(SheetFocus.ART, SallyStrokeIcons.Image, "Edit artwork", "SteamGridDB and your own images", null, false, accent, focus, bounds, onFocus, onArt)
    SheetRow(SheetFocus.META, SallyStrokeIcons.Edit, "Edit metadata", "Name and details Rift shows", null, false, accent, focus, bounds, onFocus, onMeta)
    SheetRow(SheetFocus.TREAT, SallyStrokeIcons.Swap, "Treat as", "Show this in your games or your apps", if (gameFlag) "Game" else "App", treatOpen, accent, focus, bounds, onFocus, onTreat)
    if (treatOpen) {
        SegmentRow(SheetFocus.TREAT_SEG, listOf("App", "Game"), if (gameFlag) "Game" else "App", accent, focus, bounds, onFocus) {
            onSetGame(it == "Game")
        }
    }
    if (customArt) {
        SheetRow(SheetFocus.RESET, SallyStrokeIcons.Reset, "Reset artwork", "Restore the app's own icon", null, false, accent, focus, bounds, onFocus, onReset)
    }
}

@Composable
private fun RightColumn(
    category: AppCategory,
    categoryOpen: Boolean,
    accent: Color,
    focus: SheetFocus,
    bounds: MutableMap<SheetFocus, Rect>,
    onFocus: (SheetFocus) -> Unit,
    onCategory: () -> Unit,
    onSetCategory: (AppCategory?) -> Unit,
    onInfo: () -> Unit,
    onUninstall: () -> Unit,
) {
    SectionHead("CATEGORY", null)
    val catLabel = categorySheetLabel(category)
    SheetRow(SheetFocus.CATEGORY, SallyStrokeIcons.Tag, "Category", "Which All Apps filter this appears under", catLabel, categoryOpen, accent, focus, bounds, onFocus, onCategory)
    if (categoryOpen) {
        SegmentRow(SheetFocus.CATEGORY_SEG, listOf("All", "Emulators", "Games", "Media", "Tools"), catLabel, accent, focus, bounds, onFocus) { pick ->
            onSetCategory(
                when (pick) {
                    "Emulators" -> AppCategory.EMULATORS
                    "Games" -> AppCategory.GAMES
                    "Media" -> AppCategory.MEDIA
                    "Tools" -> AppCategory.TOOLS
                    else -> null
                },
            )
        }
    }
    Spacer(Modifier.height(canvasPx(24f)))
    SectionHead("SYSTEM", "Android's own screens for this app")
    SheetRow(SheetFocus.INFO, SallyStrokeIcons.Info, "App info", "Storage, permissions and version", null, false, accent, focus, bounds, onFocus, onInfo)
    SheetRow(SheetFocus.UNINSTALL, SallyStrokeIcons.Trash, "Uninstall", "Remove this app from your device", null, false, accent, focus, bounds, onFocus, onUninstall, danger = true)
}

@Composable
private fun SectionHead(title: String, note: String?) {
    Row(Modifier.fillMaxWidth().height(canvasPx(66f)).padding(horizontal = canvasPx(20f)), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = mono(canvasSp(17f), 500, SheetMuted, 0.12f))
        Spacer(Modifier.weight(1f))
        if (note != null) Text(note, style = sans(canvasSp(19f), 400, SheetMuted))
    }
}

@Composable
private fun SheetRow(
    id: SheetFocus,
    icon: ImageVector,
    title: String,
    desc: String,
    value: String?,
    expanded: Boolean,
    accent: Color,
    focus: SheetFocus,
    bounds: MutableMap<SheetFocus, Rect>,
    onFocus: (SheetFocus) -> Unit,
    onClick: () -> Unit,
    danger: Boolean = false,
) {
    val preview = LocalSheetPreview.current
    val chev by animateFloatAsState(if (expanded) 180f else 0f, tween(300, easing = SheetEase), label = "chev")
    Row(
        Modifier
            .fillMaxWidth()
            .height(canvasPx(76f))
            .onGloballyPositioned { bounds[id] = it.boundsInRoot() }
            .onFocusChanged { if (it.isFocused && !preview) onFocus(id) }
            .clickable(onClick = onClick)
            .then(
                if (focus == id) Modifier
                    .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.15f), accent.copy(alpha = 0.03f))))
                    .border(2.dp, SheetInk, RoundedCornerShape(canvasPx(10f)))
                else Modifier
            )
            .padding(horizontal = canvasPx(20f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (danger) accent else SheetMuted, modifier = Modifier.size(canvasPx(26f)))
        Spacer(Modifier.width(canvasPx(18f)))
        Column(Modifier.weight(1f)) {
            Text(title, style = sans(canvasSp(26f), 600, if (danger) accent else SheetInk))
            Spacer(Modifier.height(canvasPx(4f)))
            Text(desc, style = sans(canvasSp(19f), 400, SheetMuted))
        }
        if (value != null) {
            Text(value, style = sans(canvasSp(23f), 500, accent))
            Spacer(Modifier.width(canvasPx(8f)))
            Icon(SallyStrokeIcons.Down, null, tint = SheetMuted, modifier = Modifier.size(canvasPx(20f)).rotate(chev))
        } else {
            Icon(SallyStrokeIcons.Right, null, tint = SheetMuted, modifier = Modifier.size(canvasPx(20f)))
        }
    }
}

@Composable
private fun SegmentRow(
    id: SheetFocus,
    options: List<String>,
    selected: String,
    accent: Color,
    focus: SheetFocus,
    bounds: MutableMap<SheetFocus, Rect>,
    onFocus: (SheetFocus) -> Unit,
    onPick: (String) -> Unit,
) {
    val preview = LocalSheetPreview.current
    Row(
        Modifier
            .fillMaxWidth()
            .height(canvasPx(86f))
            .padding(start = canvasPx(64f))
            .onGloballyPositioned { bounds[id] = it.boundsInRoot() }
            .onFocusChanged { if (it.isFocused && !preview) onFocus(id) }
            .then(if (focus == id) Modifier.border(2.dp, SheetInk, RoundedCornerShape(canvasPx(10f))) else Modifier)
            .focusable(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(canvasPx(30f)),
    ) {
        options.forEach { opt ->
            val on = opt == selected
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onPick(opt) }) {
                Text(opt, style = riftTitle(canvasSp(21f), 600, if (on) accent else SheetMuted))
                Spacer(Modifier.height(canvasPx(6f)))
                Box(Modifier.width(if (on) canvasPx(36f) else 0.dp).height(canvasPx(3f)).background(accent))
            }
        }
    }
}

@Composable
private fun FooterRow(pinToast: Boolean, appLabel: String, accent: Color) {
    Row(
        Modifier.fillMaxWidth().height(canvasPx(76f)).drawBehind {
            drawLine(SheetLine, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
        }.padding(horizontal = canvasPx(64f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HintChip("A", "SELECT", HintGreen)
        Spacer(Modifier.width(canvasPx(22f)))
        HintChip("B", "BACK", accent)
        Spacer(Modifier.width(canvasPx(22f)))
        HintChip("Y", "MENU", HintGold)
        Spacer(Modifier.width(canvasPx(22f)))
        HintChip("L", "NAVIGATE", SheetMuted)
        Spacer(Modifier.weight(1f))
        if (pinToast) {
            Text("Pinned  $appLabel was added to Home", style = sans(canvasSp(16f), 500, SheetInk))
        } else {
            Text("CHANGES SAVE AUTOMATICALLY", style = mono(canvasSp(14f), 500, SheetMuted, 0.06f))
        }
    }
}

@Composable
private fun HintChip(key: String, label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(canvasPx(32f)).border(1.5.dp, color, CircleShape), contentAlignment = Alignment.Center) {
            Text(key, style = riftTitle(canvasSp(15f), 600, color))
        }
        Spacer(Modifier.width(canvasPx(8f)))
        Text(label, style = mono(canvasSp(14f), 500, SheetMuted, 0.06f))
    }
}

private fun focusFromPreview(name: String) = when (name) {
    "art" -> SheetFocus.ART
    "category" -> SheetFocus.CATEGORY
    "category-seg" -> SheetFocus.CATEGORY_SEG
    "favorite" -> SheetFocus.FAVORITE
    else -> SheetFocus.LAUNCH
}

private fun moveFocus(cur: SheetFocus, dir: String, top: List<SheetFocus>, left: List<SheetFocus>, right: List<SheetFocus>): SheetFocus {
    if (cur in top) {
        val i = top.indexOf(cur)
        return when (dir) {
            "left" -> top[(i - 1).coerceAtLeast(0)]
            "right" -> top[(i + 1).coerceAtMost(top.lastIndex)]
            "down" -> if (cur == SheetFocus.PIN) right.first() else left.first()
            else -> cur
        }
    }
    val col = if (cur in left) left else right
    val i = col.indexOf(cur).coerceAtLeast(0)
    return when (dir) {
        "up" -> if (i == 0) SheetFocus.LAUNCH else col[i - 1]
        "down" -> col.getOrElse(i + 1) { cur }
        "left", "right" -> if (cur in left) right.first() else left.first()
        else -> cur
    }
}

private fun activate(
    focus: SheetFocus,
    favorite: Boolean,
    pinned: Boolean,
    gameFlag: Boolean,
    treatOpen: Boolean,
    categoryOpen: Boolean,
    customArt: Boolean,
    onLaunch: () -> Unit,
    onFavorite: () -> Unit,
    onPin: () -> Unit,
    onArt: () -> Unit,
    onMeta: () -> Unit,
    onTreat: () -> Unit,
    onReset: () -> Unit,
    onCategory: () -> Unit,
    onInfo: () -> Unit,
    onUninstall: () -> Unit,
) {
    when (focus) {
        SheetFocus.LAUNCH -> onLaunch()
        SheetFocus.FAVORITE -> onFavorite()
        SheetFocus.PIN -> onPin()
        SheetFocus.ART -> onArt()
        SheetFocus.META -> onMeta()
        SheetFocus.TREAT, SheetFocus.TREAT_SEG -> onTreat()
        SheetFocus.RESET -> if (customArt) onReset()
        SheetFocus.CATEGORY, SheetFocus.CATEGORY_SEG -> onCategory()
        SheetFocus.INFO -> onInfo()
        SheetFocus.UNINSTALL -> onUninstall()
    }
}

private fun categorySheetLabel(category: AppCategory) = when (category) {
    AppCategory.ALL -> "All"
    AppCategory.EMULATORS -> "Emulators"
    AppCategory.GAMES -> "Games"
    AppCategory.MEDIA -> "Media"
    AppCategory.TOOLS -> "Tools"
    AppCategory.OTHER -> "Other"
}

private fun nextCategory(cur: AppCategory) = when (cur) {
    AppCategory.ALL -> AppCategory.EMULATORS
    AppCategory.EMULATORS -> AppCategory.GAMES
    AppCategory.GAMES -> AppCategory.MEDIA
    AppCategory.MEDIA -> AppCategory.TOOLS
    AppCategory.TOOLS -> AppCategory.TOOLS
    AppCategory.OTHER -> AppCategory.OTHER
}

private fun prevCategory(cur: AppCategory) = when (cur) {
    AppCategory.ALL -> AppCategory.ALL
    AppCategory.EMULATORS -> AppCategory.ALL
    AppCategory.GAMES -> AppCategory.EMULATORS
    AppCategory.MEDIA -> AppCategory.GAMES
    AppCategory.TOOLS -> AppCategory.MEDIA
    AppCategory.OTHER -> AppCategory.TOOLS
}
