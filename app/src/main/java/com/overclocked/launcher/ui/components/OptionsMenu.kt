package com.overclocked.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.overclocked.launcher.ui.theme.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import com.overclocked.launcher.controlcenter.Cc
import com.overclocked.launcher.controlcenter.CcIcons
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.ui.theme.LocalAccentColor
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import com.overclocked.launcher.ui.components.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.focusOutline

/** One row in a long-press options menu. */
data class MenuOption(val label: String, val onClick: () -> Unit)

/**
 * Long-press options menu (v0.1.2), launcher-style: a bottom sheet with
 * one row per action. Shared by the Games tab (games) and the drawer
 * (apps). Picking an option runs it and dismisses the sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OptionsMenuSheet(
    title: String,
    subtitle: String? = null,
    options: List<MenuOption>,
    onDismiss: () -> Unit,
    /** v0.3.4: open from the middle like the home add-widget menu. */
    centered: Boolean = false
) {
    if (centered) {
        // The panel owns its own scroll. The centered dialog must not
        // wrap it in another verticalScroll: that outer scroll measures
        // with infinite height, and the inner scroll then crashes.
        CenteredMenu(onDismiss = onDismiss, maxWidth = 640.dp, scrollFallback = false) {
            OptionsMenuContent(title, subtitle, options, onDismiss, shape = RoundedCornerShape(24.dp))
        }
        return
    }
    // v0.3.0: a glass panel in the control center style rising from the
    // bottom, options in two columns, same order and actions as before.
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.Transparent,
        scrimColor = ModalVeil,
        tonalElevation = 0.dp,
        dragHandle = null,
        sheetMaxWidth = 640.dp,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    ) {
        OptionsMenuContent(title, subtitle, options, onDismiss)
    }
}

