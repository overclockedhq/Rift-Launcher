package com.overclocked.launcher.ui.components

import androidx.compose.foundation.focusable

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.overclocked.launcher.ui.theme.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.overclocked.launcher.controlcenter.Cc
import com.overclocked.launcher.controlcenter.CcIcons
import com.overclocked.launcher.controlcenter.CcIcon
import com.overclocked.launcher.controlcenter.Glyph
import com.overclocked.launcher.controlcenter.Kicker
import com.overclocked.launcher.controlcenter.Pill
import com.overclocked.launcher.controlcenter.ccClick
import com.overclocked.launcher.controlcenter.glow
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.services.LauncherNotificationListener
import com.overclocked.launcher.services.PostedNotification
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * v0.3.0: the R2 panel is now Notifications only (Christopher: "make the r2
 * only for notifications now since the control panel will handle everything
 * else"). Glass panel in the control center's design language, docked right.
 * Notifications are grouped by app; A opens one, X dismisses it, Y clears
 * all, B / R2 closes. Without notification access it shows a grant card.
 */
@Composable
fun NotificationsPanel(
    accent: Color,
    onClose: () -> Unit,
    /** Data source override for renders/previews. */
    preview: List<PostedNotification>? = null,
    previewGranted: Boolean = true,
    /**
     * v0.3.4, item 2: false starts the shrink-back-into-the-pill animation;
     * [onClosed] fires when it has finished (then the caller removes the panel).
     */
    visible: Boolean = true,
    onClosed: () -> Unit = {},
    use24Hour: Boolean = false,
    batteryDisplay: com.overclocked.launcher.data.BatteryDisplayMode = com.overclocked.launcher.data.BatteryDisplayMode.ICON_AND_PERCENT,
    /** Renders only: pin the morph at this progress (0 = pill, 1 = open). */
    previewProgress: Float? = null,
) {
    val context = LocalContext.current
    val live by LauncherNotificationListener.notifications.collectAsState()
    val notes = preview ?: live
    var granted by remember { mutableStateOf(if (preview != null) previewGranted else LauncherNotificationListener.isEnabled(context)) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    androidx.compose.runtime.DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME && preview == null) granted = LauncherNotificationListener.isEnabled(context)
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    val firstFocus = remember { FocusRequester() }
    val shape = RoundedCornerShape(28.dp)

    // v0.3.4/0.3.5: shared element morph out of the status pill. The panel
    // is laid out at its final size; a rounded clip grows from the pill's
    // bounds to the panel's, and the body staggers in. The status pill
    // itself stays full size on top (never hidden).
    val anim = remember { androidx.compose.animation.core.Animatable(if (previewProgress != null) previewProgress else 0f) }
    LaunchedEffect(visible, previewProgress) {
        if (previewProgress != null) { anim.snapTo(previewProgress); return@LaunchedEffect }
        if (visible) {
            // The dialog window needs a beat to attach before focus lands.
            kotlinx.coroutines.delay(50)
            runCatching { firstFocus.requestFocus() }
            anim.animateTo(1f, androidx.compose.animation.core.tween(360, easing = EmphasizedDecelerate))
        } else {
            anim.animateTo(0f, androidx.compose.animation.core.tween(280, easing = EmphasizedAccelerate))
            onClosed()
        }
    }
    val anchor = LocalStatusPillAnchor.current
    var panelBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    val settled by remember { androidx.compose.runtime.derivedStateOf { anim.value >= 0.999f } }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val panelRadiusPx = with(density) { 28.dp.toPx() }

    /** The clip rect at progress t, in the panel's local px. */
    fun morphRect(t: Float, w: Float, h: Float): Pair<androidx.compose.ui.geometry.Rect, Float> {
        val full = androidx.compose.ui.geometry.Rect(0f, 0f, w, h)
        val pb = panelBounds
        val pill = anchor?.bounds?.takeIf { pb != null }?.translate(-pb!!.left, -pb.top)
            ?: androidx.compose.ui.geometry.Rect(w - 260f, 0f, w, 48f)
        val r = androidx.compose.ui.geometry.lerp(pill, full, t)
        val radius = androidx.compose.ui.util.lerp(pill.height / 2f, panelRadiusPx, t)
        return r to radius
    }
    fun stage(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)

    // B62: the panel IS a Dialog (house wrapper, so sticks work in the
    // dialog window): its own window/focus owner, focus cannot escape.
    // B/Back/Escape/R2 close and Y clears all are handled in the panel's
    // own key handler (Activity onKeyDown never fires while a dialog has
    // focus); L1/R1 are swallowed so tabs behind don't cycle.
    Dialog(
        onDismissRequest = onClose,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false
        )
    ) {
    androidx.compose.runtime.CompositionLocalProvider(
        com.overclocked.launcher.ui.theme.LocalFocusOutlineReady provides settled
    ) {
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = anim.value }
            .background(Color(0x80080710))
            .clickable(remember { MutableInteractionSource() }, null) { onClose() }
    )
    var containerBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { containerBounds = it.boundsInRoot() }) {
        // v0.4.0: the panel's top-right corner IS the status pill's top-right
        // corner, so the pill stretches straight down into the panel and its
        // content stays in place as the panel header.
        val cb = containerBounds
        val pillNow = anchor?.bounds?.takeIf { cb != null }?.translate(-cb!!.left, -cb.top)
        val rootW = constraints.maxWidth.toFloat()
        val topPad = pillNow?.let { with(density) { it.top.coerceAtLeast(0f).toDp() } } ?: 14.dp
        val endPad = pillNow?.let { with(density) { (rootW - it.right).coerceAtLeast(0f).toDp() } } ?: 22.dp
        Column(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = topPad, end = endPad, bottom = 70.dp)
                .width(720.dp)
                .fillMaxHeight()
                .onGloballyPositioned { panelBounds = it.boundsInRoot() }
                // Accent glow and glass surface drawn on the morphing rect.
                .drawBehind {
                    val t = anim.value
                    val (r, rad) = morphRect(t, size.width, size.height)
                    drawGlowRoundRect(r, rad, accent.copy(alpha = androidx.compose.ui.util.lerp(0.32f, 0.18f, t)), androidx.compose.ui.util.lerp(14.dp.toPx(), 40.dp.toPx(), t))
                }
                .graphicsLayer {
                    val (r, rad) = morphRect(anim.value, size.width, size.height)
                    this.shape = object : androidx.compose.ui.graphics.Shape {
                        override fun createOutline(size: androidx.compose.ui.geometry.Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: androidx.compose.ui.unit.Density) =
                            androidx.compose.ui.graphics.Outline.Rounded(androidx.compose.ui.geometry.RoundRect(r, androidx.compose.ui.geometry.CornerRadius(rad)))
                    }
                    clip = true
                }
                .drawBehind {
                    val t = anim.value
                    val (r, rad) = morphRect(t, size.width, size.height)
                    val cr = androidx.compose.ui.geometry.CornerRadius(rad)
                    drawRoundRect(androidx.compose.ui.graphics.lerp(GlassFill, Color(0xCC121116), t), r.topLeft, r.size, cr)
                    drawRect(Brush.radialGradient(listOf(accent.copy(alpha = 0.20f * t), Color.Transparent), Offset(0f, 0f), size.width * 0.9f))
                    drawRoundRect(
                        accent.copy(alpha = androidx.compose.ui.util.lerp(0.55f, 0.38f, t)), r.topLeft, r.size, cr,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx())
                    )
                }
                .clickable(remember { MutableInteractionSource() }, null) { }
                .focusRequester(firstFocus)
                .focusable()
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (e.key) {
                        Key.ButtonB, Key.Back, Key.Escape, Key.ButtonR2 -> { onClose(); true }
                        Key.ButtonY -> { LauncherNotificationListener.clearAllNotifications(); true }
                        Key.ButtonL1, Key.ButtonR1 -> true
                        else -> false
                    }
                }
                .padding(start = 26.dp, end = 24.dp, top = 22.dp, bottom = 14.dp)
        ) {
            Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalAlignment = Alignment.Top) {
                Column(
                    Modifier.weight(1f).graphicsLayer {
                        val a = stage(anim.value, 0.30f, 0.75f)
                        alpha = a; translationY = (1f - a) * 14.dp.toPx()
                    }
                ) {
                    Text("Notifications", style = sans(26f, 800, Cc.Ink, 1.1f))
                    Spacer(Modifier.height(4.dp))
                    Text("Opened with ${controllerKeyName("R2", LocalControllerType.current)}. Press ${controllerKeyName("R2", LocalControllerType.current)} or ${controllerKeyName("B", LocalControllerType.current)} to close.", style = sans(12.5f, 600, Cc.Muted))
                }
                // B63: the status bar no longer sits in the panel header.
            }
            Column(
                Modifier.fillMaxWidth().weight(1f).graphicsLayer {
                    val a = stage(anim.value, 0.45f, 0.90f)
                    alpha = a; translationY = (1f - a) * 22.dp.toPx()
                }
            ) {
            if (!granted) {
                GrantCard(accent, Modifier.focusRequester(firstFocus)) {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
            } else if (notes.isEmpty()) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(58.dp).background(Cc.OrbOff, CircleShape), contentAlignment = Alignment.Center) {
                            CcIcon(CcIcons.Bell, Cc.Muted, 24.dp)
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("You're all caught up", style = sans(16f, 800))
                        Text("New notifications will show up here.", style = sans(12.5f, 600, Cc.Muted))
                    }
                }
            } else {
                val groups = notes.groupBy { it.packageName }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Kicker("${notes.size} active", accent, modifier = Modifier.weight(1f))
                    Text(
                        "Clear all", style = sans(12.5f, 700, accent),
                        modifier = Modifier.padding(bottom = 8.dp).ccClick(8.dp) { LauncherNotificationListener.clearAllNotifications() }.padding(4.dp),
                    )
                }
                LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    var first = true
                    groups.forEach { (pkg, list) ->
                        item(key = "h$pkg") {
                            // v0.4.3: the app name is the at-a-glance anchor —
                            // bigger, bold, and bright (was a small muted mono kicker).
                            // Chris feedback: +25% again (15 → 19sp).
                            Text(appLabel(context, pkg).uppercase(), style = sans(19f, 800, Cc.Ink), modifier = Modifier.padding(top = 6.dp))
                        }
                        items(list, key = { it.key.ifBlank { it.packageName + it.postedMs } }) { n ->
                            val mod = if (first) Modifier.focusRequester(firstFocus) else Modifier
                            first = false
                            NoteRow(n, accent, mod, onOpen = { open(context, n); onClose() }, onDismiss = { LauncherNotificationListener.cancelNotification(n) })
                        }
                    }
                }
            }
            }
            Column(
                Modifier.graphicsLayer { alpha = stage(anim.value, 0.60f, 1f) }
            ) {
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth().drawBehind { drawLine(Cc.Line, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) }.padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(Triple("A", Cc.Ok, "Open"), Triple("X", Cc.Blue, "Dismiss"), Triple("Y", Cc.Warn, "Clear all"), Triple("B", Cc.Bad, "Close")).forEach { (g, c, l) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Glyph(g, c); Spacer(Modifier.width(6.dp)); Text(l.uppercase(), style = mono(11f, 600, Cc.Muted, 0.1f))
                    }
                }
            }
            }
        }
    }
    }
    } // Dialog
    LaunchedEffect(granted, notes.isEmpty()) { runCatching { firstFocus.requestFocus() } }
}

