package com.overclocked.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke

import androidx.compose.ui.window.DialogProperties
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.data.ControllerType
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.HomeWidget
import com.overclocked.launcher.data.HomeWidgetType
import com.overclocked.launcher.data.InstalledApp
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.focusOutline

private enum class PickerStep { MAIN, GAME, APP, HERO }

/**
 * Add-widgets picker (v0.1.3): the way back for anything removed from
 * the home screen. Opened from the home-item options menu ("Add
 * widget…") or by pressing Y on a connected controller while on the
 * home screen (see MainActivity — the Y handler is activity-level key
 * handling, untested on real hardware; the long-press route is the
 * reliable one).
 *
 * Offers every home item: Clock, Photo, pinned Game, pinned App,
 * Playtime, the stats strip (storage / games), the Battery widget,
 * and the drive-mode card. Items already on the home screen show as
 * "Already on home" and cannot be added twice.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddWidgetPickerSheet(
    games: List<GameEntry>,
    apps: List<InstalledApp>,
    widgets: List<HomeWidget>,
    statsStripVisible: Boolean,
    hiddenStats: Set<String> = emptySet(),
    statOrder: List<String> = listOf("storage", "games"),
    driveModeVisible: Boolean = true,
    controllerType: ControllerType = ControllerType.XBOX_360,
    onAddClock: () -> Unit,
    onPickPhoto: () -> Unit,
    onAddGame: (GameEntry) -> Unit,
    // Hero widget (v0.1.8, item 12a): the Now Playing hero card for
    // one game — a widget on the unified home since v0.1.12.
    onAddHero: (GameEntry) -> Unit = {},
    // v0.1.12, item 1: the Showroom signature elements as widgets.
    onAddDeviceVisual: () -> Unit = {},
    onAddJumpBackIn: () -> Unit = {},
    onAddApp: (InstalledApp) -> Unit,
    onAddPlaytime: () -> Unit,
    onAddStatsStrip: () -> Unit,
    onAddDriveModes: () -> Unit = {},
    onAddQuickSettings: () -> Unit = {},
    onAddBattery: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val accent = LocalAccentColor.current
    var step by remember { mutableStateOf(PickerStep.MAIN) }
    val hasClock = widgets.any { it.type == HomeWidgetType.CLOCK }
    val hasPlaytime = widgets.any { it.type == HomeWidgetType.PLAYTIME }
    val hasDriveModes = widgets.any { it.type == HomeWidgetType.DRIVE_MODES }
    // v0.3.1: a stat is "on home" if it is in the visible strip or a free STAT widget.
    fun statOnHome(stat: String) =
        (statsStripVisible && stat in statOrder && stat !in hiddenStats) ||
            widgets.any { it.type == HomeWidgetType.STAT && it.target == stat }
    val hasQuickSettings = widgets.any { it.type == HomeWidgetType.QUICK_SETTINGS }
    val hasDeviceVisual = widgets.any { it.type == HomeWidgetType.DEVICE_VISUAL }
    val hasJumpBackIn = widgets.any { it.type == HomeWidgetType.JUMP_BACK_IN }
    val hasFavorites = widgets.any { it.type == HomeWidgetType.FAVORITES }

    // v0.2.3, bug 45: a centered pop-up (the folder-menu pattern)
    // replaces the bottom sheet — dark Card, 92% wide, max 560 × 600dp,
    // scrollable. Signature unchanged, so the call site is unaffected.
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
      Card(
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .widthIn(max = 560.dp)
            .heightIn(max = 600.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = SheetGlass), border = androidx.compose.foundation.BorderStroke(1.dp, com.overclocked.launcher.ui.theme.LocalAccentColor.current.copy(alpha = 0.34f))
      ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Kicker("Add to home")
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = when (step) {
                    PickerStep.MAIN -> "Add a widget to the home screen"
                    PickerStep.GAME -> "Pick a game to pin"
                    PickerStep.HERO -> "Pick a game for the hero card"
                    PickerStep.APP -> "Pick an app to pin"
                },
                style = OverclockedTypography.titleLarge,
                color = OverclockedColors.TextPrimary
            )
            Text(
                "Long-press any home item to remove it. Press ${controllerType.topButton} on your controller to open this picker from the home screen.",
                style = OverclockedTypography.bodyMedium,
                color = OverclockedColors.TextMuted
            )
            Spacer(modifier = Modifier.height(16.dp))

            when (step) {
                PickerStep.MAIN -> {
                    PickerRow(
                        label = "Clock",
                        preview = PreviewKind.CLOCK,
                        subtext = "Live-ticking clock",
                        enabled = !hasClock,
                        disabledText = "Already on home",
                        onClick = { onAddClock(); onDismiss() }
                    )
                    PickerRow(
                        label = "Photo",
                        preview = PreviewKind.PHOTO,
                        subtext = "A picture from your storage",
                        enabled = true,
                        onClick = { onPickPhoto(); onDismiss() }
                    )
                    PickerRow(
                        label = "Game",
                        preview = PreviewKind.GAME,
                        subtext = "Pin a game from your library",
                        enabled = games.isNotEmpty(),
                        disabledText = if (games.isEmpty()) "No games. Link a ROM folder first" else null,
                        onClick = { step = PickerStep.GAME }
                    )
                    PickerRow(
                        label = "Hero",
                        preview = PreviewKind.HERO,
                        subtext = "Now Playing hero card for a game",
                        enabled = games.isNotEmpty(),
                        disabledText = if (games.isEmpty()) "No games. Link a ROM folder first" else null,
                        onClick = { step = PickerStep.HERO }
                    )
                    PickerRow(
                        label = "Device visual",
                        preview = PreviewKind.DEVICE,
                        subtext = "Your handheld's device visual. The Showroom look",
                        enabled = !hasDeviceVisual,
                        disabledText = "Already on home",
                        onClick = { onAddDeviceVisual(); onDismiss() }
                    )
                    PickerRow(
                        label = "Jump back in",
                        preview = PreviewKind.JUMP,
                        subtext = "Continue your most recently played game",
                        enabled = !hasJumpBackIn,
                        disabledText = "Already on home",
                        onClick = { onAddJumpBackIn(); onDismiss() }
                    )
                    PickerRow(
                        label = "App",
                        preview = PreviewKind.APPS,
                        subtext = "Pin an installed app",
                        enabled = apps.isNotEmpty(),
                        onClick = { step = PickerStep.APP }
                    )
                    PickerRow(
                        label = "Playtime",
                        preview = PreviewKind.PLAYTIME,
                        subtext = "Your most-played games and apps",
                        enabled = !hasPlaytime,
                        disabledText = "Already on home",
                        onClick = { onAddPlaytime(); onDismiss() }
                    )
                    PickerRow(
                        label = "Stats strip",
                        preview = PreviewKind.STATS,
                        subtext = "Storage · games count",
                        enabled = listOf("storage", "games").any { stat -> !statOnHome(stat) },
                        disabledText = "Already on home",
                        onClick = { onAddStatsStrip(); onDismiss() }
                    )
                    PickerRow(
                        label = "Battery",
                        preview = PreviewKind.BATTERY,
                        subtext = "Battery % and estimated hours left. Tap opens the battery sheet",
                        enabled = !statOnHome("battery"),
                        disabledText = "Already on home",
                        onClick = { onAddBattery(); onDismiss() }
                    )
                    PickerRow(
                        label = "Quick settings",
                        preview = PreviewKind.QUICK,
                        subtext = "Wi-Fi · Bluetooth · airplane. Tap opens the control center",
                        enabled = !hasQuickSettings,
                        disabledText = "Already on home",
                        onClick = { onAddQuickSettings(); onDismiss() }
                    )
                    PickerRow(
                        label = "Drive modes",
                        preview = PreviewKind.DRIVE,
                        subtext = "Chill · Balanced · Sport · Beast",
                        enabled = !driveModeVisible && !hasDriveModes,
                        disabledText = "Already on home",
                        onClick = { onAddDriveModes(); onDismiss() }
                    )
                }
                PickerStep.GAME -> {
                    val addable = games.filter { game ->
                        widgets.none { it.type == HomeWidgetType.GAME && it.target == game.id }
                    }
                    if (addable.isEmpty()) {
                        Text(
                            "Every game is already pinned.",
                            style = OverclockedTypography.bodyMedium,
                            color = OverclockedColors.TextMuted
                        )
                    } else {
                        addable.forEach { game ->
                            PickerRow(
                                label = game.title,
                                subtext = game.system.label,
                                enabled = true,
                                onClick = { onAddGame(game); onDismiss() }
                            )
                        }
                    }
                }
                PickerStep.HERO -> {
                    val addable = games.filter { game ->
                        widgets.none { it.type == HomeWidgetType.HERO && it.target == game.id }
                    }
                    if (addable.isEmpty()) {
                        Text(
                            "Every game already has a hero card.",
                            style = OverclockedTypography.bodyMedium,
                            color = OverclockedColors.TextMuted
                        )
                    } else {
                        addable.forEach { game ->
                            PickerRow(
                                label = game.title,
                                subtext = game.system.label,
                                enabled = true,
                                onClick = { onAddHero(game); onDismiss() }
                            )
                        }
                    }
                }
                PickerStep.APP -> {
                    val addable = apps.filter { app ->
                        widgets.none { it.type == HomeWidgetType.APP && it.target == app.packageName }
                    }
                    if (addable.isEmpty()) {
                        Text(
                            "Every app is already pinned.",
                            style = OverclockedTypography.bodyMedium,
                            color = OverclockedColors.TextMuted
                        )
                    } else {
                        addable.forEach { app ->
                            PickerRow(
                                label = app.label,
                                subtext = app.packageName,
                                enabled = true,
                                onClick = { onAddApp(app); onDismiss() }
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
      }
    }
}

/** One row in the picker: label + subtext, muted when it cannot be added. */
@Composable
private fun PickerRow(
    label: String,
    subtext: String,
    enabled: Boolean,
    disabledText: String? = null,
    preview: PreviewKind? = null,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .focusOutline(),
        colors = CardDefaults.cardColors(
            containerColor = if (enabled) OverclockedColors.CardElevated else OverclockedColors.Card
        ),
        onClick = { if (enabled) onClick() }
    ) {
      Row(
        modifier = Modifier.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        if (preview != null) {
            WidgetPreview(kind = preview, dimmed = !enabled)
            Spacer(modifier = Modifier.width(14.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = OverclockedTypography.bodyLarge,
                color = if (enabled) OverclockedColors.TextPrimary else OverclockedColors.TextMuted
            )
            Text(
                text = if (!enabled && disabledText != null) disabledText else subtext,
                style = OverclockedTypography.bodyMedium,
                color = OverclockedColors.TextMuted
            )
        }
      }
    }
}

