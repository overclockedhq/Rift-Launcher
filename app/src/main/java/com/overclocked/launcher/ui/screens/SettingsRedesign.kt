package com.overclocked.launcher.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overclocked.launcher.controlcenter.RiftBodyFont
import com.overclocked.launcher.controlcenter.RiftMonoFont
import com.overclocked.launcher.controlcenter.RiftTitleFont
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.focusOutline
import kotlin.math.min

internal val SettingsEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
internal val SettingsOk = Color(0xFF57C785)
internal val SettingsWarn = Color(0xFFE8C15A)
internal val SettingsText = Color(0xFFF2F0F5)
internal val SettingsSec = Color(0xFFC9C6D2)
internal val SettingsMuted = Color(0xFF9A98A6)
internal val SettingsLine = Color.White.copy(alpha = 0.08f)

internal data class SettingsMetrics(
    val scale: Float,
    val fontScale: Float,
    val density: Float,
) {
    fun px(value: Float): Dp = (value * scale / density).dp
    fun sp(value: Float) = (value * scale / density / fontScale).sp
}

internal val LocalSettingsMetrics = compositionLocalOf {
    SettingsMetrics(scale = 1f, fontScale = 1f, density = 1f)
}
internal val LocalSettingsReduceMotion = compositionLocalOf { false }

@Composable
internal fun rememberSettingsMetrics(maxWidth: Dp, maxHeight: Dp): SettingsMetrics {
    val density = LocalDensity.current
    val widthPx = with(density) { maxWidth.toPx() }
    val heightPx = with(density) { maxHeight.toPx() }
    val scale = min(widthPx / 1920f, heightPx / 1080f).coerceAtLeast(0.2f)
    return SettingsMetrics(scale = scale, fontScale = density.fontScale.coerceAtLeast(0.5f), density = density.density)
}

/** Small captions grow most; large headings stay put. */
private fun settingsTypeScale(size: Float, small: Boolean): Float = when {
    small || size <= 16.5f -> 1.30f
    size <= 26f -> 1.20f
    size <= 32f -> 1.08f
    else -> 1f
}

@Composable
internal fun settingsTitle(size: Float, weight: Int = 700, color: Color = SettingsText): TextStyle {
    val m = LocalSettingsMetrics.current
    val scaled = size * settingsTypeScale(size, small = false)
    return TextStyle(
        fontFamily = RiftTitleFont,
        fontSize = m.sp(scaled),
        fontWeight = FontWeight(weight),
        color = color,
        letterSpacing = m.sp(-0.2f),
        lineHeight = m.sp(scaled * 1.15f),
    )
}

@Composable
internal fun settingsBody(size: Float, weight: Int = 500, color: Color = SettingsText): TextStyle {
    val m = LocalSettingsMetrics.current
    val scaled = size * settingsTypeScale(size, small = false)
    return TextStyle(
        fontFamily = RiftBodyFont,
        fontSize = m.sp(scaled),
        fontWeight = FontWeight(weight),
        color = color,
        lineHeight = m.sp(scaled * 1.25f),
    )
}

@Composable
internal fun settingsMono(size: Float, weight: Int = 600, color: Color = SettingsMuted): TextStyle {
    val m = LocalSettingsMetrics.current
    val scaled = size * 1.30f
    return TextStyle(
        fontFamily = RiftMonoFont,
        fontSize = m.sp(scaled),
        fontWeight = FontWeight(weight),
        color = color,
        letterSpacing = m.sp(1.6f),
        lineHeight = m.sp(scaled * 1.2f),
    )
}

internal fun settingsCopy(text: String): String =
    text.replace(" \u2014 ", ", ").replace("\u2014", ", ").replace(" \u2013 ", ", ")

@Composable
internal fun SettingsRedesignHost(
    reduceEffects: Boolean,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val metrics = rememberSettingsMetrics(maxWidth, maxHeight)
        CompositionLocalProvider(
            LocalSettingsMetrics provides metrics,
            LocalSettingsReduceMotion provides reduceEffects,
        ) {
            content()
        }
    }
}