/** Material 3 emphasized easing curves (v0.3.4 panel morph). */
private val EmphasizedDecelerate = androidx.compose.animation.core.CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private val EmphasizedAccelerate = androidx.compose.animation.core.CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

/** Soft outer glow around a rounded rect (same technique as Modifier.glow). */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawGlowRoundRect(
    r: androidx.compose.ui.geometry.Rect, radius: Float, color: Color, blurPx: Float
) {
    if (color.alpha <= 0f || r.width <= 0f) return
    val path = android.graphics.Path().apply {
        addRoundRect(r.left, r.top, r.right, r.bottom, radius, radius, android.graphics.Path.Direction.CW)
    }
    drawIntoCanvas { c ->
        val nc = c.nativeCanvas
        nc.save()
        nc.clipOutPath(path)
        val p = android.graphics.Paint().apply {
            isAntiAlias = true
            this.color = color.copy(alpha = 1f).toArgb()
            setShadowLayer(blurPx * 0.87f, 0f, 0f, color.toArgb())
        }
        nc.drawPath(path, p)
        nc.restore()
    }
}

@Composable
private fun GrantCard(accent: Color, modifier: Modifier, onGrant: () -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
            .border(1.dp, Cc.Warn.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Text("Notification access", style = sans(15f, 800))
        Spacer(Modifier.height(4.dp))
        Text(
            "To list your notifications here, turn on Rift in Notification access. They stay on this device.",
            style = sans(12.5f, 600, Cc.Muted),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "Grant notification access", style = sans(13f, 800, Color.White),
            modifier = modifier.glow(accent.copy(alpha = 0.45f), 18.dp, Pill).background(accent, Pill).ccClick(onClick = onGrant)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun NoteRow(n: PostedNotification, accent: Color, modifier: Modifier, onOpen: () -> Unit, onDismiss: () -> Unit) {
    val sh = RoundedCornerShape(14.dp)
    Row(
        modifier.fillMaxWidth()
            .background(Cc.Card2.copy(alpha = 0.55f), sh)
            .border(1.dp, Cc.Line, sh)
            .onPreviewKeyEvent { e ->
                if (e.type == KeyEventType.KeyDown && e.key == Key.ButtonX) { onDismiss(); true } else false
            }
            .ccClick(14.dp, onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(32.dp).background(Cc.Card2, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            CcIcon(CcIcons.Bell, accent, 16.dp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            // v0.4.3: bigger notification text — title 13 → 15sp, body
            // 11.5 → 13.5sp and regular weight (was 600) so the bold app
            // name above stands out at a glance.
            // Chris feedback: +25% again (title 15 → 19sp, body 13.5 → 17sp).
            Text(n.title.ifBlank { "Notification" }, style = sans(19f, 800), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (n.text.isNotBlank()) Text(n.text, style = sans(17f, 400, Cc.Muted), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Text(SimpleDateFormat("h:mm", Locale.getDefault()).format(Date(n.postedMs)), style = mono(11f, 600, Cc.Muted))
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier.size(28.dp).background(Cc.OrbOff, CircleShape).ccClick(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) { Text("×", style = sans(14f, 800, Cc.Muted)) }
    }
}

private fun appLabel(context: Context, pkg: String): String = runCatching {
    val pm = context.packageManager
    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
}.getOrDefault(pkg)

private fun open(context: Context, n: PostedNotification) {
    val sent = runCatching { n.contentIntent?.send(); n.contentIntent != null }.getOrDefault(false)
    if (!sent) runCatching {
        context.packageManager.getLaunchIntentForPackage(n.packageName)?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
