package com.overclocked.launcher.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.overclocked.launcher.ui.theme.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.composed
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overclocked.launcher.R
import com.overclocked.launcher.controlcenter.Cc
import com.overclocked.launcher.controlcenter.glow
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.data.BatteryDisplayMode
import com.overclocked.launcher.data.DockSize
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.readableOn
import androidx.compose.ui.draw.clip
import android.util.Log
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.roundToInt
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * v0.3.0 shared launcher frame, in the control center design language:
 * glass status pill (top right), glass pill dock with a solid accent
 * active tab (bottom, position from Settings), controller hint bar
 * (bottom right) and the accent control center grip on the panel edge.
 */

/** Glass surface used by every v0.3.0 card / pill: dark translucent fill + hairline border. */
val GlassFill = Color(0xBC16151B) // rgba(22,21,27,.74)
val GlassLine = Color(0x14FFFFFF) // rgba(255,255,255,.08)

fun Modifier.glass(shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(14.dp), alpha: Float = 1f, border: Color = GlassLine): Modifier =
    this.background(GlassFill.copy(alpha = GlassFill.alpha * alpha), shape).border(1.dp, border, shape)

/**
 * v0.3.4: where the status pill sits on screen, so the R2 Notifications panel
 * can grow out of it (shared element morph) and shrink back into it.
 * v0.3.5: the pill itself stays full size and visible; the panel opens
 * from its bounds and a second pill is drawn on top so it never vanishes.
 */
class StatusPillAnchor {
    var bounds by androidx.compose.runtime.mutableStateOf<androidx.compose.ui.geometry.Rect?>(null)
    var contentBounds by androidx.compose.runtime.mutableStateOf<androidx.compose.ui.geometry.Rect?>(null)
}

val LocalStatusPillAnchor = androidx.compose.runtime.compositionLocalOf<StatusPillAnchor?> { null }

/**
 * The pinned status pill: Wi-Fi, Bluetooth, DND, battery and clock.
 * v0.3.4, item 1: follows the settings accent live (border, soft glow,
 * status dot), from the same accent source as the control center.
 * The battery fill uses charge-level colors.
 */
@Composable
fun StatusPill(
    use24Hour: Boolean,
    batteryDisplay: BatteryDisplayMode,
    modifier: Modifier = Modifier,
    /**
     * v0.4.0: content only, no glass / border / glow. Used on top of the
     * Notifications panel, whose morphing shape is the pill's chrome, so the
     * pill reads as the panel's header inside one continuous shape.
     */
    chromeless: Boolean = false,
    /** v0.4.0: false for the overlay copy, so only the top bar pill is the anchor. */
    registerAnchor: Boolean = true,
) {
    val accent = LocalAccentColor.current
    val anchor = LocalStatusPillAnchor.current?.takeIf { registerAnchor }
    val shape = RoundedCornerShape(999.dp)
    // Double-halo fix (Dec 16): UI size scales LocalDensity, so at
    // fractional scales (88/92/94/97%) a 1.dp border lands on a
    // fractional pixel count and its antialiased stroke separates
    // from the glow's clipped shadow edge into two visible rings,
    // and the shadow layer can keep a stale raster from the
    // previous scale. Snap the border to whole pixels (identical
    // at integer densities, e.g. 100%) and key the decoration
    // layer on the density so a scale change always rebuilds it.
    val density = LocalDensity.current
    val borderWidth = with(density) {
        1.dp.toPx().roundToInt().coerceAtLeast(1).toDp()
    }
    LaunchedEffect(density.density, density.fontScale) {
        Log.d(
            "RiftPill",
            "density=${density.density} fontScale=${density.fontScale} " +
                "borderPx=${with(density) { borderWidth.toPx() }} " +
                "glowBlurPx=${with(density) { 14.dp.toPx() }} chromeless=$chromeless"
        )
    }
    Box(
        modifier
            .onGloballyPositioned { anchor?.bounds = it.boundsInRoot() }
    ) {
        StatusPillContent(
            use24Hour, batteryDisplay,
            Modifier.onGloballyPositioned { anchor?.contentBounds = it.boundsInRoot() }
        )
    }
}

