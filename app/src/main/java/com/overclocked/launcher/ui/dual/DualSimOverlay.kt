package com.overclocked.launcher.ui.dual

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.data.DualScene
import com.overclocked.launcher.data.DualScreenBus
import com.overclocked.launcher.data.DualScreenPrefs
import com.overclocked.launcher.ui.theme.LocalAccentColor

/**
 * Testing aid: single-screen preview of the dual-screen layouts.
 * Shows ONLY the simulated top view or ONLY the simulated bottom view,
 * using the same DualTopScreen / DualBottomScreen mapping as the real
 * Presentation (Swap screens included). The Blade toast follows the
 * map / art panel, exactly as in real dual-screen mode.
 */
@Composable
fun DualSimOverlay(modifier: Modifier = Modifier) {
    val sim by DualScreenBus.simulating.collectAsState()
    val scene by DualScreenBus.scene.collectAsState()
    val showBottom by DualScreenPrefs.previewBottom.collectAsState()
    if (!sim) return
    val swapped by DualScreenPrefs.swapped.collectAsState()
    val accent = LocalAccentColor.current
    if (scene == DualScene.Idle && !showBottom) {
        // Idle top (Home, the Games tab, Settings, ...): the real launcher UI is the
        // simulated top view, so leave it visible and only float the flip controls,
        // so the preview can switch to the bottom view from any tab.
        Box(modifier.fillMaxSize()) {
            SimControls(
                showBottom = false,
                swapped = swapped,
                accent = accent,
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 14.dp, end = 16.dp),
            )
            SimHint(Modifier.align(Alignment.TopEnd).padding(top = 50.dp, end = 18.dp))
        }
        return
    }
    // Which physical simulated screen holds the map / art (the stage).
    val stageOnBottom = swapped
    val stageVisible = showBottom == stageOnBottom
    Box(modifier.fillMaxSize().background(Color(0xFF121116))) {
        if (showBottom) DualBottomScreen() else DualTopScreen()
        if (stageVisible) {
            DualStageToast(Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp))
        }
        if (showBottom && dualStatusBarOnBottom()) {
            DualBottomStatusBar(Modifier.align(Alignment.TopEnd).padding(top = 40.dp))
        }
        SimControls(
            showBottom = showBottom,
            swapped = swapped,
            accent = accent,
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 14.dp, end = 16.dp),
        )
        SimHint(Modifier.align(Alignment.TopEnd).padding(top = 50.dp, end = 18.dp))
    }
}

@Composable
private fun Badge(text: String, color: Color) {
    Box(
        Modifier
            .background(Color(0xCC1C1B21), RoundedCornerShape(999.dp))
            .border(1.dp, color.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(text, style = mono(10.5f, 700, color, spacingEm = 0.08f))
    }
}

/** Badge plus the SHOW TOP / SHOW BOTTOM flip button. */
@Composable
private fun SimControls(showBottom: Boolean, swapped: Boolean, accent: Color, modifier: Modifier = Modifier) {
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Badge("TESTING · SIM " + (if (showBottom) "BOTTOM" else "TOP") + (if (swapped) " · SWAPPED" else ""), Color(0xFFE8C15A))
        Box(
            Modifier
                .background(accent, RoundedCornerShape(999.dp))
                .clickable { DualScreenPrefs.flipPreview() }
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Text(
                if (showBottom) "SHOW TOP" else "SHOW BOTTOM",
                style = mono(11f, 700, Color(0xFF121116), spacingEm = 0.08f),
            )
        }
    }
}

@Composable
private fun SimHint(modifier: Modifier = Modifier) {
    Text(
        "Press Select to flip",
        style = mono(10f, 600, Color(0xFF9A98A6)),
        modifier = modifier,
    )
}
