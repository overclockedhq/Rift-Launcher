package com.overclocked.launcher.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.CcIcons
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.FocusOutlineStyle
import com.overclocked.launcher.data.GamesAppsFilter
import com.overclocked.launcher.data.HomeWidget
import com.overclocked.launcher.data.HomeWidgetType
import com.overclocked.launcher.data.InstalledApp
import com.overclocked.launcher.data.QuickSettingsToggleDefaults
import com.overclocked.launcher.data.UI_SIZE_FINE_MAX_PERCENT
import com.overclocked.launcher.data.UI_SIZE_FINE_MIN_PERCENT
import com.overclocked.launcher.data.UI_SIZE_QUICK_STOPS
import com.overclocked.launcher.data.gamesAppsCounts
import com.overclocked.launcher.data.gamesAppsVisible
import com.overclocked.launcher.data.isGame
import com.overclocked.launcher.data.toggledLockWidgets
import com.overclocked.launcher.data.toggledQuickSettings
import com.overclocked.launcher.data.uiDisplayPercent
import com.overclocked.launcher.data.uiScaleForDisplayPercent
import com.overclocked.launcher.ui.components.PillButton
import com.overclocked.launcher.ui.components.airplaneEnabled
import com.overclocked.launcher.ui.components.batterySaverOn
import com.overclocked.launcher.ui.components.bluetoothEnabled
import com.overclocked.launcher.ui.components.wifiEnabled
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.drawFocusOutline
import com.overclocked.launcher.ui.theme.focusOutline
import kotlin.math.roundToInt

/**
 * Dec 16, 2026 Settings redos — the six screens Chris locked in
 * from the `rift-games-and-apps-settings-mockup` space, copied
 * from the mockup: Games & apps as a full per-console-style page;
 * Quick settings toggles, Focus outline, UI size, and Lock screen
 * widgets as inline Menu-bar-style expansions (Platforms lives in
 * PlatformsScreen.kt). No popups, no Save/Cancel/Done — every
 * change applies immediately and the head-row summary + Live
 * Preview update in the same frame. Logic lives in
 * data/SettingsRedoLogic.kt; this file is presentation only, over
 * the existing prefs and callbacks.
 */

/** The dark inset every inline expansion opens into — the same
 *  container the Menu bar and Per-console folds use. */
@Composable
internal fun RedoFoldContainer(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.22f))
            .padding(start = 34.dp, end = 14.dp, top = 8.dp, bottom = 12.dp)
    ) {
        content()
    }
}

/** One labeled sub-row inside an expansion: title + description on
 *  the left, its control on the right (Menu bar sub-row shape).
 *
 *  [stacked] puts the label above the control instead (Dec 16
 *  label-strip fix): the two wide pills — Outline shape (4 long
 *  options) and UI size (6 stops) — measured ~350dp unweighted
 *  and starved the weighted label to a ~40dp vertical strip at
 *  the Odin's real pane width, worse at 133% UI scale. Stacked,
 *  the label always reads horizontally and the pill gets the
 *  full row width at every scale. */
@Composable
internal fun RedoSubRow(
    title: String,
    description: String,
    stacked: Boolean = false,
    trailing: @Composable RowScope.() -> Unit
) {
    if (stacked) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .padding(vertical = 6.dp)
        ) {
            Text(title, style = sans(12.5f, 700, OverclockedColors.TextPrimary))
            if (description.isNotEmpty()) {
                Text(description, style = sans(11.5f, 500, OverclockedColors.TextMuted))
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) { trailing() }
        }
        return
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = sans(12.5f, 700, OverclockedColors.TextPrimary))
            if (description.isNotEmpty()) {
                Text(description, style = sans(11.5f, 500, OverclockedColors.TextMuted))
            }
        }
        Spacer(Modifier.width(14.dp))
        trailing()
    }
}

/** Icon-tile + title (+ description) + switch row, the switch-row
 *  shape the Quick settings and Lock screen folds share. The whole
 *  row flips the switch; the switch itself stays the focus stop. */
@Composable
internal fun RedoSwitchRow(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val accent = LocalAccentColor.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (checked) accent.copy(alpha = 0.18f) else SettingsElevated2, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = if (checked) accent else OverclockedColors.TextMuted, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = sans(12.5f, 700, OverclockedColors.TextPrimary))
            if (description.isNotEmpty()) {
                Text(description, style = sans(11.5f, 500, OverclockedColors.TextMuted))
            }
        }
        Spacer(Modifier.width(14.dp))
        SettingsToggle(checked, onCheckedChange)
    }
}

