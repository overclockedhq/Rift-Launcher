package com.overclocked.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.overclocked.launcher.ui.theme.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.remember
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.glow
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.readableOn

/**
 * Round-2 Y-menu sheets (Dec 12, 2026): the shared sheet language of
 * the approved console-settings / Home / All Apps mockups — one wide
 * centered sheet, Space Grotesk section titles with a mono current
 * value, Plus Jakarta Sans rows and buttons, real buttons everywhere,
 * and a controller-hints footer (A Select · B Close · D-pad Move).
 * There is deliberately no top-right back/close button: the footer
 * hints already say B closes, so a second affordance is redundant.
 *
 * Colors are the mockups' tokens; the accent binds to the user's
 * live Rift accent like everywhere else.
 */
object MenuSheetColors {
    val Sheet = Color(0xFF1C1B21)
    val Row = Color(0xFF23222B)
    val RowAlt = Color(0xFF292733)
    val Line = Color(0xFF2E2C38)
    val SheetBorder = Color(0xFF383545)
    val Text = Color(0xFFF4F2F7)
    val Muted = Color(0xFFA7A3B5)
    val Faint = Color(0xFF7B7690)
    val Track = Color(0xFF141319)
    val Footer = Color(0xFF17161D)
    val DashBorder = Color(0xFF454154)
    val Green = Color(0xFF4CC38A)
    val Danger = Color(0xFFE8736F)
    val Gold = Color(0xFFE8B84B)
}

/**
 * The sheet shell: centered wide card with a header slot, body slot,
 * and the hints footer. [footerRight] is the quiet right-hand footer
 * note (e.g. "Same values as Settings → Per-console settings").
 */
