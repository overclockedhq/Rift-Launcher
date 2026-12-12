package com.overclocked.launcher.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors

/**
 * v0.3.4: add a Steam / PC game to the Steam folder by hand. The Steam
 * App ID is optional; with one, GameNative / GameHub start that game
 * directly, without one the folder's front-end opens.
 */
@Composable
fun AddPcGameDialog(
    frontEnd: String,
    onAdd: (title: String, steamAppId: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalAccentColor.current
    var title by remember { mutableStateOf("") }
    var appId by remember { mutableStateOf("") }
    CenteredMenu(onDismiss = onDismiss, maxWidth = 560.dp) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = OverclockedColors.Card),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.34f))
        ) {
            Column(Modifier.padding(22.dp)) {
                Text("STEAM / PC", style = sans(11f, 800, accent))
                Spacer(Modifier.height(4.dp))
                Text("Add PC game", style = riftTitle(20f, 800, OverclockedColors.TextPrimary))
                Spacer(Modifier.height(6.dp))
                Text(
                    "Games you add with \"Add to home screen\" in GameNative or GameHub appear here on their own. " +
                        "Add any other game by name. With a Steam App ID it starts straight in $frontEnd.",
                    style = sans(12.5f, 500, OverclockedColors.TextMuted)
                )
                Spacer(Modifier.height(14.dp))
                StableTextField(value = title, onValueChange = { title = it }, label = "Game name")
                Spacer(Modifier.height(10.dp))
                StableTextField(
                    value = appId,
                    onValueChange = { v -> appId = v.filter { it.isDigit() } },
                    label = "Steam App ID (optional)"
                )
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, androidx.compose.ui.Alignment.End)) {
                    PillButton("Cancel", onClick = onDismiss)
                    PillButton(
                        "Add game",
                        onClick = { onAdd(title, appId.ifBlank { null }); onDismiss() },
                        primary = true,
                        enabled = title.isNotBlank()
                    )
                }
            }
        }
    }
}