@Composable
internal fun SettingsRedesignRail(
    page: SettingsPage,
    searching: Boolean,
    versionName: String,
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    downloadsBadge: Int,
    tabFocusRequesters: MutableMap<String, FocusRequester>,
    onTabFocusLanded: (String) -> Unit,
    onSelect: (SettingsPage) -> Unit,
    bottomClearance: Dp,
) {
    val m = LocalSettingsMetrics.current
    val accent = LocalAccentColor.current
    val reduce = LocalSettingsReduceMotion.current
    var searchFocused by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    val containerFocus = remember { FocusRequester() }
    val fieldFocus = remember { FocusRequester() }
    val pages = SettingsPage.entries
    val density = LocalDensity.current
    var railTop by remember { mutableFloatStateOf(0f) }
    val titleCenters = remember { mutableStateMapOf<SettingsPage, Float>() }
    val barHeightPx = with(density) { m.px(34f).toPx() }
    val measuredCenter = titleCenters[page]
    val markTarget = if (measuredCenter != null && railTop > 0f) {
        with(density) { (measuredCenter - railTop - barHeightPx / 2f).toDp() }
    } else {
        m.px(22f + pages.indexOf(page).coerceAtLeast(0) * 80f + 23f)
    }
    val markY by animateDpAsState(
        targetValue = markTarget,
        animationSpec = tween(if (reduce) 0 else 300, easing = SettingsEase),
        label = "settingsCatMark",
    )
    Column(
        Modifier
            .width(m.px(330f))
            .fillMaxHeight()
            .padding(bottom = bottomClearance),
    ) {
        Text("Settings", style = settingsTitle(44f).copy(letterSpacing = m.sp(-1.2f), lineHeight = m.sp(44f)))
        Text(
            "Rift $versionName",
            style = settingsBody(16f, 500, SettingsMuted),
            modifier = Modifier.padding(top = m.px(10f)),
        )
        Row(
            Modifier
                .padding(top = m.px(26f))
                .fillMaxWidth()
                .height(m.px(52f))
                .drawBehind {
                    drawLine(
                        color = if (searchFocused || editing) accent else Color.White.copy(alpha = 0.16f),
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = m.px(1.5f).toPx(),
                    )
                }
                .padding(horizontal = m.px(4f)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(m.px(12f)),
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = SettingsMuted, modifier = Modifier.size(m.px(22f)))
            Box(Modifier.weight(1f)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .focusRequester(containerFocus)
                        .focusProperties { canFocus = !editing }
                        .onFocusChanged { searchFocused = it.isFocused }
                        .focusOutline()
                        .clickable { editing = true }
                        .padding(vertical = m.px(8f)),
                ) {
                    if (!editing) {
                        Text(
                            query.ifBlank { "Search every setting" },
                            style = settingsBody(18f, 500, if (query.isBlank()) SettingsMuted else SettingsText),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (editing) {
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = settingsBody(18f, 500, SettingsText),
                        cursorBrush = SolidColor(accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(fieldFocus)
                            .onFocusChanged {
                                searchFocused = it.isFocused
                                if (!it.isFocused) editing = false
                            },
                    )
                    LaunchedEffect(Unit) { runCatching { fieldFocus.requestFocus() } }
                }
            }
            if (query.isNotEmpty()) {
                Text(
                    "Clear",
                    style = settingsBody(14f, 700, accent),
                    modifier = Modifier.clickable {
                        onClear()
                        editing = false
                    },
                )
            }
        }
        Box(
            Modifier
                .padding(top = m.px(22f))
                .weight(1f)
                .onGloballyPositioned { railTop = it.boundsInRoot().top }
        ) {
            Box(
                Modifier
                    .offset(y = markY)
                    .width(m.px(3f))
                    .height(m.px(34f))
                    .clip(RoundedCornerShape(m.px(3f)))
                    .background(accent),
            )
            Column(Modifier.fillMaxSize()) {
                pages.forEach { tab ->
                    val selected = !searching && page == tab
                    val feature = tab == SettingsPage.DOWNLOADS
                    val titleColor by animateColorAsState(
                        if (selected || feature) SettingsText else SettingsSec,
                        tween(if (reduce) 0 else 180),
                        label = "catTitle",
                    )
                    val iconColor by animateColorAsState(
                        if (selected) accent else SettingsMuted,
                        tween(if (reduce) 0 else 180),
                        label = "catIcon",
                    )
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(m.px(14f)))
                            .focusRequester(tabFocusRequesters.getOrPut(tab.name) { FocusRequester() })
                            .onFocusChanged { if (it.isFocused) onTabFocusLanded(tab.name) }
                            .focusOutline()
                            .clickable { onSelect(tab) }
                            .padding(start = m.px(22f), end = m.px(18f)),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(m.px(16f)),
                    ) {
                        Icon(settingsPageIcon(tab), contentDescription = null, tint = iconColor, modifier = Modifier.size(m.px(24f)))
                        Column(Modifier.weight(1f)) {
                            Text(
                                settingsPageTitle(tab),
                                style = settingsTitle(if (feature) 20f else 21f, 600, titleColor),
                                maxLines = if (feature) 2 else 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.onGloballyPositioned { coords ->
                                    titleCenters[tab] = coords.boundsInRoot().top + coords.size.height / 2f
                                },
                            )
                            if (feature) {
                                Text(
                                    "EMULATORS & DRIVERS",
                                    style = settingsMono(12f, 600, accent),
                                    modifier = Modifier.padding(top = m.px(3f)),
                                    maxLines = 1,
                                )
                            }
                        }
                        if (tab == SettingsPage.DOWNLOADS && downloadsBadge > 0) {
                            Text(downloadsBadge.toString(), style = settingsMono(12f, 700, accent))
                        }
                    }
                }
            }
        }
    }
}