// ---- Quick settings toggles (inline) ----

private fun quickToggleIcon(id: String): ImageVector = when (id) {
    QuickSettingsToggleDefaults.WIFI -> CcIcons.Wifi
    QuickSettingsToggleDefaults.BLUETOOTH -> CcIcons.Bluetooth
    QuickSettingsToggleDefaults.AIRPLANE -> CcIcons.Plane
    QuickSettingsToggleDefaults.BATTERY_SAVER -> CcIcons.Bolt
    QuickSettingsToggleDefaults.DND -> CcIcons.Moon
    QuickSettingsToggleDefaults.KEEP_SCREEN_ON -> CcIcons.ScreenOn
    QuickSettingsToggleDefaults.FLASHLIGHT -> CcIcons.Flashlight
    QuickSettingsToggleDefaults.SMOOTH_DISPLAY -> CcIcons.Hz
    else -> CcIcons.Dots
}

private fun quickToggleShortLabel(id: String): String = when (id) {
    QuickSettingsToggleDefaults.WIFI -> "Wi-Fi"
    QuickSettingsToggleDefaults.BLUETOOTH -> "Bluetooth"
    QuickSettingsToggleDefaults.AIRPLANE -> "Airplane"
    QuickSettingsToggleDefaults.BATTERY_SAVER -> "Saver"
    QuickSettingsToggleDefaults.DND -> "DND"
    QuickSettingsToggleDefaults.KEEP_SCREEN_ON -> "Keep on"
    QuickSettingsToggleDefaults.FLASHLIGHT -> "Flashlight"
    QuickSettingsToggleDefaults.SMOOTH_DISPLAY -> "Smooth"
    else -> QuickSettingsToggleDefaults.LABELS[id] ?: id
}

@Composable
internal fun QuickSettingsFold(
    toggles: List<String>,
    onTogglesChanged: (List<String>) -> Unit
) {
    RedoFoldContainer {
        // Brightness is always on the widget (existing rule) — a
        // locked row, no switch, not a focus stop.
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SettingsElevated2, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(CcIcons.Sun, contentDescription = null, tint = OverclockedColors.TextMuted, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Brightness", style = sans(12.5f, 700, OverclockedColors.TextPrimary))
                Text("The slider at the top of the widget", style = sans(11.5f, 500, OverclockedColors.TextMuted))
            }
            Spacer(Modifier.width(14.dp))
            Text(
                "ALWAYS SHOWN",
                style = mono(9.5f, 700, OverclockedColors.TextMuted),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            )
        }
        QuickSettingsToggleDefaults.ALL.forEach { id ->
            SettingsHairline()
            RedoSwitchRow(
                icon = quickToggleIcon(id),
                title = QuickSettingsToggleDefaults.LABELS[id] ?: id,
                description = "",
                checked = id in toggles,
                onCheckedChange = { shown -> onTogglesChanged(toggledQuickSettings(toggles, id, shown)) }
            )
        }
    }
}

// ---- Focus outline (inline) ----

