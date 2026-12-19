package com.overclocked.launcher.controlcenter

import android.content.Intent
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * The launcher's entry point (v0.2.4): an invisible 14dp strip on the panel
 * side of the home window. Swiping in from it opens the control center.
 * Touches that are not a swipe-in pass nothing through (the strip is narrow
 * and sits over the screen edge only). Also restores the optional
 * system-wide edge handle when the launcher starts.
 */
@Composable
fun BoxScope.ControlCenterEdgeZone() {
    val context = LocalContext.current
    val repo = remember { CcRepository(context.applicationContext) }
    val cfg by repo.config.collectAsState(initial = CcConfig())
    LaunchedEffect(cfg.edgeHandle) { if (cfg.edgeHandle) EdgeHandleService.sync(context.applicationContext, true) }
    val right = cfg.panelSide == PanelSide.RIGHT
    Box(
        Modifier
            .align(if (right) Alignment.CenterEnd else Alignment.CenterStart)
            .width(32.dp)
            .height(196.dp)
            .systemGestureExclusion()
            .pointerInput(right) {
                var total = 0f
                var fired = false
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f; fired = false },
                    onDragEnd = { total = 0f },
                ) { change, dx ->
                    change.consume()
                    total += dx
                    if (!fired && (if (right) total < -20.dp.toPx() else total > 20.dp.toPx())) {
                        fired = true
                        // Same route as EdgeHandleService: overlay window first (game stays resumed), Activity fallback.
                        if (!ControlCenterOverlay.open(context)) {
                            runCatching {
                                context.startActivity(
                                    Intent(context, ControlCenterActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
                                )
                            }
                        }
                    }
                }
            }
    )
}
