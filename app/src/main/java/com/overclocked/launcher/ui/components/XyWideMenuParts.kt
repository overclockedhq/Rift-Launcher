package com.overclocked.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable as foundationClickable
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.min
import kotlin.math.roundToInt
import com.overclocked.launcher.ui.theme.LocalReduceEffects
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
import com.overclocked.launcher.ui.theme.readableOn

private val XyText = Color(0xFFF2F1F5)
private val XyMuted = Color(0xFF8F8D99)
private val XyLine = Color.White.copy(alpha = 0.08f)
private val XyOnAccent = Color(0xFF171116)
private val XyEase = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

@Composable
internal fun XyGameBody(
    twoCol: Boolean,
    openRow: CtxRow?,
    detailRow: CtxRow?,
    favoriteRow: CtxRow?,
    leftOptionRows: List<CtxRow>,
    organizeRows: List<CtxRow>,
    artworkRows: List<CtxRow>,
    fallbackRows: List<CtxRow>,
    sizeLabel: String,
    sizeOptions: List<String>?,
    savedSize: Int,
    look: GameHomeLook,
    shownLook: GameHomeLook,
    coverPath: String?,
    heroPath: String?,
    logoPath: String?,
    pages: List<HomePage>,
    moveToPageCurrent: Int?,
    focusId: String,
    bounds: MutableMap<String, Rect>,
    requester: (String) -> FocusRequester,
    onFocus: (String) -> Unit,
    onActivate: (String) -> Unit,
    pulse: String?,
    reduce: Boolean,
    settled: Boolean,
) {
    Column(Modifier.fillMaxSize().padding(top = canvasPx(24f))) {
        XyEnterCol(2, reduce, settled) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = canvasPx(22f)).drawBehind {
                    drawLine(XyLine, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
                },
                horizontalArrangement = Arrangement.spacedBy(canvasPx(18f)),
            ) {
                if (openRow != null) {
                    XyPrimaryButton(
                        id = "open",
                        label = "Open",
                        icon = CcIcons.Play,
                        focused = focusId == "open",
                        modifier = Modifier.weight(1.15f),
                        requester = requester("open"),
                        bounds = bounds,
                        onFocus = onFocus,
                        onActivate = onActivate,
                    )
                }
                if (detailRow != null) {
                    XyActionButton("details", "Game details", CcIcons.Info, focusId == "details", Modifier.weight(1f), requester("details"), bounds, onFocus, onActivate)
                }
                if (favoriteRow != null) {
                    val on = favoriteRow.toggle == true || favoriteRow.label == "Favorited"
                    XyActionButton(
                        "favorite",
                        if (on) "Favorited" else "Favorite",
                        CcIcons.Star,
                        focusId == "favorite",
                        Modifier.weight(1f),
                        requester("favorite"),
                        bounds,
                        onFocus,
                        onActivate,
                        accentIcon = on,
                    )
                }
            }
        }
        val left: @Composable () -> Unit = {
            XyEnterCol(3, reduce, settled) {
                Column {
                    XySection("Options", pulse == "options")
                    leftOptionRows.forEach { row ->
                        XyFlatRow(rowId(row), row.icon, row.label, row.sublabel, row.monoValue, row.chevron, row.danger, focusId, bounds, requester, onFocus, onActivate, tall = true)
                    }
                    fallbackRows.forEach { row ->
                        XyFlatRow(rowId(row), row.icon, row.label, row.sublabel, row.monoValue, row.chevron, row.danger, focusId, bounds, requester, onFocus, onActivate)
                    }
                    Spacer(Modifier.height(canvasPx(28f)))
                    XySection("Organize", pulse == "organize")
                    organizeRows.filter { !it.danger }.forEach { row ->
                        val value = when (row.label) {
                            "Mark as beaten" -> if (row.toggle == true) "Beaten" else "Not yet"
                            else -> row.monoValue
                        }
                        XyFlatRow(rowId(row), row.icon, row.label, null, value, row.chevron, false, focusId, bounds, requester, onFocus, onActivate, compact = true)
                    }
                    if (onMoveVisible(moveToPageCurrent, pages)) {
                        Spacer(Modifier.height(canvasPx(18f)))
                        XySection("Move to page", pulse == "organize", value = pages.getOrNull(moveToPageCurrent ?: 0)?.name)
                        XyTextSegments(
                            ids = pages.indices.map { "move-$it" },
                            labels = pages.map { it.name },
                            selected = moveToPageCurrent ?: 0,
                            focusId = focusId,
                            bounds = bounds,
                            requester = requester,
                            onFocus = onFocus,
                            onActivate = onActivate,
                        )
                    }
                    organizeRows.filter { it.danger }.forEach { row ->
                        Spacer(Modifier.height(canvasPx(8f)))
                        XyFlatRow(rowId(row), row.icon, row.label, null, "Stays in library", false, true, focusId, bounds, requester, onFocus, onActivate, compact = true)
                    }
                }
            }
        }
        val right: @Composable () -> Unit = {
            XyEnterCol(4, reduce, settled) {
                Column {
                    if (sizeOptions != null) {
                        XySection(sizeLabel, pulse == "style")
                        val names = listOf("Small", "Medium", "Large")
                        XyTextSegments(
                            ids = sizeOptions.indices.map { "size-$it" },
                            labels = sizeOptions.mapIndexed { i, s -> "$s  ${names.getOrElse(i) { s }}" },
                            selected = savedSize,
                            focusId = focusId,
                            bounds = bounds,
                            requester = requester,
                            onFocus = onFocus,
                            onActivate = onActivate,
                        )
                        Spacer(Modifier.height(canvasPx(28f)))
                    }
                    XySection("Pin style", pulse == "style", value = shownLook.label)
                    XyPinStyleGrid(shownLook, look, coverPath, heroPath, logoPath, focusId, bounds, requester, onFocus, onActivate)
                    if (artworkRows.isNotEmpty()) {
                        Spacer(Modifier.height(canvasPx(28f)))
                        XySection("Artwork", pulse == "style")
                        artworkRows.forEach { row ->
                            XyFlatRow(rowId(row), row.icon, row.label, null, row.sublabel, false, false, focusId, bounds, requester, onFocus, onActivate, compact = true, reset = true)
                        }
                    }
                }
            }
        }
        if (twoCol) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(canvasPx(64f))) {
                Box(Modifier.weight(1f)) { left() }
                Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = canvasPx(8f)).background(XyLine))
                Box(Modifier.weight(1f)) { right() }
            }
        } else {
            Column { left(); Spacer(Modifier.height(canvasPx(24f))); right() }
        }
    }
}