@Composable
internal fun FocusOutlineFold(
    accentArgb: Int,
    outlineArgb: Int?,
    onOutlineColorChanged: (Int?) -> Unit,
    style: FocusOutlineStyle,
    onStyleChanged: (FocusOutlineStyle) -> Unit,
    thickness: Float,
    onThicknessChanged: (Float) -> Unit
) {
    val accent = LocalAccentColor.current
    RedoFoldContainer {
        RedoSubRow("Outline color", "Ride the accent, or pick its own color") {
            SegmentedPill(
                options = listOf("Follows accent", "Custom"),
                selected = if (outlineArgb == null) "Follows accent" else "Custom",
                onSelect = { label ->
                    if (label == "Custom") onOutlineColorChanged(outlineArgb ?: accentArgb)
                    else onOutlineColorChanged(null)
                }
            )
        }
        if (outlineArgb != null) {
            SettingsHairline()
            RedoSubRow("Custom color", "Same palette as the accent") {
                AccentSwatchRow(
                    selectedArgb = outlineArgb,
                    onSelect = { argb -> onOutlineColorChanged(argb) },
                    onCustomClick = {},
                    showCustom = false
                )
            }
            // The pre-redo dialog's RGB sliders, kept so an arbitrary
            // color stays reachable (the mockup shows swatches only).
            val outlineColor = Color(outlineArgb)
            ColorSlider("Red", outlineColor.red) { r ->
                onOutlineColorChanged(Color(r, outlineColor.green, outlineColor.blue).toArgb())
            }
            ColorSlider("Green", outlineColor.green) { g ->
                onOutlineColorChanged(Color(outlineColor.red, g, outlineColor.blue).toArgb())
            }
            ColorSlider("Blue", outlineColor.blue) { b ->
                onOutlineColorChanged(Color(outlineColor.red, outlineColor.green, b).toArgb())
            }
            Text(
                "#%06X".format(outlineArgb and 0xFFFFFF),
                style = sans(12.5f, 700, OverclockedColors.TextMuted)
            )
        }
        SettingsHairline()
        RedoSubRow("Outline shape", "How the ring wraps the focused tile", stacked = true) {
            SegmentedPill(
                options = listOf(
                    FocusOutlineStyle.FULL,
                    FocusOutlineStyle.CORNERS,
                    FocusOutlineStyle.UNDERLINE,
                    FocusOutlineStyle.PARTIAL
                ).map { it.label },
                selected = style.label,
                onSelect = { label ->
                    FocusOutlineStyle.entries.firstOrNull { it.label == label }?.let(onStyleChanged)
                }
            )
        }
        Text(
            "Full draws a complete rounded outline; Corners only draws corner brackets; Underline draws one bar underneath; Partial draws just the top and bottom edges.",
            style = sans(11.5f, 500, OverclockedColors.TextMuted),
            modifier = Modifier.padding(bottom = 4.dp)
        )
        SettingsHairline()
        RedoSubRow("Thickness", "How heavy the ring draws") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Slider(
                    value = thickness,
                    onValueChange = { onThicknessChanged(it.roundToInt().toFloat()) },
                    valueRange = 1f..6f,
                    steps = 4,
                    modifier = Modifier.width(170.dp).focusOutline(),
                    colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    thickness.roundToInt().toString(),
                    style = mono(11f, 700, OverclockedColors.TextMuted),
                    modifier = Modifier.width(20.dp)
                )
            }
        }
    }
}

// ---- UI size (inline) ----

@Composable
internal fun UiSizeFold(
    uiScale: Float,
    onUiScaleChanged: (Float) -> Unit
) {
    val accent = LocalAccentColor.current
    val percent = uiDisplayPercent(uiScale)
    RedoFoldContainer {
        RedoSubRow("Size", "Quick stops, 100% is the stock scale", stacked = true) {
            SegmentedPill(
                options = UI_SIZE_QUICK_STOPS.map { "$it%" },
                selected = if (percent in UI_SIZE_QUICK_STOPS) "$percent%" else "",
                onSelect = { label ->
                    label.removeSuffix("%").toIntOrNull()?.let { onUiScaleChanged(uiScaleForDisplayPercent(it)) }
                }
            )
        }
        SettingsHairline()
        RedoSubRow(
            "Fine adjust",
            "Anywhere from $UI_SIZE_FINE_MIN_PERCENT% to $UI_SIZE_FINE_MAX_PERCENT%, a percent at a time"
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Slider(
                    value = percent.toFloat(),
                    onValueChange = { onUiScaleChanged(uiScaleForDisplayPercent(it.roundToInt())) },
                    valueRange = UI_SIZE_FINE_MIN_PERCENT.toFloat()..UI_SIZE_FINE_MAX_PERCENT.toFloat(),
                    steps = UI_SIZE_FINE_MAX_PERCENT - UI_SIZE_FINE_MIN_PERCENT - 1,
                    modifier = Modifier.width(190.dp).focusOutline(),
                    colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "$percent%",
                    style = mono(11f, 700, OverclockedColors.TextMuted),
                    modifier = Modifier.width(38.dp)
                )
            }
        }
    }
}

// ---- Lock screen widgets (inline) ----

private fun lockWidgetIcon(type: HomeWidgetType, target: String): ImageVector = when {
    type == HomeWidgetType.HERO -> CcIcons.Play
    type == HomeWidgetType.JUMP_BACK_IN -> CcIcons.Swap
    type == HomeWidgetType.PLAYTIME -> CcIcons.Clock
    type == HomeWidgetType.BATTERY_FORECAST -> CcIcons.Battery
    type == HomeWidgetType.STAT && target == "storage" -> CcIcons.Disk
    type == HomeWidgetType.STAT -> CcIcons.Pad
    else -> CcIcons.Dots
}

