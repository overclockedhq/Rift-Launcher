package com.overclocked.launcher.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.data.DeviceSnapshot
import com.overclocked.launcher.data.DeviceInfo
import com.overclocked.launcher.data.LauncherRepository
import com.overclocked.launcher.data.RiftRadio
import com.overclocked.launcher.data.RiftToastBus
import com.overclocked.launcher.data.RiftToastKind
import com.overclocked.launcher.data.RiftToastTarget
import com.overclocked.launcher.data.RunningState
import com.overclocked.launcher.data.TesterReport
import com.overclocked.launcher.controlcenter.mono
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.flowOf
import com.overclocked.launcher.data.formatGb
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.TileBorder

/**
 * v0.3.5 About page: launcher version from the build (updates itself each
 * release) plus a device info card and a Copy button for bug reports.
 * [preview] lets render tests pin a known snapshot.
 */
@Composable
fun AboutCard(
    modifier: Modifier = Modifier,
    preview: DeviceSnapshot? = null,
    uiScale: Float = 1f,
    focusOutlineLabel: String = "Full outline",
    repository: LauncherRepository? = null,
) {
    val context = LocalContext.current
    val info = preview ?: remember { DeviceInfo.snapshot(context) }
    val accent = LocalAccentColor.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = GlassFill),
            border = TileBorder,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("RIFT", style = sans(11f, 800, accent))
                Spacer(Modifier.height(4.dp))
                Text(
                    "Version ${info.launcherVersion}",
                    style = riftTitle(20f, 800, OverclockedColors.TextPrimary)
                )
                Text(
                    "Build ${info.launcherCode}",
                    style = sans(13f, 600, OverclockedColors.TextMuted)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Rift by Overclocked. Gaming launcher for Android handhelds.",
                    style = sans(13.5f, 600, OverclockedColors.TextMuted)
                )
                Spacer(Modifier.height(10.dp))
                Text("CREDITS", style = sans(11f, 800, accent))
                Spacer(Modifier.height(4.dp))
                InfoRow("Live wallpapers", "Simon Vu")
            }
        }
        Card(
            colors = CardDefaults.cardColors(containerColor = GlassFill),
            border = TileBorder,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("THIS DEVICE", style = sans(11f, 800, accent))
                Spacer(Modifier.height(6.dp))
                Text(info.deviceName, style = riftTitle(18f, 800, OverclockedColors.TextPrimary))
                Spacer(Modifier.height(10.dp))
                InfoRow("Chip", info.chip)
                InfoRow("GPU", info.gpu ?: "Unknown")
                InfoRow("RAM", formatGb(info.ramTotalBytes))
                InfoRow("Storage", "${formatGb(info.storageFreeBytes)} free of ${formatGb(info.storageTotalBytes)}")
                InfoRow("Android", "${info.androidRelease} (API ${info.sdk})")
                InfoRow("Screen", "${info.screenWidth} x ${info.screenHeight}")
                Spacer(Modifier.height(12.dp))
                Text(
                    "Copy info for bug reports",
                    style = sans(13.5f, 800, accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { copyDeviceInfo(context, info) }
                        .padding(top = 4.dp, bottom = 2.dp)
                )
            }
        }
        TesterReportCard(accent, uiScale, focusOutlineLabel, repository)
    }
}

/**
 * Thor tester report (0.5.8, mockup is the spec): one tap copies
 * everything needed to reproduce a dual-screen issue — Rift
 * build, device, Android version, displays detected,
 * dual-screen mode, Radio + Resume state — ready to paste in
 * Discord. The preview shows the exact clipboard text first;
 * the report never includes game titles, ROM paths, usernames,
 * or files.
 */
@Composable
private fun TesterReportCard(
    accent: Color,
    uiScale: Float,
    focusOutlineLabel: String,
    repository: LauncherRepository?,
) {
    val context = LocalContext.current
    val loFi by RiftRadio.loFiFlow(context)
        .collectAsState(initial = RiftRadio.DEFAULT_LOFI)
    val session by (repository?.activeSession
        ?: flowOf(null)).collectAsState(initial = null)
    var showPreview by remember { mutableStateOf(false) }
    val resumeLine = remember(session) {
        val s = session
        when {
            s == null || repository == null -> "no game running"
            else -> when (repository.runningStateFor(s)) {
                RunningState.ALIVE -> "game running (cracks shown)"
                RunningState.DEAD -> "no game running"
                RunningState.UNKNOWN -> "session tracked, state unknown"
            }
        }
    }
    val report = remember(uiScale, focusOutlineLabel, loFi, resumeLine) {
        TesterReport.build(
            context, uiScale, focusOutlineLabel, (loFi * 100).toInt(), resumeLine
        )
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = GlassFill),
        border = TileBorder,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("THOR TESTER REPORT", style = sans(11f, 800, accent))
            Spacer(Modifier.height(6.dp))
            Text(
                "One tap copies everything Chris needs to reproduce a dual-screen issue: Rift build, device, Android version, displays detected, dual-screen mode, Radio + Resume state. Paste it in Discord with what you did.",
                style = sans(13.5f, 600, OverclockedColors.TextMuted)
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Copy report",
                    style = sans(13.5f, 800, Color.White),
                    modifier = Modifier
                        .background(accent, RoundedCornerShape(999.dp))
                        .clickable { showPreview = true }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
                Text(
                    "Share…",
                    style = sans(13.5f, 800, OverclockedColors.TextPrimary),
                    modifier = Modifier
                        .border(TileBorder, RoundedCornerShape(999.dp))
                        .clickable { showPreview = true }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "What it never includes: no game titles, no ROM paths, no usernames, no files. Just device + Rift state.",
                style = sans(12.5f, 600, OverclockedColors.TextMuted)
            )
        }
    }
    if (showPreview) {
        AlertDialog(
            onDismissRequest = { showPreview = false },
            title = { Text("Report preview", style = sans(16f, 800, OverclockedColors.TextPrimary)) },
            text = {
                Column {
                    Text(
                        "Exactly what lands on the clipboard:",
                        style = sans(12.5f, 600, OverclockedColors.TextMuted)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        report,
                        style = mono(11f, 600, OverclockedColors.TextPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
                            .padding(12.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Rift tester report", report))
                    RiftToastBus.enqueue(
                        kind = RiftToastKind.TESTER_REPORT,
                        kicker = "TESTER REPORT",
                        title = "Tester report copied",
                        body = "Paste it in #thor-testing with a screenshot",
                        target = RiftToastTarget.DiscordApp,
                    )
                    showPreview = false
                }) { Text("Copy") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(android.content.Intent.EXTRA_TEXT, report)
                        }
                        runCatching {
                            context.startActivity(
                                android.content.Intent.createChooser(send, "Share tester report")
                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                        showPreview = false
                    }) { Text("Share…") }
                    TextButton(onClick = { showPreview = false }) { Text("Close") }
                }
            },
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = sans(13f, 600, OverclockedColors.TextMuted), modifier = Modifier.weight(0.38f))
        Text(value, style = sans(13.5f, 700, OverclockedColors.TextPrimary), modifier = Modifier.weight(0.62f))
    }
}

private fun copyDeviceInfo(context: Context, info: DeviceSnapshot) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Rift device info", info.copyable()))
    Toast.makeText(context, "Copied device info", Toast.LENGTH_SHORT).show()
}