@Composable
fun MenuSheet(
    onDismiss: () -> Unit,
    maxWidth: androidx.compose.ui.unit.Dp = 980.dp,
    maxHeight: androidx.compose.ui.unit.Dp = 720.dp,
    footerRight: String? = null,
    footerHints: List<ControllerHint> = listOf(
        ControllerHint("A", "Select", MenuSheetColors.Green),
        ControllerHint("B", "Close", OverclockedColors.Bad),
        ControllerHint("D-pad", "Move", null)
    ),
    footerRightContent: (@Composable () -> Unit)? = null,
    header: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    // 0.5.6 follow-up: bound the sheet to the actual screen height.
    // The 720dp cap alone exceeds the Odin's ~360-411dp-tall screen,
    // so the card overflowed the dialog viewport and the body
    // viewport extended off-screen. Capping at screen height minus
    // a small margin keeps the whole card on-screen.
    //
    // The cap alone did not restore scrolling on-device: the card
    // was still measured inside CenteredMenu's fallback scrollable,
    // which measures its content with unbounded height, so the
    // body's weight() allocation and scroll viewport depended on
    // heightIn coercion surviving that infinite measure — on the
    // Odin the body ended up with no scroll range (neither finger
    // drag nor D-pad reveal moved it, lower sections unreachable).
    // The sheet now opts out of the fallback scroll
    // (scrollFallback = false): the card is measured against the
    // height cap directly, the body column gets a plainly bounded
    // viewport, and it is the single scrollable — touch drags and
    // focus reveal both act on it, header and footer pinned.
    val screenHeight = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp
    val effectiveMaxHeight = minOf(maxHeight, (screenHeight - 32.dp).coerceAtLeast(240.dp))
    val bodyScroll = rememberScrollState()
    // 0.5.6 diagnostics (logcat only, invisible to users): the sheet
    // scroll survived two fix attempts, so log the numbers that
    // distinguish a measure problem (maxValue 0 = body viewport
    // swallowed the whole content) from a gesture/focus problem
    // (maxValue > 0 but nothing moves). One logcat pass on the
    // RiftSheetScroll tag names the failing layer if this regresses.
    val density = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.runtime.LaunchedEffect(bodyScroll, effectiveMaxHeight) {
        androidx.compose.runtime.snapshotFlow { bodyScroll.maxValue }.collect { max ->
            android.util.Log.d(
                "RiftSheetScroll",
                "screenHeight=$screenHeight cap=$effectiveMaxHeight " +
                    "bodyViewport=${with(density) { bodyScroll.viewportSize.toDp() }} maxValue=$max"
            )
        }
    }
    CenteredMenu(onDismiss = onDismiss, maxWidth = maxWidth, maxHeight = effectiveMaxHeight, scrollFallback = false) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MenuSheetColors.Sheet),
            border = androidx.compose.foundation.BorderStroke(1.dp, MenuSheetColors.SheetBorder),
            // Cap the card itself so the body below gets a bounded
            // height to scroll inside.
            modifier = Modifier.heightIn(max = effectiveMaxHeight)
        ) {
            Column {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 18.dp)
                ) { header() }
                HorizontalDivider(color = MenuSheetColors.Line)
                // 0.5.6: the sheet body scrolls between the pinned
                // header and footer, so D-pad focus can reach (and
                // reveal) settings below the fold — the console
                // settings sheet's lower sections were clipped and
                // unreachable by controller. fill=false keeps short
                // sheets hugging their content instead of stretching
                // to the full height cap.
                Column(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(bodyScroll)
                ) {
                    content()
                }
                HorizontalDivider(color = MenuSheetColors.Line)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MenuSheetColors.Footer)
                        .padding(horizontal = 24.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    ModalHints(footerHints)
                    Spacer(Modifier.weight(1f))
                    if (footerRightContent != null) {
                        footerRightContent()
                    } else {
                        footerRight?.let {
                            Text(
                                it,
                                style = sans(12f, 600, MenuSheetColors.Faint),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * One setting group: Space Grotesk title, mono accent current value
 * on the right, a muted note under it, then the control. Stacked
 * sections (not the first in their column) get the hairline above.
 */
@Composable
fun SheetSection(
    title: String,
    value: String? = null,
    note: String? = null,
    first: Boolean = false,
    content: @Composable () -> Unit
) {
    val accent = LocalAccentColor.current
    Column(modifier = Modifier.fillMaxWidth()) {
        if (!first) {
            Spacer(Modifier.height(24.dp))
            HorizontalDivider(color = MenuSheetColors.Line)
            Spacer(Modifier.height(22.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                title,
                style = riftTitle(16.5f, 700, MenuSheetColors.Text),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            value?.let {
                Spacer(Modifier.width(12.dp))
                // QoL (Dec 19, 2026): the current value reads as a
                // status chip, not bare text — accent-tinted pill so
                // it pops next to the section title on every sheet.
                Box(
                    modifier = Modifier
                        .background(accent.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
                        .border(1.dp, accent.copy(alpha = 0.40f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(it, style = mono(12f, 700, accent), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        note?.let {
            Spacer(Modifier.height(5.dp))
            Text(it, style = sans(12.5f, 500, MenuSheetColors.Muted, lineHeight = 1.55f))
        }
        Spacer(Modifier.height(13.dp))
        content()
    }
}

/** The mockups' segmented track: dark inset rail, accent-filled pick. */
@Composable
fun SegmentedTrack(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    monoLabels: Boolean = false,
    firstFocus: FocusRequester? = null
) {
    val accent = LocalAccentColor.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MenuSheetColors.Track, RoundedCornerShape(14.dp))
            .border(1.dp, MenuSheetColors.Line, RoundedCornerShape(14.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (selected) Modifier.glow(accent.copy(alpha = 0.38f), 14.dp, RoundedCornerShape(11.dp))
                        else Modifier
                    )
                    .then(
                        if (selected) Modifier.background(accent, RoundedCornerShape(11.dp))
                        else Modifier
                    )
                    .clip(RoundedCornerShape(11.dp))
                    .then(
                        if (index == 0 && firstFocus != null) Modifier.focusRequester(firstFocus)
                        else Modifier
                    )
                    .clickable { onSelect(index) }
                    .focusOutline()
                    .padding(horizontal = 4.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    style = if (monoLabels) mono(13f, 600, if (selected) accent.readableOn() else MenuSheetColors.Muted)
                    else sans(12.5f, 800, if (selected) accent.readableOn() else MenuSheetColors.Muted),
                    maxLines = 1
                )
            }
        }
    }
}

/** A real sheet button: quiet glass fill, accent icon, bold label. */
@Composable
fun SheetButton(
    label: String,
    icon: ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    danger: Boolean = false,
    primary: Boolean = false
) {
    val accent = LocalAccentColor.current
    val contentColor = when {
        !enabled -> MenuSheetColors.Faint
        danger -> MenuSheetColors.Danger
        primary -> accent.readableOn()
        else -> MenuSheetColors.Text
    }
    Row(
        modifier = modifier
            .heightIn(min = 44.dp)
            .background(
                if (primary) accent else MenuSheetColors.Row,
                RoundedCornerShape(12.dp)
            )
            .border(
                1.dp,
                if (primary) accent else MenuSheetColors.Line,
                RoundedCornerShape(12.dp)
            )
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled) { onClick() }
            .focusOutline()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = when {
                    !enabled -> MenuSheetColors.Faint
                    danger -> MenuSheetColors.Danger
                    primary -> accent.readableOn()
                    else -> accent
                },
                modifier = Modifier.size(17.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            label,
            style = sans(13f, 800, contentColor),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * One full-width action row (Home / All Apps menus): icon tile, bold
 * label with an optional muted sublabel, and an optional right-hand
 * badge (a key cap like "Y", or a mono value like "On").
 */
@Composable
fun MenuActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    sublabel: String? = null,
    badge: String? = null,
    enabled: Boolean = true,
    danger: Boolean = false,
    selected: Boolean = false,
    primary: Boolean = false,
    chevron: Boolean = false,
    toggle: Boolean? = null,
    monoValue: String? = null,
    firstFocus: FocusRequester? = null
) {
    val accent = LocalAccentColor.current
    val labelColor = when {
        !enabled -> MenuSheetColors.Faint
        danger -> MenuSheetColors.Danger
        primary -> accent.readableOn()
        else -> MenuSheetColors.Text
    }
    val subColor = when {
        !enabled -> MenuSheetColors.Faint
        primary -> accent.readableOn().copy(alpha = 0.82f)
        else -> MenuSheetColors.Faint
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .background(
                when {
                    primary -> accent
                    selected -> accent.copy(alpha = 0.16f)
                    else -> MenuSheetColors.Row
                },
                RoundedCornerShape(15.dp)
            )
            .border(
                1.dp,
                when {
                    primary -> accent
                    selected -> accent.copy(alpha = 0.72f)
                    else -> MenuSheetColors.Line
                },
                RoundedCornerShape(15.dp)
            )
            .clip(RoundedCornerShape(15.dp))
            .then(
                if (firstFocus != null) Modifier.focusRequester(firstFocus)
                else Modifier
            )
            .clickable(enabled = enabled) { onClick() }
            .focusOutline()
            .padding(start = 10.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .background(
                    when {
                        primary -> Color.White.copy(alpha = 0.18f)
                        selected -> accent
                        else -> MenuSheetColors.RowAlt
                    },
                    RoundedCornerShape(11.dp)
                )
                .border(
                    1.dp,
                    when {
                        primary -> Color.Transparent
                        selected -> accent
                        else -> Color.White.copy(alpha = 0.09f)
                    },
                    RoundedCornerShape(11.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = when {
                    !enabled -> MenuSheetColors.Faint
                    danger -> MenuSheetColors.Danger
                    primary || selected -> accent.readableOn()
                    else -> accent
                },
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                label,
                style = sans(14.5f, 800, labelColor),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            sublabel?.let {
                Spacer(Modifier.height(2.dp))
                Text(
                    it,
                    style = sans(11.5f, 600, subColor),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        monoValue?.let { v ->
            Spacer(Modifier.width(12.dp))
            Text(v, style = mono(12f, 600, if (primary) accent.readableOn() else accent), maxLines = 1)
        }
        badge?.let { b ->
            Spacer(Modifier.width(12.dp))
            if (b.length == 1) {
                HintGlyph(b, if (b == "Y") MenuSheetColors.Gold else null)
            } else {
                Text(b, style = mono(11.5f, 600, accent), maxLines = 1)
            }
        }
        toggle?.let { on ->
            Spacer(Modifier.width(12.dp))
            SheetToggle(on)
        }
        if (chevron) {
            Spacer(Modifier.width(8.dp))
            Icon(
                com.overclocked.launcher.controlcenter.CcIcons.ChevRight,
                contentDescription = null,
                tint = if (primary) accent.readableOn() else MenuSheetColors.Faint,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/** The mockups' toggle switch: 46x27 pill, accent when on. */
@Composable
fun SheetToggle(on: Boolean) {
    val accent = LocalAccentColor.current
    Box(
        modifier = Modifier
            .size(width = 46.dp, height = 27.dp)
            .background(
                if (on) accent else MenuSheetColors.Track,
                RoundedCornerShape(999.dp)
            )
            .border(
                1.dp,
                if (on) accent else MenuSheetColors.DashBorder,
                RoundedCornerShape(999.dp)
            )
            .padding(3.dp),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(
            Modifier
                .size(19.dp)
                .background(
                    if (on) Color.White else MenuSheetColors.Faint,
                    androidx.compose.foundation.shape.CircleShape
                )
        )
    }
}

/** A selectable pill (category pills, template choices). */
@Composable
fun SheetPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val accent = LocalAccentColor.current
    Box(
        modifier = modifier
            .background(
                if (selected) accent else MenuSheetColors.Row,
                RoundedCornerShape(999.dp)
            )
            .border(
                1.dp,
                if (selected) accent else MenuSheetColors.Line,
                RoundedCornerShape(999.dp)
            )
            .clip(RoundedCornerShape(999.dp))
            .clickable(enabled = enabled) { onClick() }
            .focusOutline()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = sans(
                12.5f, 800,
                when {
                    !enabled -> MenuSheetColors.Faint
                    selected -> accent.readableOn()
                    else -> MenuSheetColors.Text
                }
            ),
            maxLines = 1
        )
    }
}

/**
 * A dashed hairline border (the mockups' empty artwork preview, the
 * no-folder box, and the dashed Add-folder button).
 */
fun Modifier.dashedBorder(color: Color, shape: RoundedCornerShape): Modifier = drawBehind {
    val strokeWidth = 1.dp.toPx()
    val radius = shape.topStart.toPx(size, this)
    drawRoundRect(
        color = color,
        cornerRadius = CornerRadius(radius, radius),
        style = Stroke(
            width = strokeWidth,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 5f), 0f)
        )
    )
}