private fun lockWidgetDescription(option: HomeWidget): String = when {
    option.type == HomeWidgetType.HERO -> "Rift Radio card with the current track"
    option.type == HomeWidgetType.JUMP_BACK_IN -> "Jump straight back into your last game"
    option.type == HomeWidgetType.PLAYTIME -> "Your recent playtime at a glance"
    option.type == HomeWidgetType.BATTERY_FORECAST -> "Charge level and time left at this draw"
    option.type == HomeWidgetType.STAT && option.target == "storage" -> "Free space on this device"
    option.type == HomeWidgetType.STAT -> "How many games are in the library"
    else -> ""
}

@Composable
internal fun LockWidgetsFold(
    widgets: List<HomeWidget>,
    onWidgetsChanged: (List<HomeWidget>) -> Unit
) {
    RedoFoldContainer {
        redoLockWidgetOptions().forEachIndexed { index, (option, label) ->
            if (index > 0) SettingsHairline()
            val checked = widgets.any { it.type == option.type && it.target == option.target }
            RedoSwitchRow(
                icon = lockWidgetIcon(option.type, option.target),
                title = label,
                description = lockWidgetDescription(option),
                checked = checked,
                onCheckedChange = { shown -> onWidgetsChanged(toggledLockWidgets(widgets, option, shown)) }
            )
        }
    }
}

// ---- Games & apps (full page, variant A) ----

private val LetterTilePalette = listOf(
    Color(0xFF7A4FD0), Color(0xFF2E7FC2), Color(0xFF3FAE74), Color(0xFFC2702E),
    Color(0xFFC258A0), Color(0xFF4F6FD0), Color(0xFFB0483E), Color(0xFF2E9E9B)
)

private fun letterTileText(label: String): String {
    val words = label.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val first = words.firstOrNull() ?: return "?"
    return if (first.length <= 2) first.uppercase() else first.first().uppercaseChar().toString()
}

@Composable
private fun GamesAppsFilterPill(label: String, count: Int?, selected: Boolean, onClick: () -> Unit) {
    val accent = LocalAccentColor.current
    Row(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) accent else Color(0xFF1D171C), RoundedCornerShape(999.dp))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(999.dp))
            .clickable { onClick() }
            .focusOutline()
            .padding(horizontal = 13.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = sans(12f, 800, if (selected) Color.White else OverclockedColors.TextMuted))
        if (count != null) {
            Spacer(Modifier.width(6.dp))
            Text(count.toString(), style = mono(10f, 700, if (selected) Color.White.copy(alpha = 0.85f) else SettingsFaint))
        }
    }
}

@Composable
private fun GameAppToggle(isGame: Boolean, onSet: (Boolean) -> Unit) {
    val accent = LocalAccentColor.current
    Row(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(OverclockedColors.Background, RoundedCornerShape(999.dp))
            .border(1.dp, SettingsHairline, RoundedCornerShape(999.dp))
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            "Game",
            style = sans(11f, 800, if (isGame) Color.White else OverclockedColors.TextMuted),
            maxLines = 1,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(if (isGame) accent else Color.Transparent, RoundedCornerShape(999.dp))
                .clickable { onSet(true) }
                .focusOutline()
                .padding(horizontal = 10.dp, vertical = 5.dp)
        )
        Text(
            "App",
            style = sans(11f, 800, if (!isGame) OverclockedColors.TextPrimary else OverclockedColors.TextMuted),
            maxLines = 1,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(if (!isGame) SettingsElevated2 else Color.Transparent, RoundedCornerShape(999.dp))
                .clickable { onSet(false) }
                .focusOutline()
                .padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun GamesAppsRow(
    app: InstalledApp,
    isGame: Boolean,
    overridden: Boolean,
    onSet: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    Row(
        modifier.padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val icon = app.icon
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(9.dp))
            )
        } else {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        LetterTilePalette[((app.packageName.hashCode() % LetterTilePalette.size) + LetterTilePalette.size) % LetterTilePalette.size],
                        RoundedCornerShape(9.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(letterTileText(app.label), style = sans(13f, 800, Color.White))
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                app.label,
                style = sans(13.5f, 700, OverclockedColors.TextPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                if (overridden) "Set by you" else if (app.autoGame) "Auto: game" else "Auto: app",
                style = sans(11f, 600, if (overridden) accent else OverclockedColors.TextMuted),
                maxLines = 1
            )
        }
        Spacer(Modifier.width(8.dp))
        if (hostedSettingsSkin() == HostedSettingsSkin.None) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Game", style = sans(15f, 700, if (isGame) accent else OverclockedColors.TextMuted), modifier = Modifier.clickable { onSet(true) }.focusOutline().padding(bottom = 4.dp))
                Text("App", style = sans(15f, 700, if (!isGame) accent else OverclockedColors.TextMuted), modifier = Modifier.clickable { onSet(false) }.focusOutline().padding(bottom = 4.dp))
            }
        } else GameAppToggle(isGame, onSet)
    }
}