internal fun settingsPageIcon(page: SettingsPage): ImageVector = when (page) {
    SettingsPage.DOWNLOADS -> SettingsDownloadIcon
    SettingsPage.APPEARANCE -> SettingsPaletteIcon
    SettingsPage.THEMES -> SettingsBrushIcon
    SettingsPage.LIBRARY -> SettingsLibraryIcon
    SettingsPage.RADIO -> SettingsRadioIcon
    SettingsPage.OVERLAYS -> SettingsLayersIcon
    SettingsPage.ACCOUNTS -> SettingsPersonIcon
    SettingsPage.SYSTEM -> SettingsGearIcon
}

@Composable
internal fun SettingsRedesignHeader(
    title: String,
    subtitle: String,
    trailing: (@Composable () -> Unit)? = null,
) {
    val m = LocalSettingsMetrics.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = m.px(18f))
            .drawBehind {
                drawLine(
                    color = SettingsLine,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx(),
                )
            },
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f).padding(bottom = m.px(18f))) {
            Text(title, style = settingsTitle(40f).copy(letterSpacing = m.sp(-1f), lineHeight = m.sp(40f)))
            Text(
                settingsCopy(subtitle),
                style = settingsBody(17f, 500, SettingsMuted),
                modifier = Modifier.padding(top = m.px(10f)),
            )
        }
        if (trailing != null) {
            Box(Modifier.padding(bottom = m.px(18f), start = m.px(20f))) { trailing() }
        }
    }
}

@Composable
internal fun rememberSettingsLabelUnderline(
    labels: List<String>,
    selectedIndex: Int,
    style: TextStyle,
    padPx: Float,
    gapPx: Float,
    extras: List<Float> = List(labels.size) { 0f },
): Pair<Float, Float> {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val minW = with(density) { LocalSettingsMetrics.current.px(18f).toPx() }
    val labelWidths = labels.mapIndexed { index, label ->
        measurer.measure(text = label, style = style, maxLines = 1).size.width.toFloat() + extras.getOrElse(index) { 0f }
    }
    var cursor = 0f
    val offsets = labelWidths.map { width ->
        val left = cursor
        cursor += width + padPx * 2f + gapPx
        left
    }
    val underlineWidth = labelWidths.getOrElse(selectedIndex) { minW }.coerceAtLeast(minW)
    val underlineX = offsets.getOrElse(selectedIndex) { 0f } + padPx
    return underlineWidth to underlineX
}

