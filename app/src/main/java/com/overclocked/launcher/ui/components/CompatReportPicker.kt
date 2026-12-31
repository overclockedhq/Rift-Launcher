package com.overclocked.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.FocusOutlineStyle
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalFocusOutlineStyle
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.focusOutline

/** Pick one game from a console, recently played first, then open the manual report card. */
@Composable
fun CompatReportPicker(
    title: String,
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    onPick: (GameEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    val ordered = remember(games, playtime) { gamesRecentlyPlayedFirst(games, playtime) }
    val first = remember { FocusRequester() }
    LaunchedEffect(ordered) { runCatching { first.requestFocus() } }
    CompositionLocalProvider(LocalFocusOutlineStyle provides FocusOutlineStyle.CORNERS) {
        CenteredMenu(onDismiss = onDismiss, maxWidth = 560.dp, maxHeight = 420.dp, scrollFallback = false) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .glassPanel(LocalAccentColor.current, RoundedCornerShape(24.dp))
                    .padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Kicker("Compatibility")
                        Spacer(Modifier.height(4.dp))
                        Text(title, style = com.overclocked.launcher.controlcenter.riftTitle(20f, 800, OverclockedColors.TextPrimary), maxLines = 1)
                    }
                    CloseButton(onDismiss)
                }
                Spacer(Modifier.height(12.dp))
                if (ordered.isEmpty()) {
                    Text("No games on this console yet.", style = sans(13f, 600, OverclockedColors.TextMuted))
                } else {
                    Column(
                        Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ordered.forEachIndexed { index, game ->
                            var focused by remember(game.id) { mutableStateOf(false) }
                            val played = playtime["game:${game.id}"]?.lastPlayedEpochMs ?: 0L
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .height(40.dp)
                                    .background(Color(0xB824232B), RoundedCornerShape(12.dp))
                                    .then(if (index == 0) Modifier.focusRequester(first) else Modifier)
                                    .onFocusChanged { focused = it.isFocused }
                                    .focusOutline(12.dp)
                                    .clickable { onPick(game) }
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(game.title, style = sans(12.5f, 700, OverclockedColors.TextPrimary), modifier = Modifier.weight(1f), maxLines = 1)
                                Text(
                                    if (played > 0L) "Recently played" else game.system.label,
                                    style = sans(11f, 600, if (focused) LocalAccentColor.current else OverclockedColors.TextMuted),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                ModalHints(
                    listOf(ControllerHint("A", "Select", com.overclocked.launcher.controlcenter.Cc.Ok), ControllerHint("B", "Close", com.overclocked.launcher.controlcenter.Cc.Bad)),
                    Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}