@Composable
private fun GamesAppsCard(
    title: String,
    subtitle: String,
    badgeText: String,
    badgeIcon: ImageVector,
    badgeAccent: Boolean,
    rows: List<InstalledApp>,
    overrides: Map<String, Boolean>,
    onSet: (String, Boolean?) -> Unit,
    footer: (@Composable () -> Unit)? = null
) {
    val accent = LocalAccentColor.current
    val redesignCard = hostedSettingsSkin() == HostedSettingsSkin.None
    Column(
        Modifier
            .fillMaxWidth()
            .then(
                if (redesignCard) Modifier
                else Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(OverclockedColors.Card, RoundedCornerShape(16.dp))
                    .border(1.dp, SettingsHairline, RoundedCornerShape(16.dp))
            )
            .padding(if (redesignCard) 0.dp else 14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = sans(15f, 800, OverclockedColors.TextPrimary))
                Text(subtitle, style = sans(11.5f, 500, OverclockedColors.TextMuted))
            }
            Row(
                Modifier
                    .then(
                        if (redesignCard) Modifier
                        else Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (badgeAccent) accent.copy(alpha = 0.16f) else SettingsElevated2, RoundedCornerShape(999.dp))
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    badgeIcon,
                    contentDescription = null,
                    tint = if (badgeAccent) accent else OverclockedColors.TextMuted,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(badgeText, style = sans(11.5f, 800, if (badgeAccent) accent else OverclockedColors.TextMuted))
            }
        }
        Spacer(Modifier.height(8.dp))
        rows.chunked(2).forEachIndexed { pairIndex, pair ->
            if (pairIndex > 0) SettingsHairline()
            Row(Modifier.fillMaxWidth()) {
                pair.forEach { app ->
                    GamesAppsRow(
                        app = app,
                        isGame = app.isGame(overrides),
                        overridden = overrides.containsKey(app.packageName),
                        onSet = { game -> onSet(app.packageName, game) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (footer != null) {
            Spacer(Modifier.height(10.dp))
            SettingsHairline()
            Spacer(Modifier.height(10.dp))
            footer()
        }
    }
}

/**
 * Games & apps as a full Library page (approved mockup, variant A):
 * grouped Games/Apps cards in the per-console style, filter pills +
 * search, Game/App toggles that apply immediately, and Reset to
 * auto in the card footer. Grouping is frozen at page open — a
 * flipped row keeps its card until the page is re-entered, so D-pad
 * focus never jumps; the badges and pill counts read live values.
 */
@Composable
internal fun GamesAppsSettingsPage(
    apps: List<InstalledApp>,
    overrides: Map<String, Boolean>,
    onSet: (String, Boolean?) -> Unit
) {
    val accent = LocalAccentColor.current
    var filterName by rememberSaveable { mutableStateOf(GamesAppsFilter.ALL.name) }
    var query by rememberSaveable { mutableStateOf("") }
    val filter = runCatching { GamesAppsFilter.valueOf(filterName) }.getOrDefault(GamesAppsFilter.ALL)
    val homeKinds = remember {
        mutableStateMapOf<String, Boolean>().apply {
            apps.forEach { put(it.packageName, it.isGame(overrides)) }
        }
    }
    LaunchedEffect(apps) {
        apps.forEach { app ->
            if (app.packageName !in homeKinds) homeKinds[app.packageName] = app.isGame(overrides)
        }
    }
    val homeSnapshot = homeKinds.toMap()
    val (gameCount, appCount) = gamesAppsCounts(apps, overrides)
    val visible = gamesAppsVisible(apps, homeSnapshot, filter, query)
    val visibleGames = visible.filter { homeSnapshot[it.packageName] ?: it.autoGame }
    val visibleApps = visible.filterNot { homeSnapshot[it.packageName] ?: it.autoGame }
    val resetFooter: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Changes apply immediately, no Done button. ROM entries are always games and aren't listed here.",
                style = sans(11.5f, 500, OverclockedColors.TextMuted),
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(12.dp))
            if (hostedSettingsSkin() == HostedSettingsSkin.None) {
                Text("Reset to auto", style = sans(15f, 700, if (overrides.isNotEmpty()) accent else OverclockedColors.TextMuted), modifier = Modifier.clickable(enabled = overrides.isNotEmpty()) {
                    overrides.keys.toList().forEach { onSet(it, null) }
                    homeKinds.clear()
                    apps.forEach { homeKinds[it.packageName] = it.autoGame }
                })
            } else PillButton(
                text = "Reset to auto",
                onClick = {
                    overrides.keys.toList().forEach { onSet(it, null) }
                    homeKinds.clear()
                    apps.forEach { homeKinds[it.packageName] = it.autoGame }
                },
                textColor = accent,
                enabled = overrides.isNotEmpty()
            )
        }
    }

    val redesign = hostedSettingsSkin() == HostedSettingsSkin.None
    Text("Games & apps", style = if (redesign) sans(28f, 700, OverclockedColors.TextPrimary) else sans(19f, 800, OverclockedColors.TextPrimary))
    Text(
        "Playtime only counts games. ROM entries are always games, switch on the installed apps that are games.",
        style = sans(if (redesign) 15f else 12f, 600, SettingsFaint),
        modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
    )
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (redesign) {
            com.overclocked.launcher.ui.components.RedesignUnderlineTabs(
                labels = listOf("All", "Games $gameCount", "Apps $appCount"),
                selected = when (filter) { GamesAppsFilter.GAMES -> 1; GamesAppsFilter.APPS -> 2; else -> 0 },
                onSelect = { index ->
                    filterName = when (index) { 1 -> GamesAppsFilter.GAMES.name; 2 -> GamesAppsFilter.APPS.name; else -> GamesAppsFilter.ALL.name }
                },
                fontPx = 18f,
            )
        } else {
            GamesAppsFilterPill("All", null, filter == GamesAppsFilter.ALL) { filterName = GamesAppsFilter.ALL.name }
            Spacer(Modifier.width(8.dp))
            GamesAppsFilterPill("Games", gameCount, filter == GamesAppsFilter.GAMES) { filterName = GamesAppsFilter.GAMES.name }
            Spacer(Modifier.width(8.dp))
            GamesAppsFilterPill("Apps", appCount, filter == GamesAppsFilter.APPS) { filterName = GamesAppsFilter.APPS.name }
        }
        Spacer(Modifier.weight(1f))
        if (redesign) {
            androidx.compose.foundation.text.BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = sans(16f, 500, OverclockedColors.TextPrimary),
                modifier = Modifier.width(280.dp).padding(bottom = 6.dp).drawBehind {
                    drawLine(Color.White.copy(alpha = 0.18f), androidx.compose.ui.geometry.Offset(0f, size.height), androidx.compose.ui.geometry.Offset(size.width, size.height), 2f)
                },
                decorationBox = { inner ->
                    if (query.isEmpty()) Text("Search installed apps…", style = sans(16f, 500, SettingsFaint))
                    inner()
                },
            )
        } else {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("Search installed apps…", style = sans(13f, 500, SettingsFaint)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = OverclockedColors.TextMuted, modifier = Modifier.size(18.dp)) },
                textStyle = sans(13.5f, 500, OverclockedColors.TextPrimary),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = OverclockedColors.Card,
                    unfocusedContainerColor = OverclockedColors.Card,
                    focusedBorderColor = accent,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.13f),
                    cursorColor = accent
                ),
                modifier = Modifier.width(260.dp).focusOutline()
            )
        }
    }
    Spacer(Modifier.height(12.dp))
    if (visible.isEmpty()) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(OverclockedColors.Card, RoundedCornerShape(16.dp))
                .border(1.dp, SettingsHairline, RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Text(
                if (query.isNotBlank()) "Nothing installed matches “${query.trim()}”."
                else "Nothing here yet.",
                style = sans(13.5f, 700, OverclockedColors.TextPrimary)
            )
            Spacer(Modifier.height(10.dp))
            resetFooter()
        }
    } else {
        val showGamesCard = filter != GamesAppsFilter.APPS && visibleGames.isNotEmpty()
        val showAppsCard = filter != GamesAppsFilter.GAMES && visibleApps.isNotEmpty()
        if (showGamesCard) {
            GamesAppsCard(
                title = "Games",
                subtitle = "Counted toward playtime, milestones, and Jump Back In",
                badgeText = "$gameCount games",
                badgeIcon = CcIcons.Pad,
                badgeAccent = true,
                rows = visibleGames,
                overrides = overrides,
                onSet = onSet,
                footer = if (!showAppsCard) resetFooter else null
            )
        }
        if (showGamesCard && showAppsCard) Spacer(Modifier.height(12.dp))
        if (showAppsCard) {
            GamesAppsCard(
                title = "Apps",
                subtitle = "Everything else installed, never counted as playtime",
                badgeText = "$appCount apps",
                badgeIcon = CcIcons.GridIcon,
                badgeAccent = false,
                rows = visibleApps,
                overrides = overrides,
                onSet = onSet,
                footer = resetFooter
            )
        }
    }
}