@Composable
internal fun SettingsOpenSegmented(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    compact: Boolean = false,
) {
    val m = LocalSettingsMetrics.current
    val accent = LocalAccentColor.current
    val reduce = LocalSettingsReduceMotion.current
    val selectedIndex = options.indexOf(selected).coerceAtLeast(0)
    val density = LocalDensity.current
    val padPx = with(density) { m.px(if (compact) 8f else 14f).toPx() }
    val gapPx = with(density) { m.px(if (compact) 0f else 4f).toPx() }
    val measureStyle = settingsBody(if (compact) 16f else 17f, 600, SettingsText)
    val (targetWidth, targetX) = rememberSettingsLabelUnderline(
        labels = options,
        selectedIndex = selectedIndex,
        style = measureStyle,
        padPx = padPx,
        gapPx = gapPx,
    )
    val underlineWidth by animateFloatAsState(
        targetValue = targetWidth,
        animationSpec = tween(if (reduce) 0 else 280, easing = SettingsEase),
        label = "segWidth",
    )
    val underlineX by animateFloatAsState(
        targetValue = targetX,
        animationSpec = tween(if (reduce) 0 else 280, easing = SettingsEase),
        label = "segX",
    )
    Box(Modifier.horizontalScroll(rememberScrollState())) {
        Row(horizontalArrangement = Arrangement.spacedBy(m.px(if (compact) 0f else 4f))) {
            options.forEachIndexed { index, option ->
                val on = option == selected
                Text(
                    option,
                    style = settingsBody(if (compact) 16f else 17f, 600, if (on) SettingsText else SettingsMuted),
                    maxLines = 1,
                    modifier = Modifier
                        .focusOutline()
                        .clickable { onSelect(option) }
                        .padding(
                            start = m.px(if (compact) 8f else 14f),
                            end = m.px(if (compact) 8f else 14f),
                            top = m.px(8f),
                            bottom = m.px(12f),
                        ),
                )
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .offset(x = with(density) { underlineX.toDp() })
                .padding(bottom = m.px(2f))
                .width(with(density) { underlineWidth.toDp() })
                .height(m.px(3f))
                .clip(RoundedCornerShape(m.px(3f)))
                .background(accent),
        )
    }
}

@Composable
internal fun SettingsRedesignPreview(
    page: SettingsPage,
    userName: String,
    accentName: String,
    uiScalePercent: Int,
    tileOpacity: Float,
    solidTiles: Boolean,
    downloadPreview: SettingsDownloadPreview?,
    themeName: String,
    accounts: List<String>,
    radioNote: String,
    bottomClearance: Dp,
    clock24Hour: Boolean = false,
) {
    val m = LocalSettingsMetrics.current
    val accent = LocalAccentColor.current
    val clock = remember(clock24Hour) {
        val pattern = if (clock24Hour) "HH:mm" else "h:mm a"
        java.text.SimpleDateFormat(pattern, java.util.Locale.getDefault()).format(java.util.Date())
    }
    Column(
        Modifier
            .width(m.px(380f))
            .fillMaxHeight()
            .padding(top = m.px(48f), bottom = if (bottomClearance > 0.dp) bottomClearance else 0.dp),
    ) {
        Text("LIVE PREVIEW", style = settingsMono(12f, 600, accent))
        Spacer(Modifier.height(m.px(16f)))
        when {
            page == SettingsPage.DOWNLOADS -> SettingsDownloadPreviewPane(
                downloadPreview ?: SettingsDownloadPreview(
                    name = "Downloads",
                    subtitle = "Pick an emulator or driver",
                    logoRes = null,
                    driver = false,
                    progress = 0f,
                    installed = false,
                    downloading = false,
                    stepInstall = "Install with the system installer",
                ),
            )
            page == SettingsPage.ACCOUNTS -> SettingsPhonePreview(
                greet = "Linked services",
                note = "Linked services on this handheld.",
                lines = accounts,
            )
            page == SettingsPage.THEMES -> SettingsPhonePreview(
                greet = "Hello, ${userName.ifBlank { "Player One" }}",
                note = "Move focus to a theme to preview it here.\nPress A to apply.",
                badge = themeName,
            )
            page == SettingsPage.RADIO -> SettingsPhonePreview(
                greet = "Rift Radio",
                note = radioNote,
                badge = clock,
                badgeMono = true,
            )
            page == SettingsPage.OVERLAYS -> SettingsPhonePreview(
                greet = "Control center",
                note = "Accent $accentName · UI size $uiScalePercent%",
                badge = clock,
                badgeMono = true,
            )
            else -> SettingsPhonePreview(
                greet = "Hello, ${userName.ifBlank { "Player One" }}",
                note = "Accent $accentName · UI size $uiScalePercent%",
                tileOpacity = if (solidTiles) 1f else tileOpacity,
                badge = clock,
                badgeMono = true,
            )
        }
    }
}

internal data class SettingsDownloadPreview(
    val name: String,
    val subtitle: String,
    val logoRes: Int?,
    val driver: Boolean,
    val progress: Float,
    val installed: Boolean,
    val downloading: Boolean,
    val stepInstall: String,
    val emulatorId: String? = null,
    val logoUrl: String? = null,
)

@Composable
private fun SettingsDownloadPreviewPane(preview: SettingsDownloadPreview) {
    val m = LocalSettingsMetrics.current
    val accent = LocalAccentColor.current
    val pct = when {
        preview.installed -> 100
        preview.downloading -> (preview.progress * 100).toInt().coerceIn(0, 100)
        else -> 0
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.padding(top = m.px(30f)).size(m.px(208f)), contentAlignment = Alignment.Center) {
            SettingsProgressRing(
                progress = pct / 100f,
                done = preview.installed,
                modifier = Modifier.fillMaxSize(),
                stroke = m.px(5f),
            )
            Box(Modifier.size(m.px(156f)), contentAlignment = Alignment.Center) {
                if (!preview.driver && (preview.logoRes != null || !preview.logoUrl.isNullOrBlank() || !preview.emulatorId.isNullOrBlank())) {
                    com.overclocked.launcher.ui.components.EmulatorLogoTile(
                        name = preview.name,
                        id = preview.emulatorId,
                        logoUrl = preview.logoUrl,
                        logoRes = preview.logoRes,
                        size = m.px(156f),
                        corner = m.px(38f),
                        letter = preview.name.take(2),
                        letterSize = 28.sp,
                        maxDim = 384,
                    )
                } else {
                    Box(
                        Modifier
                            .size(m.px(156f))
                            .clip(RoundedCornerShape(m.px(38f)))
                            .background(
                                Brush.linearGradient(
                                    listOf(accent.copy(alpha = 0.30f).compositeOverDark(), Color(0xFF222027)),
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(SettingsChipIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(m.px(70f)))
                    }
                }
                if (preview.downloading) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(m.px(38f)))
                            .background(Color(0x8C0A090D)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("$pct%", style = settingsMono(22f, 700, Color.White))
                    }
                }
            }
            if (preview.installed) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = m.px(10f), bottom = m.px(10f))
                        .size(m.px(34f))
                        .clip(CircleShape)
                        .background(SettingsOk)
                        .border(m.px(3f), Color(0xFF121116), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Check, contentDescription = "Installed", tint = Color(0xFF0F1A14), modifier = Modifier.size(m.px(18f)))
                }
            }
        }
        Text(
            preview.name,
            style = settingsTitle(26f, 600),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = m.px(34f)).fillMaxWidth(),
        )
        Text(
            preview.subtitle,
            style = settingsBody(16f, 500, SettingsMuted),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = m.px(8f)).fillMaxWidth(),
        )
        Box(
            Modifier
                .padding(top = m.px(22f))
                .fillMaxWidth()
                .height(m.px(6f))
                .clip(RoundedCornerShape(m.px(6f)))
                .background(Color.White.copy(alpha = 0.10f)),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(pct / 100f)
                    .fillMaxHeight()
                    .background(if (preview.installed) SettingsOk else accent),
            )
        }
        Column(Modifier.padding(top = m.px(26f)).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(m.px(12f))) {
            PreviewStep("Download from official source", done = preview.downloading || preview.installed, current = !preview.downloading && !preview.installed)
            PreviewStep(
                if (preview.downloading) "Downloading $pct%" else "Downloading",
                done = preview.installed,
                current = preview.downloading,
            )
            PreviewStep(
                if (preview.installed) "Installed" else preview.stepInstall,
                done = preview.installed,
                current = false,
            )
        }
    }
}

