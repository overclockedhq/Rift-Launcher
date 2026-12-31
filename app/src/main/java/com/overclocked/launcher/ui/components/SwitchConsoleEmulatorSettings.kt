package com.overclocked.launcher.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.DefaultEmulators
import com.overclocked.launcher.data.FocusOutlineStyle
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.InstalledApp
import com.overclocked.launcher.data.Switch2Support
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalFocusOutlineStyle
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.focusOutline

@Composable
fun SwitchConsoleEmulatorSettings(
    installedApps: List<InstalledApp>,
    consoleDefaults: Map<String, String>,
    onSwitchDefault: (String) -> Unit,
    onSwitch2Default: (String) -> Unit,
    onBothDefault: (String) -> Unit,
    onClearBoth: () -> Unit,
    onOpenDownloads: () -> Unit,
    settingsChrome: Boolean = false,
    titleStylePrimary: Boolean = false,
) {
    val switchChoices = rememberInstalledEmulatorChoices(GameSystem.SWITCH, installedApps)
    val switch2Choices = rememberInstalledEmulatorChoices(GameSystem.SWITCH, installedApps, hubLabel = "Switch 2")
    val bothChoices = rememberBothSwitchEmulatorChoices(installedApps)
    val shared = DefaultEmulators.sharedSwitchDefault(consoleDefaults)
    val sharedOn = !shared.isNullOrBlank()
    val switchSelected = DefaultEmulators.resolveSaved(
        consoleDefaults[GameSystem.SWITCH.name], switchChoices, GameSystem.SWITCH.defaultEmulator,
    ) ?: GameSystem.SWITCH.defaultEmulator
    val switch2Selected = DefaultEmulators.resolveSaved(
        consoleDefaults[Switch2Support.DEFAULT_KEY], switch2Choices, Switch2Support.BUILT_IN_DEFAULT,
    ) ?: Switch2Support.BUILT_IN_DEFAULT
    val bothSelected = DefaultEmulators.resolveSaved(
        shared, bothChoices, Switch2Support.BUILT_IN_DEFAULT,
    ).orEmpty()
    val titleColor = if (titleStylePrimary) OverclockedColors.TextPrimary else OverclockedColors.TextMuted
    val titleSize = if (titleStylePrimary) 16f else 12f
    val overridden = "Overridden by the shared Switch emulator."

    Column(Modifier.fillMaxWidth()) {
        Text("One emulator for Switch and Switch 2", style = sans(titleSize, 800, titleColor))
        Text(
            "When set, every Switch and Switch 2 game uses this emulator.",
            style = sans(12f, 500, OverclockedColors.TextMuted),
        )
        Spacer(Modifier.height(6.dp))
        DefaultEmulatorChoiceList(
            system = GameSystem.SWITCH,
            choices = bothChoices,
            selected = if (sharedOn) bothSelected else "",
            onSelect = onBothDefault,
            onOpenDownloads = onOpenDownloads,
            settingsChrome = settingsChrome,
            emptyLabel = "Switch and Switch 2",
        )
        if (sharedOn) {
            Spacer(Modifier.height(8.dp))
            ClearSharedSwitchDefault(settingsChrome = settingsChrome, onClear = onClearBoth)
        }
        Spacer(Modifier.height(10.dp))
        Text("Switch default emulator", style = sans(titleSize, 800, titleColor))
        Spacer(Modifier.height(6.dp))
        DefaultEmulatorChoiceList(
            system = GameSystem.SWITCH,
            choices = switchChoices,
            selected = switchSelected,
            onSelect = onSwitchDefault,
            onOpenDownloads = onOpenDownloads,
            settingsChrome = settingsChrome,
            enabled = !sharedOn,
            overriddenNote = if (sharedOn) overridden else null,
        )
        Spacer(Modifier.height(10.dp))
        Text("Switch 2 default emulator", style = sans(titleSize, 800, titleColor))
        Spacer(Modifier.height(6.dp))
        DefaultEmulatorChoiceList(
            system = GameSystem.SWITCH,
            choices = switch2Choices,
            selected = switch2Selected,
            onSelect = onSwitch2Default,
            onOpenDownloads = onOpenDownloads,
            settingsChrome = settingsChrome,
            emptyLabel = "Switch 2",
            enabled = !sharedOn,
            overriddenNote = if (sharedOn) overridden else null,
        )
    }
}

@Composable
private fun ClearSharedSwitchDefault(
    settingsChrome: Boolean,
    onClear: () -> Unit,
) {
    val accent = LocalAccentColor.current
    var focused by remember { mutableStateOf(false) }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalFocusOutlineStyle provides FocusOutlineStyle.CORNERS,
    ) {
        Text(
            "Use separate Switch and Switch 2 defaults",
            style = sans(13f, 700, accent),
            modifier = Modifier
                .onFocusChanged { focused = it.hasFocus }
                .then(
                    if (settingsChrome) {
                        Modifier.drawBehind {
                            if (focused) drawRect(accent, size = androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height))
                        }
                    } else Modifier
                )
                .focusOutline(cornerRadius = 8.dp, outset = 3.dp)
                .clickable(onClick = onClear)
                .padding(horizontal = 8.dp, vertical = 6.dp),
        )
    }
}
