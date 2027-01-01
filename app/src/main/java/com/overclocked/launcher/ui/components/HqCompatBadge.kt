package com.overclocked.launcher.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.HqCompat
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors

/** Variant B dot colors (Chris, Jan 1): green playable, amber ingame, red broken. */
fun hqRatingColor(rating: HqCompat.Rating): Color = when (rating) {
    HqCompat.Rating.PERFECT -> Color(0xFF4ADE80)
    HqCompat.Rating.PLAYABLE -> Color(0xFF22C55E)
    HqCompat.Rating.INGAME -> OverclockedColors.Warn
    HqCompat.Rating.BROKEN -> OverclockedColors.Bad
}

@Composable
fun rememberHqSummary(game: GameEntry): HqCompat.Summary? {
    val context = LocalContext.current
    LaunchedEffect(Unit) { HqCompat.ensureLoaded(context) }
    val map by HqCompat.byKey.collectAsState()
    return remember(map, game.id) { HqCompat.forGame(game) }
}

/**
 * Dot + label, additive only. Renders nothing when HQ has no
 * report for the game (clean, per Chris). [onArt] = Cover Flow
 * glass chip on the cover art itself.
 */
@Composable
fun HqCompatBadge(
    game: GameEntry,
    modifier: Modifier = Modifier,
    onArt: Boolean = false,
) {
    val summary = rememberHqSummary(game) ?: return
    val color = hqRatingColor(summary.rating)
    val label = summary.rating.label + if (summary.verified) " · HQ" else " · HQ"
    Row(
        modifier = modifier.then(
            if (onArt) Modifier
                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(999.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp)
            else Modifier
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(7.dp).background(color, CircleShape))
        Spacer(Modifier.width(5.dp))
        Text(
            label,
            style = mono(10f, 700, if (onArt) Color.White else color, 0.04f),
            maxLines = 1,
        )
    }
}

/**
 * Game-details Overclocked HQ section: rating row, click/A
 * expands recommended settings/driver/reports + View on HQ.
 * Nothing when no report.
 */
@Composable
fun HqCompatDetailSection(game: GameEntry, modifier: Modifier = Modifier) {
    val summary = rememberHqSummary(game) ?: return
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    var expanded by remember(game.id) { mutableStateOf(false) }
    val color = hqRatingColor(summary.rating)
    Column(modifier) {
        Row(
            Modifier
                .focusable()
                .clickable { expanded = !expanded }
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(9.dp).background(color, CircleShape))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Overclocked HQ · ${summary.rating.label}" +
                        if (summary.verified) " · verified" else "",
                    style = sans(14f, 700, OverclockedColors.TextPrimary),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    buildString {
                        append("${summary.reportCount} report")
                        if (summary.reportCount != 1) append("s")
                        if (summary.emulator.isNotBlank()) append(" · ${summary.emulator}")
                        if (summary.fps.isNotBlank()) append(" · ${summary.fps} fps")
                    },
                    style = sans(12f, 500, OverclockedColors.TextMuted),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                if (expanded) "Hide" else "Settings",
                style = sans(12.5f, 700, accent),
            )
        }
        if (expanded) {
            Spacer(Modifier.height(6.dp))
            if (summary.driver.isNotBlank()) {
                HqSettingRow("Driver", summary.driver)
            }
            summary.settings.entries.take(12).forEach { (k, v) ->
                HqSettingRow(k.replace('_', ' '), v)
            }
            if (summary.notes.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    summary.notes,
                    style = sans(12.5f, 500, OverclockedColors.TextMuted, lineHeight = 1.45f),
                )
            }
            if (summary.submittedBy.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "Best report by ${summary.submittedBy}",
                    style = sans(11.5f, 500, OverclockedColors.TextMuted),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "View on Overclocked HQ",
                style = sans(13f, 700, accent),
                modifier = Modifier
                    .focusable()
                    .clickable {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse(
                                        HqCompat.COMPAT_PAGE + "?q=" +
                                            Uri.encode(summary.game)
                                    )
                                )
                            )
                        }
                    }
                    .padding(vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun HqSettingRow(label: String, value: String) {
    Row(Modifier.padding(vertical = 2.dp)) {
        Text(
            label.replaceFirstChar { it.uppercase() },
            style = mono(10.5f, 600, OverclockedColors.TextMuted, 0.06f),
            modifier = Modifier.width(150.dp),
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Text(
            value,
            style = sans(12.5f, 600, OverclockedColors.TextPrimary),
            maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}