@Composable
private fun PreviewStep(label: String, done: Boolean, current: Boolean) {
    val m = LocalSettingsMetrics.current
    val accent = LocalAccentColor.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(m.px(12f))) {
        Box(
            Modifier
                .size(m.px(10f))
                .clip(CircleShape)
                .background(
                    when {
                        done -> SettingsOk
                        current -> accent
                        else -> Color.White.copy(alpha = 0.18f)
                    },
                ),
        )
        Text(label, style = settingsBody(16f, 600, if (done || current) SettingsText else SettingsMuted))
    }
}

@Composable
private fun SettingsPhonePreview(
    greet: String,
    note: String,
    tileOpacity: Float = 0.8f,
    lines: List<String> = emptyList(),
    badge: String? = null,
    badgeMono: Boolean = false,
) {
    val m = LocalSettingsMetrics.current
    val accent = LocalAccentColor.current
    Column {
        Box(
            Modifier
                .fillMaxWidth()
                .height(m.px(520f))
                .clip(RoundedCornerShape(m.px(28f)))
                .background(Brush.linearGradient(listOf(Color(0xFF1D1B24), Color(0xFF121116))))
                .border(1.dp, SettingsLine, RoundedCornerShape(m.px(28f))),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            listOf(accent.copy(alpha = 0.35f), Color.Transparent),
                            radius = m.px(300f).value,
                        ),
                    ),
            )
            if (badge != null) {
                Text(
                    badge,
                    style = if (badgeMono) settingsMono(11f, 700, SettingsText) else settingsTitle(13f, 700),
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = m.px(18f), end = m.px(20f)),
                )
            }
            Text(
                greet,
                style = settingsTitle(if (lines.isEmpty()) 30f else 26f),
                modifier = Modifier.padding(start = m.px(24f), top = m.px(60f), end = m.px(24f)),
            )
            if (lines.isNotEmpty()) {
                Column(
                    Modifier.padding(start = m.px(24f), end = m.px(24f), top = m.px(130f)),
                    verticalArrangement = Arrangement.spacedBy(m.px(14f)),
                ) {
                    lines.forEach { Text(it, style = settingsBody(17f, 600, SettingsSec)) }
                }
            } else {
                Column(
                    Modifier.padding(start = m.px(24f), end = m.px(24f), top = m.px(130f)),
                    verticalArrangement = Arrangement.spacedBy(m.px(12f)),
                ) {
                    repeat(2) { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(m.px(12f))) {
                            repeat(3) { col ->
                                val first = row == 0 && col == 0
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .height(m.px(96f))
                                        .clip(RoundedCornerShape(m.px(16f)))
                                        .background(
                                            if (first) Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.4f)))
                                            else Brush.linearGradient(listOf(Color.White.copy(alpha = 0.08f * tileOpacity), Color.White.copy(alpha = 0.08f * tileOpacity))),
                                        )
                                        .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(m.px(16f))),
                                )
                            }
                        }
                    }
                }
            }
            Row(
                Modifier.align(Alignment.BottomCenter).padding(bottom = m.px(22f)),
                horizontalArrangement = Arrangement.spacedBy(m.px(22f)),
            ) {
                repeat(4) { i ->
                    Box(
                        Modifier
                            .size(m.px(26f))
                            .border(m.px(2f), if (i == 1) accent else Color.White.copy(alpha = 0.7f), RoundedCornerShape(m.px(8f)))
                            .background(if (i == 1) accent.copy(alpha = 0.4f) else Color.Transparent, RoundedCornerShape(m.px(8f))),
                    )
                }
            }
        }
        Text(
            note,
            style = settingsBody(15f, 500, SettingsMuted).copy(lineHeight = m.sp(22f)),
            modifier = Modifier.fillMaxWidth().padding(top = m.px(16f), start = m.px(2f), end = m.px(2f)),
        )
    }
}

