package com.overclocked.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameMetadata
import com.overclocked.launcher.data.isSwitch2Game
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.readableOn

@Composable
fun Switch2Tag(
    game: GameEntry,
    metadata: GameMetadata? = null,
    modifier: Modifier = Modifier,
) {
    if (!game.isSwitch2Game(metadata)) return
    val accent = LocalAccentColor.current
    Text(
        "Switch 2",
        style = mono(8.5f, 800, accent.readableOn(), 0.08f),
        maxLines = 1,
        modifier = modifier
            .background(accent, RoundedCornerShape(999.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    )
}