private fun onMoveVisible(current: Int?, pages: List<HomePage>) = current != null && pages.size > 1

@Composable
internal fun XyHomeBody(
    twoCol: Boolean,
    addRows: List<CtxRow>,
    fallbackRows: List<CtxRow>,
    wallpaperLabel: String?,
    transparency: Int,
    layout: HomeLayoutMode,
    shownLayout: HomeLayoutMode,
    pages: List<HomePage>,
    currentPage: Int,
    tileCounts: List<Int>,
    deleteArmed: Boolean,
    focusId: String,
    bounds: MutableMap<String, Rect>,
    requester: (String) -> FocusRequester,
    onFocus: (String) -> Unit,
    onActivate: (String) -> Unit,
    pulse: String?,
    reduce: Boolean,
    settled: Boolean,
) {
    val accent = LocalAccentColor.current
    val left: @Composable () -> Unit = {
        XyEnterCol(2, reduce, settled) {
            Column(Modifier.padding(top = canvasPx(24f))) {
                XySection("Add", pulse == "add")
                XyPrimaryButton(
                    id = "addwidget",
                    label = "Add widget",
                    icon = CcIcons.Plus,
                    focused = focusId == "addwidget",
                    modifier = Modifier.width(canvasPx(300f)),
                    requester = requester("addwidget"),
                    bounds = bounds,
                    onFocus = onFocus,
                    onActivate = onActivate,
                )
                Spacer(Modifier.height(canvasPx(16f)))
                addRows.forEach { row ->
                    XyFlatRow(rowId(row), row.icon, row.label, row.sublabel, null, true, false, focusId, bounds, requester, onFocus, onActivate, tall = true)
                }
                XyFlatRow("edit", CcIcons.Pencil, "Edit tiles", "Move, resize and remove tiles", null, true, false, focusId, bounds, requester, onFocus, onActivate, tall = true)
                fallbackRows.forEach { row ->
                    XyFlatRow(rowId(row), row.icon, row.label, row.sublabel, row.monoValue, row.chevron, row.danger, focusId, bounds, requester, onFocus, onActivate)
                }
                Spacer(Modifier.height(canvasPx(40f)))
                XySection("Look", pulse == "look")
                XyFlatRow("wallpaper", CcIcons.ImageIcon, "Wallpaper", "Behind the whole launcher", wallpaperLabel, true, false, focusId, bounds, requester, onFocus, onActivate, tall = true)
                Spacer(Modifier.height(canvasPx(22f)))
                XySection("Tile transparency", pulse == "look", value = listOf("Solid", "Glass", "Clear")[transparency])
                XyTextSegments(
                    ids = listOf("tr-0", "tr-1", "tr-2"),
                    labels = listOf("Solid", "Glass", "Clear"),
                    selected = transparency,
                    focusId = focusId,
                    bounds = bounds,
                    requester = requester,
                    onFocus = onFocus,
                    onActivate = onActivate,
                )
            }
        }
    }
    val right: @Composable () -> Unit = {
        XyEnterCol(3, reduce, settled) {
            Column(Modifier.padding(top = canvasPx(24f))) {
                XySection("Layout", pulse == "layout", value = listOf("Down", "Right", "Pages")[layout.ordinal])
                XyTextSegments(
                    ids = listOf("layout-0", "layout-1", "layout-2"),
                    labels = listOf("Down", "Right", "Pages"),
                    selected = layout.ordinal,
                    focusId = focusId,
                    bounds = bounds,
                    requester = requester,
                    onFocus = onFocus,
                    onActivate = onActivate,
                )
                Spacer(Modifier.height(canvasPx(12f)))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(canvasPx(14f))) {
                    HomeLayoutMode.entries.forEachIndexed { index, mode ->
                        val on = shownLayout == mode
                        Column(Modifier.weight(1f).padding(canvasPx(10f))) {
                            XyLayoutDiagram(mode, on)
                            Spacer(Modifier.height(canvasPx(7f)))
                            Text(
                                listOf("One long home", "Columns run sideways", "Separate pages")[index],
                                style = sans(canvasSp(14f), 500, if (on) accent else XyMuted),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(canvasPx(32f)))
                XySection("Pages", pulse == "pages", value = "${currentPage + 1} / ${pages.size}")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(canvasPx(14f))) {
                    pages.forEachIndexed { index, page ->
                        val on = index == currentPage
                        val tiles = tileCounts.getOrElse(index) { 0 }
                        Row(
                            Modifier
                                .weight(1f)
                                .xyFocusable("page-$index", focusId, bounds, requester, onFocus, onActivate)
                                .padding(canvasPx(10f)),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(canvasPx(16f)),
                        ) {
                            XyMiniGrid(tiles)
                            Column {
                                Text(page.name, style = riftTitle(canvasSp(21f), 600, if (on) accent else XyText))
                                Text(
                                    if (on) "CURRENT · $tiles TILES" else "$tiles TILES",
                                    style = mono(canvasSp(12f), 500, if (on) accent else XyMuted, 0.04f),
                                )
                            }
                        }
                    }
                }
                XyFlatRow("overview", CcIcons.Layers, "Pages overview", null, null, true, false, focusId, bounds, requester, onFocus, onActivate)
                Spacer(Modifier.height(canvasPx(28f)))
                XySection("Add page", pulse == "pages")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(canvasPx(12f))) {
                    listOf("Achievements" to CcIcons.Trophy, "Widgets" to CcIcons.GridIcon, "Blank" to CcIcons.Plus).forEachIndexed { index, pair ->
                        Column(
                            Modifier
                                .weight(1f)
                                .height(canvasPx(88f))
                                .xyFocusable("new-$index", focusId, bounds, requester, onFocus, onActivate)
                                .padding(canvasPx(12f)),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(pair.second, null, tint = if (focusId == "new-$index") accent else XyMuted, modifier = Modifier.size(canvasPx(23f)))
                            Spacer(Modifier.height(canvasPx(10f)))
                            Text(pair.first, style = riftTitle(canvasSp(20f), 500, XyText))
                        }
                    }
                }
                Spacer(Modifier.height(canvasPx(12f)))
                val canDelete = currentPage > 0 && pages.size > 1
                XyFlatRow(
                    "delete",
                    if (canDelete) CcIcons.Trash else CcIcons.Lock,
                    when {
                        !canDelete -> "Page 1 cannot be deleted"
                        deleteArmed -> "Confirm delete ${pages.getOrNull(currentPage)?.name ?: "page"}"
                        else -> "Delete this page"
                    },
                    when {
                        !canDelete -> null
                        deleteArmed -> "Press again to delete this page and its ${tileCounts.getOrElse(currentPage) { 0 }} tiles"
                        else -> "Two presses are required"
                    },
                    null, false, canDelete, focusId, bounds, requester, onFocus, onActivate, compact = true,
                )
            }
        }
    }
    if (twoCol) {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(0.45f)) { left() }
            Spacer(Modifier.width(canvasPx(32f)))
            Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = canvasPx(8f)).background(XyLine))
            Spacer(Modifier.width(canvasPx(32f)))
            Box(Modifier.weight(0.55f)) { right() }
        }
    } else {
        Column { left(); right() }
    }
}