// ---- Live Preview stages for the four inline folds ----

@Composable
private fun RedoPreviewTiles(ringColor: Color?, ringStyle: FocusOutlineStyle, ringThickness: Float) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(2) { r ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(3) { c ->
                    Box(
                        Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(OverclockedColors.CardElevated, RoundedCornerShape(12.dp))
                            .then(
                                if (r == 0 && c == 0 && ringColor != null) {
                                    Modifier.drawWithContent {
                                        drawContent()
                                        drawFocusOutline(ringColor, ringStyle, ringThickness)
                                    }
                                } else Modifier
                            )
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(4) { i ->
                Box(Modifier.size(18.dp).background(if (i == 0) ringColor ?: OverclockedColors.CardElevated else SettingsElevated2, CircleShape))
            }
        }
    }
}

@Composable
internal fun BoxScope.RedoPreviewStageContent(
    entryId: String,
    accent: Color,
    uiScale: Float,
    accentArgb: Int,
    focusOutlineArgb: Int?,
    focusOutlineStyle: FocusOutlineStyle,
    focusOutlineThickness: Float,
    quickSettingsToggles: List<String>,
    lockScreenWidgets: List<HomeWidget>
) {
    val context = LocalContext.current
    when (entryId) {
        "quick_settings_toggles" -> {
            val brightness = remember {
                runCatching {
                    android.provider.Settings.System.getInt(
                        context.contentResolver,
                        android.provider.Settings.System.SCREEN_BRIGHTNESS
                    ) / 255f
                }.getOrNull()
            }
            val liveOn = remember {
                setOfNotNull(
                    QuickSettingsToggleDefaults.WIFI.takeIf { wifiEnabled(context) },
                    QuickSettingsToggleDefaults.BLUETOOTH.takeIf { bluetoothEnabled(context) },
                    QuickSettingsToggleDefaults.AIRPLANE.takeIf { airplaneEnabled(context) },
                    QuickSettingsToggleDefaults.BATTERY_SAVER.takeIf { batterySaverOn(context) }
                )
            }
            Column(
                Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(0.92f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(OverclockedColors.CardElevated.copy(alpha = 0.92f), RoundedCornerShape(14.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(CcIcons.Sun, contentDescription = null, tint = OverclockedColors.TextMuted, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier
                            .weight(1f)
                            .height(6.dp)
                            .background(SettingsElevated2, RoundedCornerShape(99.dp))
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth((brightness ?: 0.68f).coerceIn(0f, 1f))
                                .height(6.dp)
                                .background(accent, RoundedCornerShape(99.dp))
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("${((brightness ?: 0.68f) * 100).toInt()}%", style = mono(10f, 600, OverclockedColors.TextMuted))
                }
                quickSettingsToggles.chunked(3).forEach { rowIds ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowIds.forEach { id ->
                            val on = id in liveOn
                            Row(
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (on) accent.copy(alpha = 0.22f) else Color(0x8C24232B), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 6.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(quickToggleIcon(id), contentDescription = null, tint = if (on) accent else OverclockedColors.TextMuted, modifier = Modifier.size(12.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    quickToggleShortLabel(id),
                                    style = sans(9f, 800, OverclockedColors.TextPrimary),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        repeat(3 - rowIds.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                if (quickSettingsToggles.isEmpty()) {
                    Text("Brightness only", style = sans(10f, 600, OverclockedColors.TextMuted))
                }
            }
        }
        "focus_outline" -> {
            Box(Modifier.align(Alignment.Center)) {
                RedoPreviewTiles(
                    ringColor = focusOutlineArgb?.let { Color(it) } ?: Color(accentArgb),
                    ringStyle = focusOutlineStyle,
                    ringThickness = focusOutlineThickness
                )
            }
        }
        "ui_size" -> {
            val fraction = uiDisplayPercent(uiScale) / 100f
            Column(
                Modifier
                    .align(Alignment.Center)
                    .graphicsLayer(
                        scaleX = fraction,
                        scaleY = fraction,
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                    ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Crackdown", "Eden", "RetroArch").forEachIndexed { i, label ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(OverclockedColors.CardElevated, RoundedCornerShape(12.dp))
                                    .then(if (i == 0) Modifier.border(2.dp, accent, RoundedCornerShape(12.dp)) else Modifier)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(label, style = sans(9.5f, 700, OverclockedColors.TextPrimary), maxLines = 1)
                        }
                    }
                }
                Row(
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xF0121116), RoundedCornerShape(999.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf("Home", "Games", "Settings").forEachIndexed { i, label ->
                        Text(label, style = sans(9.5f, 800, if (i == 2) accent else OverclockedColors.TextMuted))
                    }
                }
            }
        }
        "lock_screen_widgets" -> {
            val now = remember { java.util.Calendar.getInstance() }
            val time = java.text.SimpleDateFormat("h:mm", java.util.Locale.getDefault()).format(now.time)
            val day = java.text.SimpleDateFormat("EEEE, MMMM d", java.util.Locale.getDefault()).format(now.time)
            Column(
                Modifier.align(Alignment.Center).fillMaxWidth(0.9f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(day, style = sans(10f, 600, OverclockedColors.TextMuted))
                Text(time, style = sans(30f, 800, Color.White))
                lockScreenWidgets.take(3).forEach { widget ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(11.dp))
                            .background(Color(0xF0121116), RoundedCornerShape(11.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(lockWidgetIcon(widget.type, widget.target), contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(widget.label, style = sans(10.5f, 700, OverclockedColors.TextPrimary), maxLines = 1)
                    }
                }
                if (lockScreenWidgets.size > 3) {
                    Text("+${lockScreenWidgets.size - 3} more", style = sans(9.5f, 600, OverclockedColors.TextMuted))
                }
                if (lockScreenWidgets.isEmpty()) {
                    Text("Clock and date only", style = sans(10f, 600, OverclockedColors.TextMuted))
                }
            }
        }
    }
}

/**
 * The six lock-screen widget options, identical (ids, labels,
 * targets) to the lists in SettingsScreen and LockScreenActivity so
 * a widget added from any picker is the same widget. Kept as a
 * private copy here because both of those are file-private in the
 * same package; keep all three lists identical when adding a type.
 */
private fun redoLockWidgetOptions(): List<Pair<HomeWidget, String>> = listOf(
    HomeWidget(id = "lock-hero", type = HomeWidgetType.HERO, label = "Now Playing", target = "", position = 0) to "Now Playing",
    HomeWidget(id = "lock-jump", type = HomeWidgetType.JUMP_BACK_IN, label = "Jump back in", target = "", position = 1) to "Jump back in",
    HomeWidget(id = "lock-playtime", type = HomeWidgetType.PLAYTIME, label = "Playtime", target = "", position = 2) to "Playtime",
    HomeWidget(id = "lock-battery", type = HomeWidgetType.BATTERY_FORECAST, label = "Battery forecast", target = "", position = 3) to "Battery forecast",
    HomeWidget(id = "lock-storage", type = HomeWidgetType.STAT, label = "Storage", target = "storage", position = 4) to "Storage",
    HomeWidget(id = "lock-games", type = HomeWidgetType.STAT, label = "Games in library", target = "games", position = 5) to "Games in library"
)
