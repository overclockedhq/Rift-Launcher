package com.overclocked.launcher.ui.dual

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.DualScene
import com.overclocked.launcher.data.Milestones
import com.overclocked.launcher.ui.components.rememberArtworkBitmap
import com.overclocked.launcher.ui.theme.LocalAccentColor

// Dual-screen game view shared by the Achievements and Milestones tabs:
// the main screen shows the game pre-screen (hero art, name, percentage)
// with LB / RB indicators on the left and right edges.

private val GvBg = Color(0xFF121116)
private val GvCard = Color(0xFF1C1B21)
private val GvInk = Color(0xFFF4F2F7)
private val GvMuted = Color(0xFFA7A3B5)

/**
 * Wraps a game pre-screen with LB (left edge) and RB (right edge) indicators,
 * signalling that the bumpers switch to the previous / next game.
 */
@Composable
fun DualGameCycleFrame(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier) {
        content()
        BumperBadge("LB", Modifier.align(Alignment.CenterStart).padding(start = 10.dp))
        BumperBadge("RB", Modifier.align(Alignment.CenterEnd).padding(end = 10.dp))
    }
}

@Composable
private fun BumperBadge(label: String, modifier: Modifier = Modifier) {
    val accent = LocalAccentColor.current
    Column(
        modifier
            .background(GvBg.copy(alpha = 0.78f), RoundedCornerShape(14.dp))
            .border(1.5.dp, accent.copy(alpha = 0.75f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(if (label == "LB") "\u2039" else "\u203A", style = riftTitle(22f, 700, accent))
        Text(label, style = mono(12f, 700, GvInk, spacingEm = 0.1f))
    }
}

/** Main screen: one game's hero art, name, milestone percentage and milestones left. */
@Composable
fun DualMilestoneGameTop(scene: DualScene.MilestoneGame, modifier: Modifier = Modifier) {
    val accent = LocalAccentColor.current
    val context = LocalContext.current
    val art = rememberArtworkBitmap(context, scene.heroArtPath ?: scene.boxArtPath, maxDim = 1280)
    val total = scene.states.size
    val got = scene.states.count { it.unlocked }
    val pct = Milestones.percentOf(scene.states)
    val left = total - got
    Box(modifier.clip(RoundedCornerShape(16.dp)).background(GvCard)) {
        if (art != null) {
            Image(art, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, GvBg.copy(alpha = 0.92f)))))
        Column(Modifier.align(Alignment.BottomStart).padding(start = 64.dp, end = 64.dp, bottom = 28.dp)) {
            Text("MILESTONES", style = mono(11f, 700, accent, spacingEm = 0.12f))
            Text(scene.gameTitle, style = riftTitle(34f, 700, GvInk), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                GameStat("$got / $total", "EARNED")
                GameStat("$pct%", "COMPLETE")
                GameStat("$left", if (left == 1) "MILESTONE LEFT" else "MILESTONES LEFT")
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.width(420.dp).height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.10f))) {
                Box(Modifier.fillMaxWidth(pct / 100f).height(6.dp).background(accent))
            }
            Spacer(Modifier.height(10.dp))
            Text("LB / RB switch games, B returns to all games", style = sans(13f, 600, GvMuted), maxLines = 1)
        }
    }
}

@Composable
private fun GameStat(value: String, label: String) {
    Column {
        Text(value, style = mono(22f, 700, GvInk))
        Text(label, style = mono(10f, 700, Color(0xFF6E6A80), spacingEm = 0.12f))
    }
}