@Composable
internal fun SettingsProgressRing(
    progress: Float,
    done: Boolean,
    modifier: Modifier = Modifier,
    stroke: Dp = 5.dp,
) {
    val accent = LocalAccentColor.current
    val color = if (done) SettingsOk else accent
    androidx.compose.foundation.Canvas(modifier) {
        val strokePx = stroke.toPx()
        val radius = (size.minDimension - strokePx) / 2f
        drawCircle(
            color = Color.White.copy(alpha = 0.12f),
            radius = radius,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokePx, cap = androidx.compose.ui.graphics.StrokeCap.Round),
        )
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 360f * progress.coerceIn(0f, 1f),
            useCenter = false,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokePx, cap = androidx.compose.ui.graphics.StrokeCap.Round),
        )
    }
}

private fun Color.compositeOverDark(): Color = Color(
    red = red * 0.30f + 0x2a / 255f * 0.70f,
    green = green * 0.30f + 0x28 / 255f * 0.70f,
    blue = blue * 0.30f + 0x31 / 255f * 0.70f,
    alpha = 1f,
)

@Composable
internal fun SettingsPageEnter(
    pageKey: String,
    fromRight: Boolean,
    content: @Composable () -> Unit,
) {
    val reduce = LocalSettingsReduceMotion.current
    val m = LocalSettingsMetrics.current
    var shown by remember(pageKey) { mutableStateOf(reduce) }
    LaunchedEffect(pageKey) { shown = true }
    val offset by animateDpAsState(
        targetValue = if (shown) 0.dp else m.px(if (fromRight) 36f else -36f),
        animationSpec = tween(if (reduce) 0 else 280, easing = SettingsEase),
        label = "pageSlide",
    )
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(if (reduce) 0 else 280, easing = SettingsEase),
        label = "pageFade",
    )
    Box(Modifier.graphicsLayer { translationX = offset.toPx(); this.alpha = alpha }) {
        content()
    }
}
