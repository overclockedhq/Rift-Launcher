package com.overclocked.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.DefaultEmulatorChoice
import com.overclocked.launcher.data.DefaultEmulators
import com.overclocked.launcher.data.DownloadsHub
import com.overclocked.launcher.data.EmulatorCatalog
import com.overclocked.launcher.data.FocusOutlineStyle
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.InstalledApp
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalFocusOutlineStyle
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.isGlassTheme
import androidx.compose.runtime.staticCompositionLocalOf

val LocalOpenDownloadsForConsole = staticCompositionLocalOf<(GameSystem) -> Unit> { {} }

@Composable
fun rememberInstalledEmulatorChoices(
    system: GameSystem,
    installedApps: List<InstalledApp>,
    hubLabel: String? = null,
): List<DefaultEmulatorChoice> {
    val context = LocalContext.current
    val catalog by DownloadsHub.emulatorCatalog(context).collectAsState(initial = EmulatorCatalog.entries)
    val installed = remember(installedApps) { installedApps.map { it.packageName }.toSet() }
    return remember(system, catalog, installed, hubLabel) {
        DefaultEmulators.installedChoices(system, catalog, installed, hubLabel = hubLabel)
    }
}

@Composable
fun rememberBothSwitchEmulatorChoices(
    installedApps: List<InstalledApp>,
): List<DefaultEmulatorChoice> {
    val context = LocalContext.current
    val catalog by DownloadsHub.emulatorCatalog(context).collectAsState(initial = EmulatorCatalog.entries)
    val installed = remember(installedApps) { installedApps.map { it.packageName }.toSet() }
    return remember(catalog, installed) {
        DefaultEmulators.installedBothSwitchChoices(catalog, installed)
    }
}

@Composable
fun DefaultEmulatorChoiceList(
    system: GameSystem,
    choices: List<DefaultEmulatorChoice>,
    selected: String,
    onSelect: (String) -> Unit,
    onOpenDownloads: () -> Unit,
    settingsChrome: Boolean = false,
    emptyLabel: String = system.label,
    enabled: Boolean = true,
    overriddenNote: String? = null,
) {
    val accent = LocalAccentColor.current
    Column(Modifier.alpha(if (enabled) 1f else 0.45f)) {
        if (!overriddenNote.isNullOrBlank()) {
            Text(
                overriddenNote,
                style = sans(12f, 500, OverclockedColors.TextMuted),
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        if (choices.isEmpty()) {
            var focused by remember { mutableStateOf(false) }
            Column(
                Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.hasFocus }
                    .then(
                        if (settingsChrome) {
                            Modifier.drawBehind {
                                if (focused) drawRect(accent, size = androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height))
                            }
                        } else Modifier
                    )
                    .padding(vertical = 6.dp),
            ) {
                Text(
                    "No emulator installed for $emptyLabel.",
                    style = sans(13f, 600, OverclockedColors.TextMuted),
                )
                Spacer(Modifier.height(8.dp))
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalFocusOutlineStyle provides FocusOutlineStyle.CORNERS,
                ) {
                    Text(
                        "Open ${system.label} in Downloads",
                        style = sans(13f, 700, accent),
                        modifier = Modifier
                            .focusOutline(cornerRadius = 8.dp, outset = 3.dp)
                            .clickable(enabled = enabled, onClick = onOpenDownloads)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
            }
            return@Column
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Jan 1 crash hunt: catalog flow can re-emit while
            // this list is touch-scrolled / stick-navigated.
            // De-dupe and key rows by identity so a re-emit
            // cannot reshuffle focus state onto another row
            // or compose duplicate rows.
            choices.distinctBy { it.id to it.name }.forEach { choice ->
              key(choice.id, choice.name) {
                var focused by remember(choice.id) { mutableStateOf(false) }
                val on = choice.name.equals(selected, ignoreCase = true)
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalFocusOutlineStyle provides FocusOutlineStyle.CORNERS,
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focused = it.hasFocus }
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                when {
                                    on -> accent.copy(alpha = 0.22f)
                                    focused && isGlassTheme() -> Color.White.copy(alpha = 0.06f)
                                    else -> Color.Transparent
                                },
                            )
                            .drawBehind {
                                if (focused && settingsChrome && enabled) {
                                    drawRect(accent, size = androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height))
                                }
                            }
                            .focusOutline(cornerRadius = 12.dp, outset = 3.dp)
                            .clickable(enabled = enabled) { onSelect(choice.name) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (settingsChrome && focused) Spacer(Modifier.width(4.dp))
                        EmulatorLogoTile(
                            name = choice.name,
                            id = choice.id,
                            logoUrl = choice.logoUrl,
                            logoRes = choice.logoRes,
                            size = 28.dp,
                            corner = 8.dp,
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(choice.name, style = sans(14f, 700, if (on) accent else OverclockedColors.TextPrimary))
                            if (!choice.opensGame) {
                                Text(
                                    "Opens the emulator only. The game does not start.",
                                    style = sans(11f, 500, OverclockedColors.TextMuted),
                                )
                            }
                        }
                    }
                }
              }
            }
        }
    }
}
