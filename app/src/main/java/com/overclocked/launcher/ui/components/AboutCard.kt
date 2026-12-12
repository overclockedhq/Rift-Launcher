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
fun AboutCard(modifier: Modifier = Modifier, preview: DeviceSnapshot? = null) {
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
