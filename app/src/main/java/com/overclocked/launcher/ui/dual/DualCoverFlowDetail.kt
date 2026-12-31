package com.overclocked.launcher.ui.dual

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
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
import com.overclocked.launcher.data.DualScreenBus
import com.overclocked.launcher.data.Milestones
import com.overclocked.launcher.ui.components.GamePreviewVideo
import com.overclocked.launcher.ui.components.rememberArtworkBitmap
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.readableOn

/**
 * Compact Cover Flow companion for the dual-screen bottom display.
 * Follows top-screen focus with no click. Not a copy of the full A-button detail.
 */
@Composable
fun DualCoverFlowDetail(detail: DualScreenBus.CoverFlowDetail, modifier: Modifier = Modifier) {
    val accent = LocalAccentColor.current
    val context = LocalContext.current
    val art = rememberArtworkBitmap(context, detail.heroArtPath ?: detail.boxArtPath, maxDim = 1280)
    val scroll = rememberScrollState()
    val video = detail.metadata?.videoUrl?.takeIf { !it.contains("youtube.com") && !it.contains("youtu.be") }
    val about = detail.metadata?.description
        ?: if (detail.metadata == null) "Fetching details from ScreenScraper..."
        else "No description yet."
    val milestones = remember(detail.game.id, detail.playtimeEntry) {
        Milestones.forGame(detail.playtimeEntry, detail.game.title)
    }
    val next = milestones.firstOrNull { !it.unlocked }
    LaunchedEffect(detail.game.id, detail.metadata) {
        if (detail.metadata == null) DualScreenBus.coverFlowFetchMetadata?.invoke(detail.game.id)
        scroll.scrollTo(0)
    }
    Box(modifier.fillMaxSize().background(Color.Black)) {
        if (art != null) {
            Image(art, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.28f),
                    0.35f to Color.Black.copy(alpha = 0.55f),
                    1f to Color.Black.copy(alpha = 0.88f),
                )
            )
        )
        Column(Modifier.fillMaxSize().padding(18.dp)) {
            Text(detail.game.system.label.uppercase(), style = mono(10.5f, 700, accent, spacingEm = 0.12f))
            Text(detail.game.title, style = riftTitle(26f, 800, Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.10f))
                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(999.dp))
                    .clickable { DualScreenBus.coverFlowEmulator?.invoke(detail.game.id) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("EMULATOR", style = mono(9.5f, 700, Color.White.copy(alpha = 0.7f), spacingEm = 0.1f))
                Spacer(Modifier.width(8.dp))
                Text(detail.emulatorLabel, style = sans(12.5f, 700, Color.White), maxLines = 1)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                CoverAction("Launch", accent, accent.readableOn(), Modifier.weight(1f)) {
                    DualScreenBus.coverFlowLaunch?.invoke(detail.game.id)
                }
                CoverAction(if (detail.favorite) "Favorited" else "Favorite", Color.White.copy(alpha = 0.12f), Color.White, Modifier.weight(1f)) {
                    DualScreenBus.coverFlowFavorite?.invoke(detail.game.id)
                }
                CoverAction(if (detail.beaten) "Beaten" else "Beaten", Color.White.copy(alpha = 0.12f), Color.White, Modifier.weight(1f)) {
                    DualScreenBus.coverFlowBeaten?.invoke(detail.game.id)
                }
                CoverAction("Playlist", Color.White.copy(alpha = 0.12f), Color.White, Modifier.weight(1f)) {
                    DualScreenBus.coverFlowPlaylist?.invoke(detail.game.id)
                }
                CoverAction("Menu", Color.White.copy(alpha = 0.12f), Color.White, Modifier.weight(1f)) {
                    DualScreenBus.coverFlowMenu?.invoke(detail.game.id)
                }
            }
            Spacer(Modifier.height(12.dp))
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xCC121116))
                    .verticalScroll(scroll)
                    .padding(14.dp),
            ) {
                if (video != null) {
                    Box(
                        Modifier.fillMaxWidth().height(148.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black)
                    ) {
                        GamePreviewVideo(url = video, gameId = detail.game.id, modifier = Modifier.fillMaxSize())
                        Text(
                            "GAMEPLAY VIDEO",
                            style = mono(10f, 700, Color.White.copy(alpha = 0.85f), spacingEm = 0.16f),
                            modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }
                Text("MILESTONES", style = mono(10.5f, 700, accent, spacingEm = 0.14f))
                Spacer(Modifier.height(6.dp))
                Text(
                    if (next != null) "Next: ${next.def.title}  ${next.progressText}"
                    else "All milestones earned for this game.",
                    style = sans(13f, 600, Color.White),
                )
                milestones.take(4).forEach { state ->
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.width(8.dp).height(8.dp).clip(RoundedCornerShape(99.dp))
                                .background(if (state.unlocked) accent else Color.White.copy(alpha = 0.2f))
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            state.def.title,
                            style = sans(12.5f, 600, if (state.unlocked) Color.White else Color.White.copy(alpha = 0.7f)),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            if (state.unlocked) "Earned" else state.progressText,
                            style = mono(10.5f, 600, Color.White.copy(alpha = 0.7f)),
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("ABOUT", style = mono(10.5f, 700, Color.White.copy(alpha = 0.7f), spacingEm = 0.14f))
                Spacer(Modifier.height(6.dp))
                Text(about, style = sans(13.5f, 500, Color.White.copy(alpha = 0.92f)))
            }
        }
    }
}

@Composable
private fun CoverAction(label: String, fill: Color, ink: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(999.dp))
            .background(fill)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = sans(12.5f, 800, ink), maxLines = 1)
    }
}