/** v0.3.4: what the status pill shows (accent dot when notifications exist + status row); reused as the Notifications header. */
@Composable
fun StatusPillContent(use24Hour: Boolean, batteryDisplay: BatteryDisplayMode, modifier: Modifier = Modifier) {
    val accent = LocalAccentColor.current
    val notifications by com.overclocked.launcher.services.LauncherNotificationListener.notifications.collectAsState()
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (notifications.isNotEmpty()) {
            Box(
                Modifier
                    .size(7.dp)
                    .background(WhisperInk, androidx.compose.foundation.shape.CircleShape)
            )
            Spacer(Modifier.width(WhisperHome.clusterGap))
        }
        StatusBarContent(use24Hour = use24Hour, batteryDisplay = batteryDisplay)
    }
}

/** One controller hint: glyph (face buttons, colored by position) or key cap, plus a mono label. */
data class ControllerHint(val key: String, val label: String, val color: Color? = null)

/** Controller hint bar (bottom right). Never a focus stop. */
@Composable
fun ControllerHintBar(hints: List<ControllerHint>, modifier: Modifier = Modifier) {
    Row(
        modifier
            .focusProperties { canFocus = false }
            .glass(RoundedCornerShape(999.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        hints.forEach { h ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                HintGlyph(h.key, h.color)
                Spacer(Modifier.width(6.dp))
                Text(h.label.uppercase(), style = mono(9.5f, 600, Cc.Muted, 0.1f))
            }
        }
    }
}

/** Standard hints per launcher tab, in the user's controller layout. R2 is the Notifications panel (v0.3.0). */
fun tabHints(tab: Int, ct: com.overclocked.launcher.data.ControllerType = com.overclocked.launcher.data.ControllerType.XBOX_360, gameFocused: Boolean = false): List<ControllerHint> {
    // Canonical (Xbox position) keys; HintGlyph draws them for the chosen layout.
    val tabs = ControllerHint("LB RB", "Tabs")
    val open = ControllerHint("A", if (tab == 3) "Select" else "Open", Cc.Ok)
    val menu = ControllerHint("Y", "Menu", Cc.Warn)
    val back = ControllerHint("B", "Back", Cc.Bad)
    val r2 = ControllerHint("R2", "Notifications")
    return when (tab) {
        // Fix round (Note 12): X is the focused item's
        // options; Y is Home Options, always.
        0 -> listOf(tabs, open, ControllerHint("X", "Options", Color(0xFF5AA0E8)), ControllerHint("Y", "Home options", Cc.Warn), r2)
        1, 2 -> listOf(tabs, open, menu, r2)
        3 -> listOf(tabs, open, back, r2)
        else -> emptyList()
    }
}

/** Accent grip on the panel edge: tap to open the control center. */
@Composable
fun ControlCenterGrip(onOpen: () -> Unit, rightSide: Boolean = true, modifier: Modifier = Modifier) {
    val accent = LocalAccentColor.current
    Box(
        modifier
            .focusProperties { canFocus = false }
            .size(width = 22.dp, height = 96.dp)
            .clickable(interactionSource = androidx.compose.runtime.remember { MutableInteractionSource() }, indication = null, onClick = onOpen),
        contentAlignment = if (rightSide) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(
            Modifier
                .padding(horizontal = 3.dp)
                .size(width = 4.dp, height = 44.dp)
                .glow(accent.copy(alpha = 0.7f), 10.dp, RoundedCornerShape(999.dp))
                .background(accent, RoundedCornerShape(999.dp))
        )
    }
}

/** Soft top fade behind the pinned greeting + status pill, so scrolling tiles stay readable. */
val TopBarScrim = Brush.verticalGradient(
    listOf(Color(0x8C08070B), Color.Transparent),
)

/**
 * Bottom dock: a glass pill with a solid accent pill for the active
 * tab. [selectedTab]: 0 Home, 1 Games, 2 Apps, 3 Settings, -1 none.
 */
@Composable
fun LauncherDock(
    selectedTab: Int,
    dockSize: DockSize,
    opacity: Float = 1f,
    showLabels: Boolean = true,
    homeFocusRequester: FocusRequester? = null,
    onHome: () -> Unit,
    onGames: () -> Unit,
    onApps: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
            .glow(Color.Black.copy(alpha = 0.35f), 18.dp, RoundedCornerShape(999.dp))
            .background(
                (if (com.overclocked.launcher.ui.theme.themeBaseId() == "glass") Color(0xFF121116) else Color(com.overclocked.launcher.data.RiftThemeLive.pack.surface))
                    .copy(alpha = 0.80f * opacity.coerceIn(0f, 1f)),
                com.overclocked.launcher.ui.theme.themeDockShape(),
            )
            .border(
                1.dp,
                if (com.overclocked.launcher.ui.theme.themeBaseId() == "glass") GlassLine
                else com.overclocked.launcher.ui.theme.themeBorderColor(),
                com.overclocked.launcher.ui.theme.themeDockShape(),
            )
            .height(dockSize.barHeight)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        DockItem(painterResource(R.drawable.ic_dock_home), "Home", selectedTab == 0, dockSize, showLabels, onHome, homeFocusRequester)
        DockItem(painterResource(R.drawable.ic_dock_games), "Games", selectedTab == 1, dockSize, showLabels, onGames)
        DockItem(painterResource(R.drawable.ic_dock_apps), "Apps", selectedTab == 2, dockSize, showLabels, onApps)
        DockItem(painterResource(R.drawable.ic_dock_settings), "Settings", selectedTab == 3, dockSize, showLabels, onSettings)
    }
}

