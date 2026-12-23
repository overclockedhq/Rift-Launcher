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
 * The launcher's entry point (v0.2.4): an invisible strip on the panel
 * side of the home window. Swiping in from it opens the control center.
 * Touches that are not a swipe-in pass nothing through (the strip is narrow
 * and sits over the screen edge only). Also restores the optional
 * system-wide edge handle when the launcher starts.
 *
 * Note 19 (Dec 19, 2026): Joe's enlarged zone fixed discoverability
 * but started opening Control Center while rearranging Home tiles.
 * The zone is toned down a small amount — 24dp wide (was 32dp) and
 * a 24dp pull threshold (was 20dp) — so an intentional right-edge
 * pull still opens reliably (the system-gesture exclusion keeps
 * Android Back out of it), while tile drags near the edge stop
 * tripping it. While [gestureBlocked] (Home edit mode), the zone
 * installs no drag detector at all: an active tile drag/resize
 * owns the edge, and touches fall through to the tiles beneath.
 */
@Composable
fun BoxScope.ControlCenterEdgeZone(gestureBlocked: Boolean = false) {
    val context = LocalContext.current
    val repo = remember { CcRepository(context.applicationContext) }
    val cfg by repo.config.collectAsState(initial = CcConfig())
    LaunchedEffect(cfg.edgeHandle) { if (cfg.edgeHandle) EdgeHandleService.sync(context.applicationContext, true) }
    // R2 Bug 13 (Dec 20): while home edit mode blocks the
    // edge gestures, the system-wide overlay handle stands
    // down too — it is a separate overlay window, so the
    // in-window gesture block never reached it and edge
    // drags during tile moves kept sliding the Control
    // Center in. Restores the moment edit mode ends.
    LaunchedEffect(gestureBlocked, cfg.edgeHandle) {
        if (cfg.edgeHandle) {
            EdgeHandleService.sync(context.applicationContext, !gestureBlocked)
        }
    }
    val right = cfg.panelSide == PanelSide.RIGHT
    Box(
        Modifier
            .align(if (right) Alignment.CenterEnd else Alignment.CenterStart)
            .width(24.dp)
            .height(196.dp)
            .systemGestureExclusion()
            .then(
                if (gestureBlocked) Modifier
                else Modifier.pointerInput(right) {
                var total = 0f
                var fired = false
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f; fired = false },
                    onDragEnd = { total = 0f },
                ) { change, dx ->
                    change.consume()
                    total += dx
                    if (!fired && (if (right) total < -24.dp.toPx() else total > 24.dp.toPx())) {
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
    )
}
