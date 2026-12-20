package com.overclocked.launcher.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import com.overclocked.launcher.ui.theme.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

import androidx.compose.ui.window.DialogProperties
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.focusOutline

/**
 * Which home item currently holds focus (v0.2.3, bug 48). GAME / HERO /
 * APP / Jump-back-in tiles report themselves; the floating add-widget
 * button and the dock report null so a stale item can't open its menu.
 *
 * Fix round (Dec 19, 2026, Notes 12/22): reporters now also report
 * focus LOSS via [focusLostItem] — a sentinel item whose widgetId
 * carries the [FOCUS_LOST_PREFIX]. The host clears its focused item
 * only when the lost id still matches the item it holds, so a loss
 * arriving after the next tile's gain can never clear the new
 * focus, and a loss with no following gain (focus left Home
 * content entirely) clears the stale item X used to act on.
 */
data class FocusedHomeItem(
    val widgetId: String? = null,
    val gameId: String? = null,
    val appPackage: String? = null
)

/** Prefix marking a focus-loss report (see [FocusedHomeItem]). */
const val FOCUS_LOST_PREFIX = "lost:"

/** The focus-loss report for [widgetId] (see [FocusedHomeItem]). */
fun focusLostItem(widgetId: String): FocusedHomeItem =
    FocusedHomeItem(widgetId = FOCUS_LOST_PREFIX + widgetId)

/** One row of the Y menu: icon + label, optional button badge (Y / R1).
 * B59: [enabled] false renders the row dimmed and ignores taps —
 * for "coming soon" entries (the friend menu's Call row) that must
 * stay visible so the menu doesn't change shape later. [enabled]
 * sits BEFORE [onClick] so existing call sites' trailing-lambda
 * syntax (`YMenuRow("Open", icon) { ... }`) still binds to onClick. */
data class YMenuRow(
    val label: String,
    val icon: ImageVector,
    val badge: String? = null,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/**
 * Y context menu (v0.2.3, bug 48): a centered dark card with icon +
 * label rows and thin dividers. Overclocked card + pink — the Cocoon
 * pattern, never its purple. The focused row glows via focusOutline,
 * and the first row is auto-focused so the stick can move at once.
 */
@Composable
fun YContextMenu(
    title: String,
    rows: List<YMenuRow>,
    onDismiss: () -> Unit
) {
    val firstRow = remember { FocusRequester() }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        YContextMenuContent(title, rows, onDismiss, firstRow)
    }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(50)
        runCatching { firstRow.requestFocus() }
    }
}

/**
 * v0.3.0: the Y menu as a glass panel: kicker title, then each action as
 * its own rounded row (icon, label, key-cap badge), as in the redesign.
 */
@Composable
fun YContextMenuContent(
    title: String,
    rows: List<YMenuRow>,
    onDismiss: () -> Unit,
    firstRow: FocusRequester = remember { FocusRequester() },
) {
    val accent = LocalAccentColor.current
    Column(
        modifier = Modifier
            .widthIn(min = 260.dp, max = 360.dp)
            .glassPanel(accent, RoundedCornerShape(18.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            title.uppercase(),
            style = com.overclocked.launcher.controlcenter.mono(9.5f, 600, accent, 0.14f),
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
        rows.forEachIndexed { index, row ->
            // Home refresh (Dec 19, 2026): rows match the Home
            // sheets — radius 12, hairline .09 border, focused
            // row takes the accent border and wash.
            var rowFocused by remember { mutableStateOf(false) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (rowFocused) accent.copy(alpha = 0.10f)
                        else Color.White.copy(alpha = 0.035f)
                    )
                    .border(
                        1.dp,
                        if (rowFocused) accent else Color.White.copy(alpha = 0.09f),
                        RoundedCornerShape(12.dp)
                    )
                    .onFocusChanged { rowFocused = it.isFocused }
                    .then(if (index == 0) Modifier.focusRequester(firstRow) else Modifier)
                    .clickable {
                        if (row.enabled) {
                            row.onClick()
                            onDismiss()
                        }
                    }
                    .focusOutline()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = row.icon,
                    contentDescription = null,
                    tint = if (row.enabled) accent else com.overclocked.launcher.controlcenter.Cc.Muted,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    row.label,
                    style = com.overclocked.launcher.controlcenter.sans(13f, 700, if (row.enabled) OverclockedColors.TextPrimary else com.overclocked.launcher.controlcenter.Cc.Muted),
                    modifier = Modifier.weight(1f)
                )
                row.badge?.let { badge -> HintGlyph(badge, if (badge == "Y") com.overclocked.launcher.controlcenter.Cc.Warn else null) }
            }
        }
    }
}