@Composable
private fun DockItem(
    icon: Painter,
    label: String,
    selected: Boolean,
    size: DockSize,
    showLabels: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null
) {
    val accent = LocalAccentColor.current
    val iconSize: Dp = (if (showLabels) size.iconSize else size.iconSize + 6.dp).coerceAtMost(22.dp)
    val fg = if (selected) Color.White else OverclockedColors.TextMuted
    Row(
        modifier = Modifier
            .fillMaxHeight()
            .then(if (selected) Modifier.glow(accent.copy(alpha = 0.45f), 14.dp, RoundedCornerShape(999.dp)) else Modifier)
            .background(if (selected) accent else Color.Transparent, RoundedCornerShape(999.dp))
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .focusOutline()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(iconSize))
        if (showLabels) {
            Spacer(Modifier.width(8.dp))
            Text(label, style = sans(13f, 800, fg))
        }
    }
}

/**
 * Pinned top bar: "Hello, name" + date on Home (long-press opens the add
 * widget picker), the glass status pill on the right. Never a focus stop.
 */
@Composable
fun LauncherTopBar(
    greeting: String?,
    use24Hour: Boolean,
    batteryDisplay: BatteryDisplayMode,
    onLongPressGreeting: () -> Unit = {},
    modifier: Modifier = Modifier,
    /** Fade behind the bar (tabs whose tiles scroll under it); off on Settings. */
    scrim: Boolean = true,
    /** B65: a page title in the left slot (Game Library), where the greeting sits on Home. */
    title: String? = null,
    /** Muted line beside [title]. */
    subtitle: String? = null,
    /** Dual screen: false hides only the status pill when the status bar is placed on the bottom screen. */
    showStatusPill: Boolean = true,
    /** Dec 19: false fades the page title out (Cover Flow detail takeover); the status pill stays. */
    titleVisible: Boolean = true,
    /** Home refresh: muted line under the greeting (date · Home · Page x of y). */
    greetingSubline: String? = null,
) {
    Box(modifier.fillMaxWidth()) {
        if (scrim) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(88.dp)
                    .background(TopBarScrim)
            )
        }
    Row(
        Modifier
            .fillMaxWidth()
            .height(WhisperHome.barHeight)
            .padding(start = WhisperHome.edgeInset, end = WhisperHome.edgeInset),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (greeting != null) {
            Row(
                Modifier
                    .weight(1f, fill = false)
                    .fillMaxHeight()
                    .focusProperties { canFocus = false }
                    .pointerInput(Unit) { detectTapGestures(onLongPress = { onLongPressGreeting() }) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                HomeGreetingOrTrack(greeting = greeting, greetingSubline = greetingSubline)
            }
        } else if (title != null) {
            // 0.5.6 library polish (mockup B): one swapping title
            // lockup — Space Grotesk 700 title with the muted
            // subtitle on its baseline; tab switches play the
            // mockup's 0.28s fade + 5dp rise.
            // Dec 19: while a Cover Flow detail owns the screen
            // the title fades out entirely (the detail is its
            // own screen); the status pill and scrim stay. The
            // trailing spacer keeps the pill right-aligned
            // through the fade.
            AnimatedVisibility(
                visible = titleVisible,
                enter = fadeIn(tween(300)),
                exit = fadeOut(tween(200))
            ) {
                AnimatedContent(
                    targetState = title to subtitle,
                    transitionSpec = {
                        (fadeIn(tween(280)) + slideInVertically(tween(280)) { 5 })
                            .togetherWith(fadeOut(tween(280)) + slideOutVertically(tween(280)) { -5 })
                    },
                    label = "topBarTitle"
                ) { (t, sub) ->
                    Row(
                        Modifier.focusProperties { canFocus = false },
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(t, style = riftTitle(25f, 700, OverclockedColors.TextPrimary), maxLines = 1)
                        if (sub != null) {
                            Spacer(Modifier.width(12.dp))
                            Text(
                                sub,
                                style = sans(12.5f, 600, OverclockedColors.TextMuted),
                                maxLines = 1,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
        } else {
            Spacer(Modifier.weight(1f))
        }
        if (showStatusPill) StatusPill(use24Hour = use24Hour, batteryDisplay = batteryDisplay)
    }
    }
}

@Composable
private fun HomeGreetingOrTrack(greeting: String, greetingSubline: String?) {
    val accent = LocalAccentColor.current
    val radio by com.overclocked.launcher.data.RiftRadio.state.collectAsState()
    val track = (radio as? com.overclocked.launcher.data.RiftRadio.State.Ready)?.current
    val trackId = track?.id
    var lastTrackId by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(trackId) }
    var flashLine by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    androidx.compose.runtime.LaunchedEffect(trackId) {
        val current = track
        if (trackId != null && lastTrackId != null && trackId != lastTrackId && current != null) {
            flashLine = com.overclocked.launcher.data.RadioDisplay.title(current) +
                " · music by " +
                com.overclocked.launcher.data.RadioDisplay.artist(current)
            kotlinx.coroutines.delay(3_000)
            flashLine = null
        }
        lastTrackId = trackId
    }
    val shadow = androidx.compose.ui.graphics.Shadow(
        color = Color.Black.copy(alpha = 0.35f),
        offset = androidx.compose.ui.geometry.Offset(0f, 1f),
        blurRadius = 10f,
    )
    val line = flashLine
    if (line != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "♪",
                style = sans(WhisperHome.trackNoteSp, 700, accent).copy(shadow = shadow),
            )
            Spacer(Modifier.width(WhisperHome.trackGap))
            Text(
                line,
                style = riftTitle(WhisperHome.trackSp, 700, Color.White).copy(shadow = shadow),
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
    } else {
        Text(
            greeting,
            style = riftTitle(WhisperHome.greetSp, 700, Color.White).copy(
                letterSpacing = (-0.3f).sp,
                shadow = shadow,
            ),
            maxLines = 1,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            greetingSubline ?: java.time.LocalDate.now().format(
                java.time.format.DateTimeFormatter.ofPattern("EEEE, MMM d")
            ),
            style = sans(WhisperHome.dateSp, 600, OverclockedColors.TextMuted),
            maxLines = 1,
        )
    }
}

/** One pill of a v0.3.0 segmented control; selected = solid accent with glow. */
@Composable
fun SegPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    small: Boolean = true,
    // R3 hotfix (Dec 20): compact fits the library tab
    // pills inside the 22.5% art column (5dp padding,
    // 10f type, ellipsis); focusRequester +
    // focusProperties let the library wire explicit
    // D-pad routes (pills ↔ console list ↔ dock) where
    // geometric search dropped focus to the dock.
    compact: Boolean = false,
    focusRequester: FocusRequester? = null,
    focusProperties: (androidx.compose.ui.focus.FocusProperties.() -> Unit)? = null
) {
    val accent = LocalAccentColor.current
    val pillShape = com.overclocked.launcher.ui.theme.themePillShape()
    Box(
        modifier
            .then(if (selected) Modifier.glow(accent.copy(alpha = 0.42f), 12.dp, pillShape) else Modifier)
            .background(if (selected) accent else Color.Transparent, pillShape)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .then(
                if (focusProperties != null) {
                    Modifier.focusProperties(focusProperties)
                } else Modifier
            )
            .focusOutline()
            .clickable(onClick = onClick)
            .padding(
                horizontal = when {
                    compact -> 5.dp
                    small -> 14.dp
                    else -> 18.dp
                },
                vertical = if (small) 6.dp else 9.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = sans(
                when {
                    compact -> 10f
                    small -> 11.5f
                    else -> 13f
                },
                800,
                if (selected) Color.White else OverclockedColors.TextMuted
            ),
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
    }
}

/** The redesign's segmented control container: dark pill track with hairline border. */
@Composable
fun SegTrack(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        modifier
            .background(Color(0xFF18171D).copy(alpha = 0.9f), RoundedCornerShape(999.dp))
            .border(1.dp, GlassLine, RoundedCornerShape(999.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/** Veil behind v0.3.0 modals: rgba(8,7,12,.62). */
val ModalVeil = Color(0xC708070C)

/**
 * The v0.3.0 modal glass panel (sheets, menus, dialogs): near-opaque dark
 * glass, accent hairline, a soft accent wash from the top-left corner and a
 * faint accent glow, as in the control center.
 */
fun Modifier.glassPanel(accent: Color, shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(22.dp)): Modifier =
    composed {
        val ready = com.overclocked.launcher.ui.theme.LocalFocusOutlineReady.current
        this
            .then(if (ready) Modifier.glow(accent.copy(alpha = 0.18f), 28.dp, shape) else Modifier)
            .background(Color(0xFF141318), shape)
            .background(
                Brush.radialGradient(
                    listOf(accent.copy(alpha = if (ready) 0.16f else 0f), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset.Zero,
                    radius = 900f
                ),
                shape
            )
            .border(1.dp, if (ready) accent.copy(alpha = 0.34f) else Color.Transparent, shape)
    }

/** Round glass close button (the redesign's X). */
@Composable
fun CloseButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(34.dp)
            .background(Color(0xFF24232B), CircleShape)
            .border(1.dp, GlassLine, CircleShape)
            .focusOutline()
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text("✕", style = sans(13f, 800, OverclockedColors.TextPrimary)) }
}

/** Footer hint row inside a modal, above a hairline divider. */
@Composable
fun ModalHints(hints: List<ControllerHint>, modifier: Modifier = Modifier) {
    HintRow(hints, modifier, filled = false)
}

/** Artwork screens: Xbox filled circles / bumper pills, mono labels beside them. */
@Composable
fun FilledModalHints(hints: List<ControllerHint>, modifier: Modifier = Modifier) {
    HintRow(hints, modifier, filled = true)
}

@Composable
private fun HintRow(hints: List<ControllerHint>, modifier: Modifier, filled: Boolean) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val glyph = canvasPx(32f)
    val labelSp = with(density) { canvasPx(16f).toSp().value }
    val glyphSp = with(density) { canvasPx(15f).toSp().value }
    Row(
        modifier
            .fillMaxWidth()
            .padding(top = canvasPx(8f), bottom = canvasPx(4f)),
        horizontalArrangement = Arrangement.spacedBy(canvasPx(30f)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        hints.forEach { h ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (filled) FilledHintGlyph(h.key, size = glyph, fontSp = glyphSp)
                else HintGlyph(h.key, h.color, size = glyph, fontSp = glyphSp)
                Spacer(Modifier.width(canvasPx(10f)))
                Text(h.label.uppercase(), style = mono(labelSp, 600, Cc.Muted, 0.1f))
            }
        }
    }
}

/** v0.3.0 bottom-sheet glass. */
val SheetGlass = Color(0xF5141318)

/** Accent hairline around a bottom sheet's rounded top (default M3 28dp corners). */
@Composable
fun sheetEdge(): Modifier {
    val accent = LocalAccentColor.current
    val ready = com.overclocked.launcher.ui.theme.LocalFocusOutlineReady.current
    return if (ready) Modifier.border(1.dp, accent.copy(alpha = 0.34f), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
    else Modifier
}

/**
 * v0.3.0: the redesign's rounded action button. Primary is the accent
 * pill with a soft glow; secondary is a quiet glass pill.
 */
@Composable
fun PillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    labelColor: Color? = null,
    small: Boolean = false,
    enabled: Boolean = true
) {
    val accent = LocalAccentColor.current
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier
            .then(if (primary) Modifier.glow(accent.copy(alpha = 0.45f), 14.dp, shape) else Modifier)
            .clip(shape)
            .then(
                if (primary) Modifier.background(accent, shape)
                else Modifier.background(Color(0xCC1E1D24), shape).border(1.dp, GlassLine, shape)
            )
            .focusOutline()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = if (small) 12.dp else 18.dp, vertical = if (small) 7.dp else 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = com.overclocked.launcher.controlcenter.sans(
                if (small) 12f else 13f, 800,
                (labelColor ?: if (primary) accent.readableOn() else OverclockedColors.TextPrimary)
                    .let { if (enabled) it else it.copy(alpha = 0.45f) }
            ),
            maxLines = 1
        )
    }
}

/**
 * v0.3.1: the Settings tab (and its sub-pages) no longer sit on the home
 * wallpaper. A plain dark base with a soft wash of the user's accent color,
 * so Settings feels like Settings and follows whatever accent they chose.
 */
@Composable
fun SettingsBackground(modifier: Modifier = Modifier) {
    val accent = LocalAccentColor.current
    val pack = com.overclocked.launcher.data.RiftThemeLive.pack
    val glass = pack.id == com.overclocked.launcher.data.RiftThemePack.GLASS_ID
    val base = if (glass) Color(0xFF121116) else Color(pack.bg)
    Box(
        modifier
            .background(base)
            .background(
                androidx.compose.ui.graphics.Brush.radialGradient(
                    listOf(accent.copy(alpha = if (glass) 0.12f else 0.20f), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(0f, 0f),
                    radius = if (glass) 900f else 1500f,
                )
            )
            .then(
                if (glass) Modifier else Modifier.background(
                    androidx.compose.ui.graphics.Brush.radialGradient(
                        listOf(accent.copy(alpha = 0.09f), Color.Transparent),
                        center = androidx.compose.ui.geometry.Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY), radius = 1300f
                    )
                )
            )
    )
}