/** Which small preview a picker row draws (v0.2.3, bug 45). */
internal enum class PreviewKind {
    CLOCK, PHOTO, GAME, HERO, DEVICE, JUMP, APPS, PLAYTIME, STATS, BATTERY, QUICK, DRIVE, GENERIC
}

/**
 * A small 56dp Compose-drawn preview of a widget, in house style
 * (dark tile, Overclocked pink accent) — v0.2.3, bug 45.
 */
@Composable
internal fun WidgetPreview(kind: PreviewKind, dimmed: Boolean = false) {
    val accent = LocalAccentColor.current
    val fg = OverclockedColors.TextPrimary
    val muted = OverclockedColors.TextMuted
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(OverclockedColors.CardElevated)
            .alpha(if (dimmed) 0.45f else 1f)
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
            val w = size.width
            val h = size.height
            val sw = 2.dp.toPx()
            val r = CornerRadius(4.dp.toPx())
            when (kind) {
                PreviewKind.CLOCK -> {
                    drawCircle(fg, radius = w * 0.42f, style = Stroke(sw))
                    drawLine(accent, Offset(w / 2, h / 2), Offset(w / 2, h * 0.22f), sw, StrokeCap.Round)
                    drawLine(fg, Offset(w / 2, h / 2), Offset(w * 0.72f, h / 2), sw, StrokeCap.Round)
                }
                PreviewKind.PHOTO -> {
                    drawRoundRect(muted, cornerRadius = r, style = Stroke(sw))
                    drawCircle(accent, radius = w * 0.1f, center = Offset(w * 0.3f, h * 0.3f))
                    val path = Path().apply {
                        moveTo(w * 0.1f, h * 0.85f); lineTo(w * 0.45f, h * 0.45f)
                        lineTo(w * 0.65f, h * 0.65f); lineTo(w * 0.9f, h * 0.4f)
                        lineTo(w * 0.9f, h * 0.85f); close()
                    }
                    drawPath(path, fg.copy(alpha = 0.7f))
                }
                PreviewKind.GAME -> {
                    drawRoundRect(accent.copy(alpha = 0.55f), cornerRadius = r)
                    drawRoundRect(fg, topLeft = Offset(w * 0.3f, h * 0.3f), size = Size(w * 0.4f, h * 0.4f), cornerRadius = r, style = Stroke(sw))
                }
                PreviewKind.HERO -> {
                    drawRoundRect(accent.copy(alpha = 0.55f), size = Size(w, h * 0.62f), cornerRadius = r)
                    drawRoundRect(fg, topLeft = Offset(0f, h * 0.75f), size = Size(w * 0.6f, h * 0.12f), cornerRadius = r)
                }
                PreviewKind.DEVICE -> {
                    drawRoundRect(fg, topLeft = Offset(0f, h * 0.25f), size = Size(w, h * 0.5f), cornerRadius = CornerRadius(h * 0.2f), style = Stroke(sw))
                    drawRoundRect(accent, topLeft = Offset(w * 0.3f, h * 0.33f), size = Size(w * 0.4f, h * 0.34f), cornerRadius = r)
                }
                PreviewKind.JUMP -> {
                    drawRoundRect(muted.copy(alpha = 0.5f), cornerRadius = r)
                    val path = Path().apply {
                        moveTo(w * 0.38f, h * 0.28f); lineTo(w * 0.72f, h * 0.5f)
                        lineTo(w * 0.38f, h * 0.72f); close()
                    }
                    drawPath(path, accent)
                }
                PreviewKind.APPS -> {
                    val c = w / 3f
                    for (i in 0 until 3) for (j in 0 until 3) {
                        drawRoundRect(
                            if (i == 1 && j == 1) accent else fg.copy(alpha = 0.7f),
                            topLeft = Offset(i * c + c * 0.15f, j * c + c * 0.15f),
                            size = Size(c * 0.7f, c * 0.7f), cornerRadius = r
                        )
                    }
                }
                PreviewKind.PLAYTIME -> {
                    listOf(0.9f, 0.6f, 0.35f).forEachIndexed { i, f ->
                        drawRoundRect(
                            if (i == 0) accent else fg.copy(alpha = 0.7f),
                            topLeft = Offset(0f, h * (0.12f + i * 0.3f)),
                            size = Size(w * f, h * 0.16f), cornerRadius = r
                        )
                    }
                }
                PreviewKind.STATS -> {
                    drawRoundRect(fg.copy(alpha = 0.7f), topLeft = Offset(0f, h * 0.3f), size = Size(w * 0.46f, h * 0.4f), cornerRadius = r)
                    drawRoundRect(accent, topLeft = Offset(w * 0.54f, h * 0.3f), size = Size(w * 0.46f, h * 0.4f), cornerRadius = r)
                }
                PreviewKind.BATTERY -> {
                    drawRoundRect(fg, topLeft = Offset(0f, h * 0.28f), size = Size(w * 0.86f, h * 0.44f), cornerRadius = r, style = Stroke(sw))
                    drawRect(fg, topLeft = Offset(w * 0.88f, h * 0.4f), size = Size(w * 0.1f, h * 0.2f))
                    drawRoundRect(OverclockedColors.Ok, topLeft = Offset(w * 0.07f, h * 0.36f), size = Size(w * 0.5f, h * 0.28f), cornerRadius = r)
                }
                PreviewKind.QUICK -> {
                    listOf(0.2f, 0.5f, 0.8f).forEachIndexed { i, x ->
                        drawCircle(if (i == 0) accent else fg.copy(alpha = 0.7f), radius = w * 0.13f, center = Offset(w * x, h / 2))
                    }
                }
                PreviewKind.DRIVE -> {
                    listOf(0.15f, 0.4f, 0.65f).forEachIndexed { i, y ->
                        drawRoundRect(
                            if (i == 1) accent else fg.copy(alpha = 0.7f),
                            topLeft = Offset(0f, h * y), size = Size(w, h * 0.18f),
                            cornerRadius = CornerRadius(h * 0.09f)
                        )
                    }
                }
                PreviewKind.GENERIC -> {
                    drawRoundRect(muted, cornerRadius = r, style = Stroke(sw))
                }
            }
        }
    }
}