@Composable
private fun XyEnterCol(index: Int, reduce: Boolean, settled: Boolean, content: @Composable () -> Unit) {
    content()
}

@Composable
internal fun XySection(title: String, pulse: Boolean, value: String? = null) {
    val accent = LocalAccentColor.current
    Row(
        Modifier.fillMaxWidth().height(canvasPx(32f)).padding(horizontal = canvasPx(16f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title.uppercase(), style = mono(canvasSp(14f), 500, if (pulse) accent else XyMuted, 0.12f))
        if (!value.isNullOrBlank()) Text(value.uppercase(), style = mono(canvasSp(14f), 500, accent, 0.06f))
    }
    Spacer(Modifier.height(canvasPx(6f)))
}

@Composable
internal fun XyPrimaryButton(
    id: String,
    label: String,
    icon: ImageVector,
    focused: Boolean,
    modifier: Modifier,
    requester: FocusRequester,
    bounds: MutableMap<String, Rect>,
    onFocus: (String) -> Unit,
    onActivate: (String) -> Unit,
) {
    val accent = LocalAccentColor.current
    Row(
        modifier
            .height(canvasPx(64f))
            .then(if (focused) Modifier.border(canvasPx(2f), XyText, RoundedCornerShape(canvasPx(6f))).padding(canvasPx(4f)) else Modifier)
            .clip(RoundedCornerShape(canvasPx(6f)))
            .background(accent)
            .xyFocusable(id, if (focused) id else "", bounds, { requester }, onFocus, onActivate, primary = true)
            .padding(horizontal = canvasPx(22f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(canvasPx(12f)),
    ) {
        Icon(icon, null, tint = accent.readableOn(), modifier = Modifier.size(canvasPx(23f)))
        Text(label, style = riftTitle(canvasSp(23f), 600, accent.readableOn()))
        if (id == "open") {
            Spacer(Modifier.weight(1f))
            Text("A", style = mono(canvasSp(14f), 600, accent.readableOn().copy(alpha = 0.75f)))
        }
    }
}

@Composable
private fun XyActionButton(
    id: String,
    label: String,
    icon: ImageVector,
    focused: Boolean,
    modifier: Modifier,
    requester: FocusRequester,
    bounds: MutableMap<String, Rect>,
    onFocus: (String) -> Unit,
    onActivate: (String) -> Unit,
    accentIcon: Boolean = false,
) {
    val accent = LocalAccentColor.current
    Row(
        modifier
            .height(canvasPx(64f))
            .xyFocusable(id, focusId = if (focused) id else "", bounds, { requester }, onFocus, onActivate)
            .padding(horizontal = canvasPx(18f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        val pop = rememberXyTogglePop(accentIcon)
        Icon(
            icon, null,
            tint = if (focused || accentIcon) accent else XyMuted,
            modifier = Modifier.size(canvasPx(23f)).graphicsLayer { scaleX = pop; scaleY = pop },
        )
        Spacer(Modifier.width(canvasPx(12f)))
        Text(label, style = riftTitle(canvasSp(21f), 500, XyText))
    }
}

@Composable
internal fun XyFlatRow(
    id: String,
    icon: ImageVector,
    label: String,
    sublabel: String?,
    value: String?,
    chevron: Boolean,
    danger: Boolean,
    focusId: String,
    bounds: MutableMap<String, Rect>,
    requester: (String) -> FocusRequester,
    onFocus: (String) -> Unit,
    onActivate: (String) -> Unit,
    tall: Boolean = false,
    compact: Boolean = false,
    reset: Boolean = false,
) {
    val accent = LocalAccentColor.current
    val focused = focusId == id
    val h = when {
        reset -> 49f
        compact -> 60f
        tall -> 78f
        else -> 70f
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(canvasPx(h))
            .drawBehind { drawLine(XyLine, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
            .xyFocusable(id, focusId, bounds, requester, onFocus, onActivate)
            .padding(horizontal = canvasPx(16f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(canvasPx(16f)),
    ) {
        val pop = rememberXyTogglePop(if (label == "Mark as beaten") value else null, enabled = label == "Mark as beaten")
        Icon(
            icon, null,
            tint = if (focused || danger) accent else XyMuted,
            modifier = Modifier.size(canvasPx(24f)).graphicsLayer { scaleX = pop; scaleY = pop },
        )
        Column(Modifier.weight(1f)) {
            Text(label, style = sans(canvasSp(if (reset) 18f else 20f), if (reset) 500 else 600, if (danger) accent else XyText))
            if (!sublabel.isNullOrBlank() && !reset && !compact) {
                Text(sublabel, style = sans(canvasSp(15f), 500, XyMuted), maxLines = 2)
            }
        }
        if (!value.isNullOrBlank()) {
            Text(value, style = sans(canvasSp(if (reset) 15f else 18f), 500, if (reset) XyMuted else accent))
        }
        if (chevron) Icon(CcIcons.ChevRight, null, tint = Color(0xFF777582), modifier = Modifier.size(canvasPx(18f)))
    }
}

@Composable
internal fun XyTextSegments(
    ids: List<String>,
    labels: List<String>,
    selected: Int,
    focusId: String,
    bounds: MutableMap<String, Rect>,
    requester: (String) -> FocusRequester,
    onFocus: (String) -> Unit,
    onActivate: (String) -> Unit,
) {
    val accent = LocalAccentColor.current
    var selectedRect by remember { mutableStateOf<Rect?>(null) }
    Box(
        Modifier
            .fillMaxWidth()
            .drawBehind { drawLine(XyLine, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
            .padding(horizontal = canvasPx(16f)),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(canvasPx(32f))) {
            labels.forEachIndexed { index, label ->
                val id = ids[index]
                val on = index == selected
                Text(
                    label,
                    style = riftTitle(canvasSp(23f), 500, if (on) accent else XyMuted),
                    modifier = Modifier
                        .height(canvasPx(57f))
                        .xyFocusable(id, focusId, bounds, requester, onFocus, onActivate)
                        .onGloballyPositioned { if (on) selectedRect = it.boundsInRoot() }
                        .padding(top = canvasPx(14f)),
                )
            }
        }
        selectedRect?.let { rect ->
            val parent = remember { mutableStateOf(Offset.Zero) }
            Box(
                Modifier
                    .onGloballyPositioned { parent.value = it.boundsInRoot().topLeft }
                    .align(Alignment.BottomStart)
                    .offset { IntOffset((rect.left - parent.value.x).roundToInt(), 0) }
                    .width(with(androidx.compose.ui.platform.LocalDensity.current) { rect.width.toDp() })
                    .height(canvasPx(3f))
                    .background(accent),
            )
        }
    }
}

@Composable
internal fun XyPinStyleGrid(
    shown: GameHomeLook,
    saved: GameHomeLook,
    coverPath: String?,
    heroPath: String?,
    logoPath: String?,
    focusId: String,
    bounds: MutableMap<String, Rect>,
    requester: (String) -> FocusRequester,
    onFocus: (String) -> Unit,
    onActivate: (String) -> Unit,
) {
    val accent = LocalAccentColor.current
    val context = LocalContext.current
    val looks = GameHomeLook.entries
    Column(verticalArrangement = Arrangement.spacedBy(canvasPx(8f))) {
        looks.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(canvasPx(16f))) {
                row.forEach { look ->
                    val id = "style-${look.ordinal}"
                    val selected = look == saved
                    val artPath = when (look) {
                        GameHomeLook.COVER -> coverPath
                        else -> heroPath ?: coverPath
                    }
                    val art = rememberArtworkBitmap(context, artPath, 240)
                    val logo = rememberArtworkBitmap(context, if (look == GameHomeLook.LOGO || look == GameHomeLook.AUTO) logoPath else null, 240)
                    Row(
                        Modifier
                            .weight(1f)
                            .height(canvasPx(103f))
                            .xyFocusable(id, focusId, bounds, requester, onFocus, onActivate)
                            .padding(horizontal = canvasPx(10f), vertical = canvasPx(9f)),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(canvasPx(13f)),
                    ) {
                        Box(
                            Modifier.size(canvasPx(80f)).clip(RoundedCornerShape(canvasPx(6f))).background(Color(0xFF292630)),
                        ) {
                            XyPinFace(look, 80f, 80f, art, art, logo, "Midnight Club")
                        }
                        Column(Modifier.weight(1f)) {
                            Text(look.label, style = riftTitle(canvasSp(21f), 600, if (selected) accent else XyText))
                            Text(
                                when (look) {
                                    GameHomeLook.AUTO -> "Adapts to tile size"
                                    GameHomeLook.COVER -> "Cover art fills the pin"
                                    GameHomeLook.HERO -> "Wide key art"
                                    GameHomeLook.LOGO -> "Logo over hero art"
                                },
                                style = sans(canvasSp(14f), 500, XyMuted),
                            )
                            if (selected) {
                                Spacer(Modifier.height(canvasPx(6f)))
                                Box(Modifier.fillMaxWidth().height(canvasPx(3f)).background(accent))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun XyPinFace(
    look: GameHomeLook,
    widthDp: Float,
    heightDp: Float,
    cover: ImageBitmap?,
    hero: ImageBitmap?,
    logo: ImageBitmap?,
    title: String,
) {
    val face = look.resolvedFace(widthDp, heightDp)
    val art = when (face) {
        HomeArtFace.BOX, HomeArtFace.ICON -> cover ?: hero
        HomeArtFace.HERO, HomeArtFace.HERO_LOGO -> hero ?: cover
    }
    Box(Modifier.fillMaxSize()) {
        if (art != null) {
            Image(art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Box(Modifier.fillMaxSize().background(Color(0xFF1B1921)), contentAlignment = Alignment.Center) {
                Text(title, style = riftTitle(canvasSp(16f), 600, XyText), maxLines = 3)
            }
        }
        val showLogo = (face == HomeArtFace.HERO_LOGO || look == GameHomeLook.LOGO) && logo != null
        if (showLogo) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
            Image(logo!!, null, Modifier.fillMaxSize().padding(canvasPx(10f)), contentScale = ContentScale.Fit)
        } else if (face != HomeArtFace.ICON && look != GameHomeLook.LOGO) {
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                    .padding(canvasPx(8f)),
            ) {
                Text(title, style = sans(canvasSp(14f), 600, XyText), maxLines = 2)
            }
        }
    }
}

@Composable
private fun rememberXyTogglePop(trigger: Any?, enabled: Boolean = true): Float {
    val pop = remember { Animatable(1f) }
    var primed by remember { mutableStateOf(false) }
    val reducePop = LocalReduceEffects.current
    LaunchedEffect(trigger) {
        if (!primed) {
            primed = true
            return@LaunchedEffect
        }
        if (!enabled || reducePop) return@LaunchedEffect
        pop.snapTo(1f)
        pop.animateTo(
            1f,
            keyframes {
                durationMillis = 380
                1f at 0
                1.3f at 152 using XyEase
                1f at 380 using XyEase
            },
        )
    }
    return pop.value
}

@Composable
private fun Modifier.xyFocusChrome(focused: Boolean): Modifier {
    val accent = LocalAccentColor.current
    val bar = canvasPx(3f)
    return if (!focused) this else this.drawBehind {
        drawRect(
            Brush.horizontalGradient(listOf(accent.copy(alpha = 0.17f), accent.copy(alpha = 0.03f))),
        )
        drawRect(accent, size = androidx.compose.ui.geometry.Size(bar.toPx(), size.height))
    }
}

@Composable
internal fun XyScaledHomeGrid(content: @Composable () -> Unit) {
    val config = LocalConfiguration.current
    val density = LocalDensity.current
    val screenW = with(density) { config.screenWidthDp.dp.roundToPx() }.coerceAtLeast(1)
    val screenH = with(density) { config.screenHeightDp.dp.roundToPx() }.coerceAtLeast(1)
    Layout(
        content = {
            Box(Modifier.requiredSize(config.screenWidthDp.dp, config.screenHeightDp.dp)) { content() }
        },
        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(canvasPx(12f))),
    ) { measurables, constraints ->
        val placeable = measurables.first().measure(Constraints.fixed(screenW, screenH))
        val scale = min(
            constraints.maxWidth / screenW.toFloat(),
            constraints.maxHeight / screenH.toFloat(),
        ).coerceAtLeast(0.05f)
        val dx = ((constraints.maxWidth - screenW * scale) / 2f).roundToInt()
        val dy = ((constraints.maxHeight - screenH * scale) / 2f).roundToInt()
        layout(constraints.maxWidth, constraints.maxHeight) {
            placeable.placeWithLayer(dx, dy) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0f)
            }
        }
    }
}

@Composable
internal fun XyWidgetBody(
    twoCol: Boolean,
    contextualRows: List<CtxRow>,
    arrangeRows: List<CtxRow>,
    fallbackRows: List<CtxRow>,
    sizeLabel: String,
    sizeOptions: List<String>?,
    savedSize: Int,
    pages: List<HomePage>,
    moveToPageCurrent: Int?,
    focusId: String,
    bounds: MutableMap<String, Rect>,
    requester: (String) -> FocusRequester,
    onFocus: (String) -> Unit,
    onActivate: (String) -> Unit,
) {
    val left: @Composable () -> Unit = {
        Column(Modifier.padding(top = canvasPx(24f))) {
            if (sizeOptions != null) {
                XySection(sizeLabel, false)
                val names = listOf("Small", "Medium", "Large")
                XyTextSegments(
                    ids = sizeOptions.indices.map { "size-$it" },
                    labels = sizeOptions.mapIndexed { i, s -> "$s  ${names.getOrElse(i) { s }}" },
                    selected = savedSize,
                    focusId = focusId,
                    bounds = bounds,
                    requester = requester,
                    onFocus = onFocus,
                    onActivate = onActivate,
                )
                Spacer(Modifier.height(canvasPx(28f)))
            }
            XySection("Options", false)
            contextualRows.forEach { row ->
                XyFlatRow(rowId(row), row.icon, row.label, row.sublabel, row.monoValue, row.chevron, row.danger, focusId, bounds, requester, onFocus, onActivate, tall = true)
            }
            fallbackRows.forEach { row ->
                XyFlatRow(rowId(row), row.icon, row.label, row.sublabel, row.monoValue, row.chevron, row.danger, focusId, bounds, requester, onFocus, onActivate)
            }
        }
    }
    val right: @Composable () -> Unit = {
        Column(Modifier.padding(top = canvasPx(24f))) {
            XySection("Arrange", false)
            arrangeRows.filter { !it.danger }.forEach { row ->
                XyFlatRow(rowId(row), row.icon, row.label, row.sublabel, row.monoValue, row.chevron, false, focusId, bounds, requester, onFocus, onActivate, compact = true)
            }
            if (moveToPageCurrent != null && pages.size > 1) {
                Spacer(Modifier.height(canvasPx(18f)))
                XySection("Move to page", false, value = pages.getOrNull(moveToPageCurrent)?.name)
                XyTextSegments(
                    ids = pages.indices.map { "move-$it" },
                    labels = pages.map { it.name },
                    selected = moveToPageCurrent,
                    focusId = focusId,
                    bounds = bounds,
                    requester = requester,
                    onFocus = onFocus,
                    onActivate = onActivate,
                )
            }
            arrangeRows.filter { it.danger }.forEach { row ->
                Spacer(Modifier.height(canvasPx(8f)))
                XyFlatRow(rowId(row), row.icon, row.label, row.sublabel, null, false, true, focusId, bounds, requester, onFocus, onActivate, compact = true)
            }
        }
    }
    if (twoCol) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(canvasPx(64f))) {
            Box(Modifier.weight(1f)) { left() }
            Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = canvasPx(8f)).background(XyLine))
            Box(Modifier.weight(1f)) { right() }
        }
    } else {
        Column { left(); right() }
    }
}

@Composable
private fun Modifier.xyFocusable(
    id: String,
    focusId: String,
    bounds: MutableMap<String, Rect>,
    requester: (String) -> FocusRequester,
    onFocus: (String) -> Unit,
    onActivate: (String) -> Unit,
    primary: Boolean = false,
): Modifier = this
    .focusRequester(requester(id))
    .onFocusChanged { if (it.isFocused) onFocus(id) }
    .onGloballyPositioned { bounds[id] = it.boundsInRoot() }
    .foundationClickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onActivate(id) }
    .focusable()
    .then(
        if (!primary && focusId == id && !LocalXyFocusOverlayReady.current) {
            Modifier.xyFocusChrome(true)
        } else {
            Modifier
        },
    )

@Composable
private fun XyLayoutDiagram(mode: HomeLayoutMode, selected: Boolean) {
    val accent = LocalAccentColor.current
    val color = if (selected) accent else XyMuted
    Canvas(Modifier.fillMaxWidth().height(canvasPx(62f))) {
        fun r(x: Float, y: Float, w: Float, h: Float, o: Float) {
            drawRoundRect(color.copy(alpha = o), Offset(x / 140f * size.width, y / 62f * size.height), androidx.compose.ui.geometry.Size(w / 140f * size.width, h / 62f * size.height), androidx.compose.ui.geometry.CornerRadius(4f, 4f))
        }
        when (mode) {
            HomeLayoutMode.SCROLL_DOWN -> {
                r(0f, 2f, 120f, 20f, .9f); r(0f, 27f, 37f, 18f, .5f); r(42f, 27f, 37f, 18f, .5f); r(84f, 27f, 36f, 18f, .5f)
            }
            HomeLayoutMode.SCROLL_RIGHT -> {
                r(0f, 2f, 52f, 58f, .9f); r(57f, 2f, 28f, 27f, .5f); r(57f, 33f, 28f, 27f, .5f); r(90f, 2f, 28f, 27f, .5f)
            }
            HomeLayoutMode.PAGES -> {
                r(0f, 2f, 86f, 58f, .4f); r(5f, 7f, 76f, 23f, .8f); r(5f, 34f, 23f, 21f, .8f); r(32f, 34f, 23f, 21f, .8f); r(59f, 34f, 22f, 21f, .8f)
            }
        }
    }
}

@Composable
private fun XyMiniGrid(tiles: Int) {
    val accent = LocalAccentColor.current
    val filled = tiles.coerceIn(0, 7)
    Column(verticalArrangement = Arrangement.spacedBy(canvasPx(4f))) {
        Box(Modifier.size(canvasPx(56f), canvasPx(12f)).background(if (filled > 0) accent else Color.White.copy(alpha = 0.2f), RoundedCornerShape(canvasPx(2f))))
        repeat(2) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(canvasPx(4f))) {
                repeat(3) { col ->
                    val idx = 1 + row * 3 + col
                    Box(Modifier.size(canvasPx(16f), canvasPx(12f)).background(if (idx < filled) Color.White.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.08f), RoundedCornerShape(canvasPx(2f))))
                }
            }
        }
    }
}

@Composable
internal fun XyLivePreview(
    homeMode: Boolean,
    wallBmp: ImageBitmap?,
    homeBackground: HomeBackground?,
    coverBmp: ImageBitmap?,
    heroBmp: ImageBitmap?,
    logoBmp: ImageBitmap?,
    jumpBmp: ImageBitmap?,
    jumpTitle: String,
    neighbors: List<Pair<String, ImageBitmap?>>,
    title: String,
    sizeIndex: Int,
    look: GameHomeLook,
    transparency: Int,
    layout: HomeLayoutMode,
    page: Int,
    pageCount: Int,
    pageName: String,
    pageTiles: Int,
    previewing: Boolean,
    resetFocus: String?,
    addKind: HomePageKind?,
    hidden: Boolean,
    focusId: String,
    pages: List<HomePage>,
    homeGridPreview: (@Composable (Int, HomeLayoutMode, Int) -> Unit)? = null,
) {
    val accent = LocalAccentColor.current
    val hideCover = resetFocus == "reset-cover" || resetFocus?.contains("box") == true || resetFocus?.contains("icon") == true
    val hideHero = resetFocus == "reset-hero" || resetFocus?.contains("hero") == true
    val hideLogo = resetFocus == "reset-logo" || resetFocus?.contains("logo") == true
    Box(Modifier.fillMaxSize().background(Color(0xFF121116))) {
        if (wallBmp != null) {
            Image(wallBmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else if (homeBackground != null) {
            HomeBackgroundLayer(homeBackground, Modifier.fillMaxSize(), readabilityVeil = false)
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(Color(0xFF121116).copy(alpha = 0.68f), Color(0xFF121116).copy(alpha = 0.30f), Color(0xFF121116).copy(alpha = 0.32f), Color(0xFF121116).copy(alpha = 0.92f)),
                ),
            ),
        )
        Row(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(start = canvasPx(52f), end = canvasPx(52f), top = canvasPx(48f)),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(if (previewing) "LIVE PREVIEW" else "ON YOUR HOME", style = mono(canvasSp(14f), 500, if (previewing) accent else XyMuted, 0.12f))
            Text(if (homeMode) "PAGE ${page + 1} OF $pageCount" else "PAGE ${page + 1}", style = mono(canvasSp(14f), 500, XyMuted, 0.12f))
        }
        if (!homeMode) {
            val dim = canvasPx(listOf(220f, 330f, 440f)[sizeIndex.coerceIn(0, 2)])
            val tileAlpha by animateFloatAsState(if (hidden) 0.22f else 1f, tween(220), label = "pinA")
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(dim)
                    .graphicsLayer { alpha = tileAlpha }
                    .clip(RoundedCornerShape(canvasPx(14f)))
                    .border(canvasPx(3f), accent, RoundedCornerShape(canvasPx(14f))),
            ) {
                XyPinFace(look, dim.value, dim.value, if (hideCover) null else coverBmp, if (hideHero) null else heroBmp, if (hideLogo) null else logoBmp, title)
            }
        } else if (addKind != null || page != 0) {
            Column(
                Modifier.align(Alignment.Center).padding(canvasPx(52f)),
                verticalArrangement = Arrangement.spacedBy(canvasPx(20f)),
            ) {
                Icon(
                    when (addKind ?: pages.getOrNull(page)?.kind) {
                        HomePageKind.ACHIEVEMENTS -> CcIcons.Trophy
                        HomePageKind.WIDGETS -> CcIcons.GridIcon
                        else -> CcIcons.Layers
                    },
                    null, tint = accent, modifier = Modifier.size(canvasPx(64f)),
                )
                Text(addKind?.name?.lowercase()?.replaceFirstChar { it.titlecase() } ?: pageName, style = riftTitle(canvasSp(42f), 600, XyText))
                Text(
                    when (addKind) {
                        HomePageKind.ACHIEVEMENTS -> "A new page for your achievements."
                        HomePageKind.WIDGETS -> "A new page for your widgets."
                        HomePageKind.BLANK -> "A new, empty page you can arrange yourself."
                        else -> if (pageTiles == 0) "This page is blank. Add a widget, app, game or picture." else "$pageTiles tiles"
                    },
                    style = sans(canvasSp(20f), 500, Color(0xFFEEEEEE)),
                )
            }
        } else if (homeGridPreview != null) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .padding(start = canvasPx(16f), end = canvasPx(16f), top = canvasPx(84f), bottom = canvasPx(168f))
                    .fillMaxSize()
                    .clip(RoundedCornerShape(canvasPx(12f)))
                    .focusProperties { canFocus = false },
            ) {
                XyScaledHomeGrid {
                    homeGridPreview(transparency, layout, page)
                }
            }
            Text(
                listOf("↓  SCROLL DOWN FOR MORE", "→  SCROLL RIGHT FOR MORE", "PAGES     ${page + 1} / $pageCount")[layout.ordinal],
                style = mono(canvasSp(13f), 500, Color(0xFFE4E1E8), 0.08f),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = canvasPx(190f)),
            )
        } else {
            val tileBg = when (transparency) {
                0 -> Color(0xFF1B1920)
                2 -> Color(0xFF1B1920).copy(alpha = 0.18f)
                else -> Color(0xFF1B1920).copy(alpha = 0.65f)
            }
            Column(
                Modifier.align(Alignment.Center).padding(horizontal = canvasPx(52f)).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(canvasPx(14f)),
            ) {
                Box(Modifier.fillMaxWidth().height(canvasPx(if (layout == HomeLayoutMode.PAGES) 274f else 190f)).clip(RoundedCornerShape(canvasPx(10f))).background(tileBg)) {
                    if (jumpBmp != null) Image(jumpBmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color(0xF0121116), Color.Transparent))))
                    Column(Modifier.align(Alignment.CenterStart).padding(canvasPx(24f))) {
                        Text("JUMP BACK IN", style = mono(canvasSp(12f), 500, Color(0xFFDDDDDD), 0.10f))
                        Text(jumpTitle, style = riftTitle(canvasSp(32f), 600, XyText), maxLines = 2)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(canvasPx(12f))) {
                    Box(Modifier.weight(1f).height(canvasPx(180f)).clip(RoundedCornerShape(canvasPx(10f))).background(tileBg)) {
                        XyPinFace(look, 180f, 180f, coverBmp, heroBmp, logoBmp, title)
                    }
                    neighbors.take(2).forEach { (name, bmp) ->
                        Box(Modifier.weight(1f).height(canvasPx(180f)).clip(RoundedCornerShape(canvasPx(10f))).background(tileBg)) {
                            if (bmp != null) Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            Text(name, style = sans(canvasSp(16f), 600, XyText), modifier = Modifier.align(Alignment.BottomStart).padding(canvasPx(12f)))
                        }
                    }
                }
            }
            Text(
                listOf("↓  SCROLL DOWN FOR MORE", "→  SCROLL RIGHT FOR MORE", "PAGES     ${page + 1} / $pageCount")[layout.ordinal],
                style = mono(canvasSp(13f), 500, Color(0xFFE4E1E8), 0.08f),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = canvasPx(190f)),
            )
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = canvasPx(52f), end = canvasPx(52f), bottom = canvasPx(48f))
                .drawBehind { drawLine(Color.White.copy(alpha = 0.18f), Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
                .padding(top = canvasPx(24f)),
        ) {
            val caption = if (!homeMode) {
                val sizeName = listOf("S", "M", "L")[sizeIndex.coerceIn(0, 2)]
                val extra = if (look == GameHomeLook.AUTO) " · " + when (look.resolvedFace(listOf(220f, 330f, 440f)[sizeIndex.coerceIn(0, 2)], listOf(220f, 330f, 440f)[sizeIndex.coerceIn(0, 2)])) {
                    HomeArtFace.ICON, HomeArtFace.BOX -> "Box art"
                    HomeArtFace.HERO -> "Hero"
                    HomeArtFace.HERO_LOGO -> look.label
                } else ""
                "$sizeName · ${look.label}$extra"
            } else {
                "${listOf("Solid", "Glass", "Clear")[transparency]} tiles · ${listOf("Down", "Right", "Pages")[layout.ordinal]}"
            }
            Text(caption, style = riftTitle(canvasSp(32f), 600, XyText))
            Spacer(Modifier.height(canvasPx(10f)))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(canvasPx(10f))) {
                Box(Modifier.size(canvasPx(7f)).background(accent, androidx.compose.foundation.shape.CircleShape))
                Text(
                    when {
                        resetFocus != null -> "Preview, press A to reset this artwork"
                        addKind != null -> "Previewing a new page, press A to add"
                        previewing && focusId.startsWith("page-") -> "Previewing, press A to open page"
                        previewing -> "Previewing, press A to apply"
                        hidden -> "Hidden from Home, still in your library"
                        else -> "On your Home, saved"
                    },
                    style = sans(canvasSp(18f), 500, Color(0xFFD0CED6)),
                )
            }
        }
    }
}
