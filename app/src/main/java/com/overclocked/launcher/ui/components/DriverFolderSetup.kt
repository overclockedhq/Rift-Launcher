package com.overclocked.launcher.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.data.DriverFolders
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.readableOn
import com.overclocked.launcher.ui.theme.tileCardColor
import com.overclocked.launcher.ui.theme.TileBorder

/**
 * Optional setup item for GPU driver folders. Skipping it leaves
 * Rift on the default Drivers folder.
 */
@Composable
fun SetupDriverFolderCard() {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    var linked by remember { mutableStateOf(DriverFolders.linked(context)) }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    val defaultLabel = remember { DriverFolders.defaultLocationLabel(context) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            DriverFolders.takeRead(context, uri)
            DriverFolders.addLinked(context, uri.toString(), writable = false)
            linked = DriverFolders.linked(context)
            pendingUri = uri
        }
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = tileCardColor()),
        border = TileBorder,
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Driver folder",
                    style = com.overclocked.launcher.controlcenter.riftTitle(22f, 800, OverclockedColors.TextPrimary),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    if (linked.isEmpty()) "Optional" else "Linked",
                    style = OverclockedTypography.labelMedium,
                    color = if (linked.isEmpty()) OverclockedColors.TextMuted else OverclockedColors.Ok,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Skip this and Rift keeps using $defaultLabel. You can link an existing folder of driver zips instead. Linking does not move files.",
                style = OverclockedTypography.bodyMedium,
                color = OverclockedColors.TextMuted,
            )
            if (linked.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                linked.forEach { folder ->
                    Text(
                        DriverFolders.folderLabel(folder.uri),
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextPrimary,
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = { picker.launch(null) },
                colors = ButtonDefaults.buttonColors(containerColor = accent),
            ) {
                Text(
                    if (linked.isEmpty()) "Link a driver folder" else "Link another folder",
                    color = accent.readableOn(),
                    style = OverclockedTypography.labelLarge,
                )
            }
            pendingUri?.let { uri ->
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    "Save new drivers here?",
                    style = OverclockedTypography.labelLarge,
                    color = OverclockedColors.TextPrimary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val ok = DriverFolders.takeWrite(context, uri)
                            if (ok) {
                                DriverFolders.markWritable(context, uri.toString(), true)
                                DriverFolders.setDownloadDest(context, uri.toString())
                            }
                            pendingUri = null
                            linked = DriverFolders.linked(context)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                    ) {
                        Text("Save new drivers here", color = accent.readableOn(), style = OverclockedTypography.labelLarge)
                    }
                    Button(
                        onClick = { pendingUri = null },
                        colors = ButtonDefaults.buttonColors(containerColor = OverclockedColors.CardElevated),
                    ) {
                        Text("Keep default folder", color = OverclockedColors.TextPrimary, style = OverclockedTypography.labelLarge)
                    }
                }
            }
        }
    }
}
