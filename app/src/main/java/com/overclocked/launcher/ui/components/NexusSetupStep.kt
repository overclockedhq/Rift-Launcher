package com.overclocked.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.Cc
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.Ochq
import com.overclocked.launcher.ui.theme.LocalAccentColor

private val CardBg = Color(0xFF18171D)
private val ProfileBg = Color(0xFF1C1B21)
private val PlayGreen = Color(0xFF7FE3B0)

/**
 * Optional Nexus sign-in for the setup wizard. Kept in its own
 * composable so a later wizard redesign can drop it in unchanged.
 * Uses the existing device-code / QR flow from [OchqLinkFlow].
 */
@Composable
fun NexusSetupStep(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val link by Ochq.state.collectAsState()

    LaunchedEffect(Unit) { Ochq.init(context) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(ProfileBg)
            .border(1.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(24.dp))
            .drawBehind {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(accent.copy(alpha = 0.30f), accent.copy(alpha = 0.08f), Color.Transparent),
                        start = Offset.Zero,
                        end = Offset(size.width * 0.75f, size.height),
                    ),
                )
            }
            .padding(22.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(CardBg)
                    .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center,
            ) {
                NexusLogo(tint = accent, size = 34.dp)
            }
            Column(Modifier.weight(1f)) {
                Text("Nexus", style = riftTitle(22f, 800, Cc.Ink))
                Spacer(Modifier.height(2.dp))
                Text(
                    "Uses your Overclocked HQ account",
                    style = sans(13f, 600, Cc.Muted),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            "Sync stats and Rift Score across handhelds, keep your Gamer Card with you, and open the Social hub for friends, messages, and leaderboards.",
            style = sans(14f, 600, Cc.Muted),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Optional. Skip this and link later from Settings, Accounts, Nexus.",
            style = sans(12.5f, 600, Cc.Faint),
        )
        Spacer(Modifier.height(16.dp))
        if (link.linked) {
            val name = link.username?.takeIf { it.isNotBlank() }
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CardBg)
                    .border(1.dp, PlayGreen.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    .padding(16.dp),
            ) {
                Text(
                    if (name != null) "Signed in as $name" else "Signed in to Nexus",
                    style = riftTitle(16f, 800, PlayGreen),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "This handheld is linked. Continue when you are ready.",
                    style = sans(13f, 600, Cc.Muted),
                )
            }
        } else {
            OchqLinkFlow(onLinked = { })
        }
    }
}
