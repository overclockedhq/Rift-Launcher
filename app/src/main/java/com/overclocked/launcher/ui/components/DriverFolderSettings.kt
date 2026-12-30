package com.overclocked.launcher.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import com.overclocked.launcher.ui.theme.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.Alignment
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.data.DriverFolders
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.OverclockedTypography

@Composable
fun DriverFolderSettingsBlock() {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    val linked = remember(tick) { DriverFolders.linked(context) }
    val dest = remember(tick) { DriverFolders.downloadDest(context) }
    val defaultLabel = remember { DriverFolders.defaultLocationLabel(context) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            DriverFolders.takeRead(context, uri)
            DriverFolders.addLinked(context, uri.toString(), writable = false)
            pendingUri = uri
            tick++
        }
    }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(
            "Default driver folder: $defaultLabel",
            style = OverclockedTypography.bodySmall,
            color = OverclockedColors.TextMuted,
        )
        Text(
            "New downloads save to ${if (dest == null) "the default folder" else DriverFolders.folderLabel(dest)}.",
            style = OverclockedTypography.bodySmall,
            color = OverclockedColors.TextMuted,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
        )
        SettingsActionRow("Save new drivers to default folder", if (dest == null) "On" else "Use") {
            DriverFolders.setDownloadDest(context, null)
            notice = null
            tick++
        }
        linked.forEach { folder ->
            val label = DriverFolders.folderLabel(folder.uri)
            SettingsActionRow(
                title = label,
                trailing = if (dest == folder.uri) "Saving here" else "Save new drivers here",
            ) {
                val uri = Uri.parse(folder.uri)
                val ok = DriverFolders.takeWrite(context, uri)
                if (ok) {
                    DriverFolders.markWritable(context, folder.uri, true)
                    DriverFolders.setDownloadDest(context, folder.uri)
                    notice = null
                } else {
                    DriverFolders.setDownloadDest(context, null)
                    notice = "That folder is not writable. New drivers will save to the default folder."
                }
                tick++
            }
            SettingsActionRow("Unlink $label", "Unlink") {
                DriverFolders.unlink(context, folder.uri)
                tick++
            }
        }
        SettingsActionRow("Link a driver folder", "Pick folder") { picker.launch(null) }
        pendingUri?.let { uri ->
            Text(
                "Save new drivers in ${DriverFolders.folderLabel(uri.toString())}?",
                style = OverclockedTypography.bodyMedium,
                color = OverclockedColors.TextPrimary,
                modifier = Modifier.padding(top = 8.dp),
            )
            SettingsActionRow("Save new drivers here", "Choose") {
                val ok = DriverFolders.takeWrite(context, uri)
                if (ok) {
                    DriverFolders.markWritable(context, uri.toString(), true)
                    DriverFolders.setDownloadDest(context, uri.toString())
                    notice = null
                } else {
                    notice = "That folder is not writable. New drivers will save to the default folder."
                }
                pendingUri = null
                tick++
            }
            SettingsActionRow("Keep default folder", "Keep") {
                pendingUri = null
            }
        }
        notice?.let {
            Text(it, style = OverclockedTypography.bodySmall, color = OverclockedColors.Warn, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun SettingsActionRow(title: String, trailing: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextPrimary, modifier = Modifier.weight(1f))
        Text(trailing, style = OverclockedTypography.labelLarge, color = OverclockedColors.TextMuted)
    }
}
