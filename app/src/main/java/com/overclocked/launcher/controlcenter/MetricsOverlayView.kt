package com.overclocked.launcher.controlcenter

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp

/**
 * The floating metrics pill (v0.4.2, concept "overlay-with-metrics-picker"):
 * a slim dark pill with a drag handle, one cell per selected metric
 * (short label above the value), and a lock button. The whole pill body
 * is the drag area (v0.4.2 — dragging from the dots only was awkward);
 * the lock button still taps through. Size comes from a preset
 * (Small / Normal / Large) instead of corner handles. Accent follows
 * the launcher's accent color. In transparent mode the fill goes away
 * but the accent border stays, and the text gets a shadow so it reads
 * over a game.
 *
 * Self-contained on purpose: the pill runs in its own ComposeView
 * inside the overlay service, so it uses only core Compose APIs —
 * no panel CompositionLocals.
 */
@Composable
fun MetricsOverlayPill(
    stats: CcStats,
    metrics: List<OverlayMetric>,
    accent: Color,
    scale: Float,
    locked: Boolean,
    transparent: Boolean,
    /** Dec 16: background opacity 0..1 from the transparency slider. */
    opacity: Float = if (transparent) 0f else 1f,
    onDrag: (dx: Float, dy: Float) -> Unit,
    onDragEnd: () -> Unit,
    onLockToggle: () -> Unit,
    /** Dec 16: a tap on the pill body opens the overlay options (in the control center). */
    onTap: () -> Unit = {},
) {
    val s = scale
    val shape = RoundedCornerShape((14 * s).dp)
    // Shadow under the text in transparent mode so it reads over a game.
    fun readable(style: TextStyle) = if (opacity < 0.5f) style.copy(
        shadow = Shadow(Color.Black.copy(alpha = 0.9f), Offset(0f, 2f), 6f)
    ) else style
    Row(
        Modifier
            .background(
                Color(0xFF1C1B21).copy(alpha = 0.92f * opacity.coerceIn(0f, 1f)),
                shape,
            )
            .border(1.dp, accent.copy(alpha = 0.55f), shape)
            // Dec 16: tap opens the options. When locked the pill cannot be dragged, so a tap only opens them.
            .pointerInput(Unit) { detectTapGestures(onTap = { onTap() }) }
            .then(
                if (locked) Modifier else Modifier.pointerInput(Unit) {
                    detectDragGestures(
                        onDrag = { change, dragAmount -> change.consume(); onDrag(dragAmount.x, dragAmount.y) },
                        onDragEnd = { onDragEnd() },
                    )
                }
            )
            .padding(horizontal = (12 * s).dp, vertical = (8 * s).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Drag handle (dots) — or the lock glyph when frozen. The dots are
        // a visual affordance now: the whole pill body drags.
        if (locked) {
            Box(
                Modifier.size((22 * s).dp).clickable { onLockToggle() },
                contentAlignment = Alignment.Center,
            ) { CcIcon(CcIcons.Lock, accent, (16 * s).dp) }
        } else {
            Box(
                Modifier.size((22 * s).dp),
                contentAlignment = Alignment.Center,
            ) { CcIcon(CcIcons.Dots, Color.White.copy(alpha = 0.75f), (18 * s).dp) }
        }
        Spacer(Modifier.width((10 * s).dp))
        metrics.forEachIndexed { i, m ->
            if (i > 0) Spacer(Modifier.width((10 * s).dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(m.shortLabel, style = readable(mono(9f * s, 700, Cc.Muted, 0.08f)))
                Text(m.value(stats) ?: "—", style = readable(sans(15f * s, 800, Cc.Ink)))
            }
        }
        Spacer(Modifier.width((10 * s).dp))
        // Lock button (concept: padlock + LOCK).
        Row(
            Modifier
                .background(if (locked) accent else Color(0xFF24232B), RoundedCornerShape((8 * s).dp))
                .border(1.dp, if (locked) accent else Color.White.copy(alpha = 0.15f), RoundedCornerShape((8 * s).dp))
                .clickable { onLockToggle() }
                .padding(horizontal = (8 * s).dp, vertical = (6 * s).dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CcIcon(CcIcons.Lock, if (locked) Color.White else Cc.Muted, (12 * s).dp)
            Spacer(Modifier.width((4 * s).dp))
            Text("LOCK", style = readable(mono(9f * s, 700, if (locked) Color.White else Cc.Muted, 0.08f)))
        }
    }
}

/**
 * Steam Deck-style top bar (v0.4.2): a slim strip pinned to the top
 * edge with the selected metrics in a single row. No drag, no lock —
 * the bar is fixed to the top, and the Control Center toggle turns it
 * off. Metrics pack tight (10dp gaps), each one a single inline line —
 * small muted label beside the bold value — so the bar is about half
 * the height of the original stacked layout. Where the cluster sits is
 * the user's choice (Left / Center / Right); adding metrics grows it
 * away from the chosen edge. Opaque puts the metrics on the dark card
 * background with an accent bottom edge; transparent shows only the
 * metrics, with a shadow under the text so they read over a game.
 */
@Composable
fun MetricsOverlayTopBar(
    stats: CcStats,
    metrics: List<OverlayMetric>,
    accent: Color,
    transparent: Boolean,
    /** Dec 16: background opacity 0..1 from the transparency slider. */
    opacity: Float = if (transparent) 0f else 1f,
    alignment: OverlayAlignment = OverlayAlignment.LEFT,
    /**
     * Top bar HUD text size as a fraction of the default (1.0 = 100%, the current default and the
     * maximum). Clamped to [OverlayTopBarScale.MIN]..1, so the bar only ever shrinks.
     */
    textScale: Float = 1f,
    /** Dec 16: a tap on the bar opens the overlay options (in the control center). */
    onTap: () -> Unit = {},
) {
    val s = OverlayTopBarScale.clamp(textScale)
    fun readable(style: TextStyle) = if (opacity < 0.5f) style.copy(
        shadow = Shadow(Color.Black.copy(alpha = 0.9f), Offset(0f, 2f), 6f)
    ) else style
    Row(
        Modifier
            .fillMaxWidth()
            .pointerInput(Unit) { detectTapGestures(onTap = { onTap() }) }
            .background(
                Color(0xFF1C1B21).copy(alpha = 0.92f * opacity.coerceIn(0f, 1f)),
            )
            .drawBehind {
                // Opaque only: a 1px accent line along the bottom edge.
                if (opacity > 0.05f) drawLine(
                    accent.copy(alpha = 0.55f),
                    Offset(0f, size.height - 1.dp.toPx() / 2),
                    Offset(size.width, size.height - 1.dp.toPx() / 2),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            .padding(horizontal = 12.dp, vertical = (3 * s).dp),
        // Tight cluster anchored to the chosen edge: adding metrics
        // grows it away from that edge.
        horizontalArrangement = Arrangement.spacedBy(
            (10 * s).dp,
            when (alignment) {
                OverlayAlignment.LEFT -> Alignment.Start
                OverlayAlignment.CENTER -> Alignment.CenterHorizontally
                OverlayAlignment.RIGHT -> Alignment.End
            },
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        metrics.forEach { m ->
            // One inline line per metric: "CPU 71°", "FPS 59".
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(m.shortLabel, style = readable(mono(8f * s, 700, Cc.Muted, 0.08f)), maxLines = 1, softWrap = false)
                Spacer(Modifier.width((4 * s).dp))
                Text(m.value(stats) ?: "-", style = readable(sans(13f * s, 800, Cc.Ink)), maxLines = 1, softWrap = false)
            }
        }
    }
}
