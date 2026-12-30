package com.overclocked.launcher.ui.screens.setup

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.R
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.readableOn

@Composable
internal fun SetupHeader(step: Int, titles: List<String>, reduced: Boolean) {
    val accent = LocalAccentColor.current
    Row(
        Modifier.fillMaxWidth().height(112.dp).padding(horizontal = 80.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Image(
                painter = painterResource(R.drawable.setup_rift_logo),
                contentDescription = "Rift",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)),
            )
            Text("Rift", style = setupTitle(29f, 700, SetupText))
            Box(Modifier.width(1.dp).height(25.dp).background(Color.White.copy(alpha = 0.14f)))
            Text("Set up your handheld", style = setupSans(19f, 600, SetupSecondary))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            Text(
                "STEP ${step + 1} OF ${titles.size}  ·  ${titles[step].uppercase()}",
                style = setupMono(15f, SetupSecondary),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                titles.indices.forEach { i ->
                    val w by animateDpAsState(if (i == step) 54.dp else 15.dp, setupTween(280, reduced), label = "segw")
                    val c by animateColorAsState(
                        when {
                            i == step -> accent
                            i < step -> accent.copy(alpha = 0.55f).compositeOver(Color(0xFF35333E))
                            else -> Color(0xFF35333E)
                        },
                        setupTween(280, reduced),
                        label = "segc",
                    )
                    Box(Modifier.width(w).height(6.dp).clip(RoundedCornerShape(9.dp)).background(c))
                }
            }
        }
    }
}

private fun Color.compositeOver(other: Color): Color {
    val a = alpha
    return Color(red * a + other.red * (1 - a), green * a + other.green * (1 - a), blue * a + other.blue * (1 - a), 1f)
}

@Composable
internal fun SetupPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    ghost: Boolean = false,
    enabled: Boolean = true,
) {
    val accent = LocalAccentColor.current
    val bg = when {
        primary -> accent
        ghost -> Color.Transparent
        else -> SetupElevated
    }
    val fg = if (primary) Color(0xFF121116) else SetupText
    Box(
        modifier
            .height(62.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(bg)
            .border(1.dp, if (primary) Color.Transparent else Color.White.copy(alpha = 0.11f), RoundedCornerShape(99.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (label == "Back") {
                Box(Modifier.size(27.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.10f)), contentAlignment = Alignment.Center) {
                    Text("B", style = setupMono(13f, accent))
                }
            }
            Text(label.removeSuffix(" ›"), style = setupSans(19f, 700, fg))
            if (label.endsWith("›") || label == "Continue") {
                androidx.compose.foundation.Canvas(Modifier.size(21.dp)) {
                    val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    val y = size.height / 2f
                    drawLine(fg, Offset(size.width * 0.18f, y), Offset(size.width * 0.78f, y), strokeWidth = stroke.width, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    drawLine(fg, Offset(size.width * 0.52f, size.height * 0.28f), Offset(size.width * 0.80f, y), strokeWidth = stroke.width, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    drawLine(fg, Offset(size.width * 0.52f, size.height * 0.72f), Offset(size.width * 0.80f, y), strokeWidth = stroke.width, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                }
            }
        }
    }
}

@Composable
internal fun SetupFooter(
    step: Int,
    last: Boolean,
    isFirstRun: Boolean,
    showSkipKey: Boolean,
    onBack: () -> Unit,
    onSkip: () -> Unit,
    onNext: () -> Unit,
) {
    val accent = LocalAccentColor.current
    Row(
        Modifier.fillMaxWidth().height(66.dp).padding(horizontal = 80.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (step == 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
                Hint("Move", "✥", SetupMuted)
                Hint("Select", "A", SetupSuccess)
                Hint("Skip", "X", SetupWarning)
                Hint("Back", "B", accent)
            }
            Spacer(Modifier.weight(1f))
            SetupPill("Continue", onNext, primary = true)
        } else {
            SetupPill("Back", onBack)
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
                Hint("Move", "✥", SetupMuted)
                Hint("Select", "A", SetupSuccess)
                Hint("Back", "B", accent)
            }
            Spacer(Modifier.width(28.dp))
            if (!last) {
                SetupPill("Skip this step", onSkip, ghost = true)
                Spacer(Modifier.width(16.dp))
                SetupPill("Next ›", onNext, primary = true)
            } else {
                SetupPill("Skip", onSkip, ghost = true)
                Spacer(Modifier.width(16.dp))
                SetupPill(if (isFirstRun) "Done. Start using the launcher" else "Done", onNext, primary = true)
            }
        }
    }
}

@Composable
private fun Hint(label: String, key: String, keyColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Box(Modifier.size(29.dp).clip(CircleShape).background(SetupElevated), contentAlignment = Alignment.Center) {
            Text(key, style = setupMono(13f, keyColor))
        }
        Text(label.uppercase(), style = setupMono(14f, SetupMuted))
    }
}

@Composable
internal fun SetupField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    password: Boolean = false,
) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SetupCard).border(1.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(16.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        com.overclocked.launcher.ui.components.StableTextField(
            value = value,
            onValueChange = onValueChange,
            label = label,
            password = password,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun StatusChip(text: String, kind: String) {
    val bg = when (kind) {
        "granted" -> SetupSuccess.copy(alpha = 0.13f)
        else -> SetupElevated
    }
    val fg = when (kind) {
        "granted" -> SetupSuccess
        "skipped" -> SetupMuted
        else -> SetupSecondary
    }
    val dot = when (kind) {
        "granted" -> SetupSuccess
        "skipped" -> SetupMuted
        else -> SetupWarning
    }
    Row(
        Modifier.clip(RoundedCornerShape(99.dp)).background(bg).border(1.dp, if (kind == "granted") SetupSuccess.copy(alpha = 0.20f) else SetupLine, RoundedCornerShape(99.dp)).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(7.dp).background(dot, CircleShape))
        Text(text, style = setupSans(15f, 700, fg))
    }
}