/** The options panel itself (also used by render tests). */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun OptionsMenuContent(
    title: String,
    subtitle: String?,
    options: List<MenuOption>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
) {
    val accent = LocalAccentColor.current
    val firstOptionFocus = remember { FocusRequester() }
    var menuHasFocus by remember { mutableStateOf(false) }
    val menuHasFocusState = rememberUpdatedState(menuHasFocus)
    val view = LocalView.current
    LaunchedEffect(options) {
        if (options.isEmpty()) return@LaunchedEffect
        repeat(20) {
            if (menuHasFocusState.value) return@LaunchedEffect
            runCatching {
                if (view.isInTouchMode) view.requestFocusFromTouch()
                firstOptionFocus.requestFocus()
            }
            kotlinx.coroutines.delay(60)
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(
        com.overclocked.launcher.ui.theme.LocalFocusOutlineStyle provides
            com.overclocked.launcher.data.FocusOutlineStyle.CORNERS,
    ) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .glassPanel(accent, shape)
            .focusProperties { exit = { FocusRequester.Cancel } }
            .focusGroup()
            .onFocusChanged { menuHasFocus = it.hasFocus }
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Kicker("Options")
                Spacer(modifier = Modifier.height(4.dp))
                Text(title, style = riftTitle(20f, 800, OverclockedColors.TextPrimary), maxLines = 1)
                subtitle?.let {
                    Text(it, style = sans(11.5f, 600, OverclockedColors.TextMuted), maxLines = 1)
                }
            }
            CloseButton(onDismiss)
        }
        Spacer(modifier = Modifier.height(12.dp))
        // One column so every action, including Report how it ran,
        // stays on screen at 832x468. No weight: a centered dialog
        // measures with unbounded height, and weight then collapses
        // the list to nothing (empty menu, only A and B).
        // Two columns so D-pad Right still moves between options.
        // No weight: a centered dialog measures with unbounded height,
        // and weight then collapses the list to nothing.
        Column(
            Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.chunked(2).forEachIndexed { rowIdx, pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    pair.forEachIndexed { colIdx, option ->
                        OptionButton(
                            option,
                            Modifier
                                .weight(1f)
                                .then(if (rowIdx == 0 && colIdx == 0) Modifier.focusRequester(firstOptionFocus) else Modifier)
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        ModalHints(listOf(ControllerHint("A", "Select", Cc.Ok), ControllerHint("B", "Close", Cc.Bad)), Modifier.padding(top = 6.dp))
    }
    }
}

private val destructiveWords = listOf("remove", "uninstall", "delete", "unlink")

private fun optionIcon(label: String): androidx.compose.ui.graphics.vector.ImageVector {
    val l = label.lowercase()
    return when {
        l.startsWith("open") || l.startsWith("launch") || l.startsWith("play") -> CcIcons.Play
        "emulator" in l -> CcIcons.Pad
        "drive mode" in l || "clustertune" in l -> CcIcons.Bolt
        "artwork" in l || "scrape" in l || "image" in l -> CcIcons.Cam
        "pin" in l -> CcIcons.Plus
        "hide" in l || "unhide" in l -> CcIcons.Moon
        "info" in l || "detail" in l || "file" in l || "location" in l -> CcIcons.Dots
        destructiveWords.any { it in l } -> CcIcons.Minus
        else -> CcIcons.Chev
    }
}

@Composable
private fun OptionButton(option: MenuOption, modifier: Modifier = Modifier) {
    val accent = LocalAccentColor.current
    val danger = destructiveWords.any { it in option.label.lowercase() }
    Row(
        modifier
            .height(40.dp)
            .background(Color(0xB824232B), RoundedCornerShape(12.dp))
            .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(12.dp))
            .focusOutline()
            .clickable(onClick = option.onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(optionIcon(option.label), null, tint = if (danger) OverclockedColors.Bad else accent, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(10.dp))
        Text(option.label, style = sans(12.5f, 700, if (danger) Color(0xFFF08A8A) else OverclockedColors.TextPrimary), maxLines = 1)
    }
}


/**
 * v0.3.4: a centered pop-up menu that opens from the middle of the screen,
 * the same pattern as the home add-widget picker: a dialog that scales up
 * from 92% and fades in (emphasized easing, ~260ms). Focus rings and the
 * panel edge wait until it has settled, so nothing flashes ahead of the
 * animation. Sticks work inside (the Dialog drop-in carries StickNav).
 */
@Composable
fun CenteredMenu(
    onDismiss: () -> Unit,
    maxWidth: androidx.compose.ui.unit.Dp = 600.dp,
    // Round 2: the wide Y-menu sheets need more vertical room than
    // the 640dp the older menus were capped at.
    maxHeight: androidx.compose.ui.unit.Dp = 640.dp,
    // The fallback scroll wraps content taller than maxHeight so
    // plain menus stay reachable. Sheets that scroll their own
    // body (MenuSheet) turn it off: nested same-direction
    // scrollables measure the sheet with unbounded height, which
    // left the sheet body's own scroll with no bounded viewport
    // to scroll inside (console settings sheet would not scroll
    // by finger or D-pad). With the fallback off, the sheet is
    // measured against maxHeight directly and its body is the
    // single scrollable.
    scrollFallback: Boolean = true,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val inspection = androidx.compose.ui.platform.LocalInspectionMode.current
        val progress = androidx.compose.runtime.remember {
            androidx.compose.animation.core.Animatable(if (inspection) 1f else 0f)
        }
        androidx.compose.runtime.LaunchedEffect(Unit) {
            progress.animateTo(
                1f,
                androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0f, 0f, 1f))
            )
        }
        androidx.compose.foundation.layout.Box(
            Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = maxWidth)
                .heightIn(max = maxHeight)
                .graphicsLayer {
                    val p = progress.value
                    alpha = p
                    scaleX = 0.92f + 0.08f * p
                    scaleY = 0.92f + 0.08f * p
                }
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                com.overclocked.launcher.ui.theme.LocalFocusOutlineReady provides (progress.value >= 0.999f)
            ) {
                if (scrollFallback) {
                    androidx.compose.foundation.layout.Box(Modifier.verticalScroll(rememberScrollState())) { content() }
                } else {
                    content()
                }
            }
        }
    }
}
