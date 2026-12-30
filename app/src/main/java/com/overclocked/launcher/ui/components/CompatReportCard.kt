package com.overclocked.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.CompatReports
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.focusOutline
import kotlinx.coroutines.delay

@Composable
fun CompatReportHost(
    onPickDriverFolder: () -> Unit,
    onPickConfigFolder: (String) -> Unit,
    onOpenNexusSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val prompt by CompatReports.prompt.collectAsState()
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        CompatReports.init(context)
        CompatReports.flush(context)
    }
    when (val p = prompt) {
        CompatReports.Prompt.Hidden -> Unit
        is CompatReports.Prompt.Status -> {
            StatusCard(p.message, modifier)
            LaunchedEffect(p.message) {
                delay(2200)
                CompatReports.dismiss()
            }
        }
        is CompatReports.Prompt.SignIn -> SignInCard(p.game, onOpenNexusSignIn, modifier)
        is CompatReports.Prompt.Ask -> AskCard(p.prepared, onPickDriverFolder, onPickConfigFolder, modifier)
    }
}

@Composable
private fun AskCard(
    prepared: CompatReports.Prepared,
    onPickDriverFolder: () -> Unit,
    onPickConfigFolder: (String) -> Unit,
    modifier: Modifier,
) {
    val accent = LocalAccentColor.current
    val context = LocalContext.current
    var details by remember { mutableStateOf(false) }
    var driverOpen by remember { mutableStateOf(false) }
    var driver by remember(prepared.driver) { mutableStateOf(prepared.driver) }
    var pendingRating by remember { mutableStateOf<String?>(null) }
    var manualFps by remember { mutableStateOf("") }
    val first = remember { FocusRequester() }
    LaunchedEffect(prepared.draft.gameId) { runCatching { first.requestFocus() } }
    LaunchedEffect(pendingRating, driver) {
        val rating = pendingRating ?: return@LaunchedEffect
        delay(4000)
        if (pendingRating == rating) {
            CompatReports.submit(context, prepared, rating, driver, manualFps.toDoubleOrNull())
            pendingRating = null
        }
    }
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier
                .padding(16.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(OverclockedColors.CardElevated)
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text("How did ${prepared.draft.game} run?", style = sans(18f, 800, OverclockedColors.TextPrimary))
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("Perfect", "Playable", "Ingame", "Broken").forEachIndexed { i, rating ->
                    RatingChip(
                        label = rating,
                        selected = pendingRating == rating,
                        accent = accent,
                        modifier = if (i == 0) Modifier.focusRequester(first) else Modifier,
                    ) { pendingRating = rating }
                }
            }
            if (pendingRating != null) {
                Spacer(Modifier.height(8.dp))
                Text("Sending ${pendingRating}. Tap Undo to keep editing.", style = sans(12f, 600, OverclockedColors.TextMuted))
                Text("Undo", style = sans(13f, 700, accent), modifier = Modifier.clickable { pendingRating = null }.padding(top = 4.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text("Driver: $driver", style = sans(13f, 700, OverclockedColors.TextPrimary), modifier = Modifier.clickable { driverOpen = !driverOpen })
            if (driverOpen) {
                prepared.driverChoices.forEach { choice ->
                    Text(
                        choice,
                        style = sans(13f, 600, if (choice == driver) accent else OverclockedColors.TextMuted),
                        modifier = Modifier.fillMaxWidth().clickable {
                            driver = if (choice == "Other") driver else choice
                            driverOpen = false
                        }.padding(vertical = 6.dp).focusOutline(),
                    )
                }
                Text("Link a driver folder", style = sans(13f, 700, accent), modifier = Modifier.clickable { onPickDriverFolder() }.padding(vertical = 6.dp))
            }
            prepared.needsFolder?.let { kind ->
                Text(
                    if (kind == "ppsspp") "Grant the PPSSPP folder to read settings" else "Grant the Azahar folder to read settings",
                    style = sans(12f, 700, accent),
                    modifier = Modifier.clickable { onPickConfigFolder(kind) }.padding(top = 6.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(if (details) "Hide details" else "Details sent", style = sans(13f, 700, accent), modifier = Modifier.clickable { details = !details })
            if (details) {
                DetailLine("Game", prepared.draft.game)
                DetailLine("Device", prepared.device)
                DetailLine("SoC", prepared.soc)
                DetailLine("RAM", prepared.ram)
                DetailLine("GPU", prepared.gpu)
                DetailLine("OS", prepared.os)
                DetailLine("Emulator", prepared.siteEmulator)
                DetailLine("Version", prepared.version)
                DetailLine("Session", "${prepared.draft.sessionMinutes} min")
                val fps = prepared.fpsAvg?.let { "avg $it, peak ${prepared.fpsPeak}, low ${prepared.fpsLow}" }
                DetailLine("FPS", fps ?: "Not recorded on this device")
                prepared.settings.forEach { (k, v) -> DetailLine(k, v) }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Not now", style = sans(13f, 700, OverclockedColors.TextMuted), modifier = Modifier.clickable { CompatReports.dismiss() }.focusable().focusOutline())
                Text("Don't ask again", style = sans(13f, 700, OverclockedColors.TextMuted), modifier = Modifier.clickable {
                    CompatReports.dontAskAgain(context)
                }.focusable().focusOutline())
            }
        }
    }
}

@Composable
private fun RatingChip(label: String, selected: Boolean, accent: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(
        label,
        style = sans(12f, 800, if (selected) Color.White else OverclockedColors.TextPrimary),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent else Color.White.copy(alpha = 0.06f))
            .clickable { onClick() }
            .focusable()
            .focusOutline()
            .padding(horizontal = 10.dp, vertical = 8.dp),
    )
}

@Composable
private fun DetailLine(label: String, value: String) {
    if (value.isBlank()) return
    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Text(label, style = sans(12f, 700, OverclockedColors.TextMuted), modifier = Modifier.width(88.dp))
        Text(value, style = sans(12f, 600, OverclockedColors.TextPrimary))
    }
}

@Composable
private fun SignInCard(game: String, onOpenNexusSignIn: () -> Unit, modifier: Modifier) {
    val accent = LocalAccentColor.current
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier.padding(16.dp).widthIn(max = 480.dp).fillMaxWidth()
                .clip(RoundedCornerShape(18.dp)).background(OverclockedColors.CardElevated).padding(16.dp),
        ) {
            Text("Sign in to Nexus to report how $game ran", style = sans(16f, 800, OverclockedColors.TextPrimary))
            Spacer(Modifier.height(10.dp))
            Text("Sign in to Nexus", style = sans(14f, 800, accent), modifier = Modifier.clickable { onOpenNexusSignIn() })
            Spacer(Modifier.height(8.dp))
            Text("Not now", style = sans(13f, 700, OverclockedColors.TextMuted), modifier = Modifier.clickable { CompatReports.dismiss() })
        }
    }
}

@Composable
private fun StatusCard(message: String, modifier: Modifier) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        Text(
            message,
            style = sans(14f, 700, OverclockedColors.TextPrimary),
            modifier = Modifier.padding(16.dp).clip(RoundedCornerShape(14.dp)).background(OverclockedColors.CardElevated).padding(14.dp),
        )
    }
}
