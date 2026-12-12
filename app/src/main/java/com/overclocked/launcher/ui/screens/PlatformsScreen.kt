package com.overclocked.launcher.ui.screens

import androidx.activity.compose.BackHandler
import com.overclocked.launcher.ui.theme.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.RomScanner
import com.overclocked.launcher.ui.components.Kicker
import com.overclocked.launcher.ui.components.PillButton
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.readableOn

/**
 * Platforms management screen (v0.1.6, Cocoon-style): every platform
 * the launcher supports (the ES-DE set plus Steam / PC), with its
 * link state and its ROM folders.
 *
 * - A platform can be added directly: tap an unlinked platform and
 *   pick its ROM folder — no parent folder needed.
 * - A platform's folders live anywhere the system folder picker can
 *   reach (internal storage, SD card, external SSD), not only inside
 *   the one big parent ROM folder.
 * - Multiple folders per platform: a platform draws games from every
 *   folder linked to it (e.g. some GameCube ROMs on internal storage,
 *   the rest on the SD card).
 * - Removing or changing a folder updates the Games tab on the next
 *   rescan; a platform with no games anywhere stops showing there
 *   (existing rule).
 * - Steam / PC has no ROM folder — it opens DroidDeck.
 */
@Composable
fun PlatformsScreen(
    romFolders: Map<String, List<String>>,
    parentRomFolder: String?,
    parentMatchedSystems: Set<String>,
    parentMatchedFolders: Map<String, String> = emptyMap(),
    games: List<GameEntry>,
    onAddFolder: (GameSystem) -> Unit,
    onReplaceFolder: (GameSystem, String) -> Unit,
    onRemoveFolder: (GameSystem, String) -> Unit,
    onOpenDroidDeck: () -> Unit,
    onBack: () -> Unit,
    bottomClearance: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    var expanded by remember { mutableStateOf<Set<String>>(emptySet()) }

    BackHandler(enabled = true) { onBack() }

    val systems = GameSystem.romSystems + GameSystem.PC

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                "‹ Back",
                style = OverclockedTypography.titleMedium,
                color = accent,
                modifier = Modifier.clickable(onClick = onBack)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Kicker("Platforms")
            Text(
                "Platforms",
                style = OverclockedTypography.titleLarge,
                color = OverclockedColors.TextPrimary
            )
            Text(
                "Which systems are linked and where their games live. Folders can be anywhere. Internal storage, SD card, or an external SSD.",
                style = OverclockedTypography.bodyMedium,
                color = OverclockedColors.TextMuted
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        if (parentRomFolder != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = com.overclocked.launcher.ui.theme.tileCardColor()), border = com.overclocked.launcher.ui.theme.TileBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Parent ROM folder",
                            style = OverclockedTypography.titleMedium,
                            color = OverclockedColors.TextPrimary
                        )
                        Text(
                            "${RomScanner.folderDisplayName(parentRomFolder)} · ${parentMatchedSystems.size} system folder(s) matched",
                            style = OverclockedTypography.bodyMedium,
                            color = OverclockedColors.TextMuted
                        )
                        Text(
                            "Folders matched from the parent are marked below. Unlink the parent folder from Settings → ROM folders.",
                            style = OverclockedTypography.bodyMedium,
                            color = OverclockedColors.TextMuted
                        )
                    }
                }
            }
        }

        items(systems, key = { it.name }, contentType = { "system" }) { system ->
            val folders = romFolders[system.name].orEmpty()
            val gameCount = games.count { it.system == system }
            val isExpanded = system.name in expanded
            Card(
                colors = CardDefaults.cardColors(containerColor = com.overclocked.launcher.ui.theme.tileCardColor()), border = com.overclocked.launcher.ui.theme.TileBorder,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                expanded = if (isExpanded) expanded - system.name
                                else expanded + system.name
                            },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                system.label,
                                style = OverclockedTypography.titleMedium,
                                color = OverclockedColors.TextPrimary
                            )
                            Text(
                                if (system == GameSystem.PC) {
                                    "Opens DroidDeck. No ROM folder needed"
                                } else if (folders.isEmpty()) {
                                    "Not linked. Tap to add a folder"
                                } else {
                                    "${folders.size} folder${if (folders.size == 1) "" else "s"} · $gameCount game${if (gameCount == 1) "" else "s"}"
                                },
                                style = OverclockedTypography.bodyMedium,
                                color = OverclockedColors.TextMuted
                            )
                        }
                        Text(
                            if (system == GameSystem.PC) "›" else if (isExpanded) "▾" else "▸",
                            style = OverclockedTypography.titleMedium,
                            color = OverclockedColors.TextMuted
                        )
                    }
                    if (system == GameSystem.PC) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = onOpenDroidDeck,
                            colors = ButtonDefaults.buttonColors(containerColor = accent)
                        ) {
                            Text("Open DroidDeck", color = accent.readableOn(), style = OverclockedTypography.labelLarge)
                        }
                    } else if (isExpanded) {
                        Spacer(modifier = Modifier.height(12.dp))
                        if (folders.isEmpty()) {
                            Text(
                                "No folder linked yet.",
                                style = OverclockedTypography.bodyMedium,
                                color = OverclockedColors.TextMuted
                            )
                        }
                        folders.forEach { folderUri ->
                            val fromParent = parentMatchedFolders[system.name] == folderUri
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        RomScanner.folderDisplayName(folderUri),
                                        style = OverclockedTypography.bodyLarge,
                                        color = OverclockedColors.TextPrimary
                                    )
                                    if (fromParent) {
                                        Text(
                                            "From parent folder",
                                            style = OverclockedTypography.bodyMedium,
                                            color = OverclockedColors.TextMuted
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PillButton(
                                        text = "Change",
                                        onClick = { onReplaceFolder(system, folderUri) },
                                        textColor = accent
                                    )
                                    PillButton(
                                        text = "Remove",
                                        onClick = { onRemoveFolder(system, folderUri) },
                                        textColor = OverclockedColors.Bad
                                    )
                                }
                            }
                        }
                        Button(
                            onClick = { onAddFolder(system) },
                            colors = ButtonDefaults.buttonColors(containerColor = accent)
                        ) {
                            Text(
                                if (folders.isEmpty()) "Link a folder" else "Add another folder",
                                color = accent.readableOn(),
                                style = OverclockedTypography.labelLarge
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(bottomClearance + 24.dp))
        }
    }
}
