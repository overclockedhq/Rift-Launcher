package com.overclocked.launcher.ui.components

import androidx.compose.foundation.focusable

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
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
 *
 * B62: the panel is a Dialog now — the same treatment as the B61 social
 * panel (house wrapper from StickNav.kt): separate window / focus owner,
 * so D-pad focus CANNOT escape to the home / library content behind it
 * by construction. The grow-open morph, custom scrim and
 * click-outside-to-close are re-expressed inside it; the animation
 * itself is unchanged.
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
    // B63: kept for call-site compatibility — the panel no longer
    // draws the status pill inside itself (Chris, Dec 8: it doubled
    // the home status bar), so these are currently unused. The home
    // status bar itself is untouched.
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
    // B64: one FocusRequester per focus target — the old single
    // `firstFocus` was attached to the panel container AND to the
    // first note row AND to the GrantCard button, so the open
    // animation, the list and the grant card fought over one
    // attachment (the same defect B59 fixed in the Social panel),
    // and the trailing LaunchedEffect below re-requested it on every
    // empty<->non-empty transition, yanking focus mid-navigation.
    // Now the container, the first row and the grant button each own
    // theirs, and the retry below only places focus when the panel
    // has none (or it sits on the container, which is a dead end for
    // D-pad search — see the B63 note in DiscordFriendsTab).
    val panelFocus = remember { FocusRequester() }
    val firstRowFocus = remember { FocusRequester() }
    val grantFocus = remember { FocusRequester() }
    // Whether focus is anywhere inside the panel (container or a
    // descendant), and whether it sits on the container itself.
    var panelHasFocus by remember { mutableStateOf(false) }
    var containerFocused by remember { mutableStateOf(false) }
    /** The node focus should land on for the current content. */
    fun primaryFocusTarget(): FocusRequester = when {
        !granted -> grantFocus
        notes.isNotEmpty() -> firstRowFocus
        else -> panelFocus
    }
    val shape = RoundedCornerShape(28.dp)

    // v0.3.4/0.3.5: shared element morph out of the status pill. The panel
    // is laid out at its final size; a rounded clip grows from the pill's
    // bounds to the panel's, and the body staggers in. B63: the pill
    // itself is no longer drawn inside the panel (Chris, Dec 8 — it
    // doubled the home status bar); only the morph still grows out of
    // the pill's corner, via the anchor.
    val anim = remember { androidx.compose.animation.core.Animatable(if (previewProgress != null) previewProgress else 0f) }
    LaunchedEffect(visible, previewProgress) {
        if (previewProgress != null) { anim.snapTo(previewProgress); return@LaunchedEffect }
        if (visible) {
            // B62: the panel is a Dialog now — give its window a beat
            // to attach before placing focus (same 50ms pattern as
            // YContextMenu's first-row focus and the B61 social panel).
            // B64: place focus on the first in-panel target for the
            // current state (grant button / first note row), not on
            // the container — D-pad search from a container that
            // encloses every candidate finds nothing. The container
            // is only the fallback when there is no row or button
            // (empty list). If the target isn't attached yet the
            // request fails silently and the retry effect below
            // re-places it.
            kotlinx.coroutines.delay(50)
            runCatching { primaryFocusTarget().requestFocus() }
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

    // B62: the panel is a Dialog now (house wrapper from StickNav.kt
    // — it installs StickNavEffect so the sticks work in this window).
    // Separate window / focus owner: focus search stays inside the
    // panel by construction. usePlatformDefaultWidth=false lets the
    // content measure to the full display (the scrim is fillMaxSize,
    // so the window sizes to the screen); the Dialog's own dismiss
    // paths are all off — the custom scrim handles click-outside, and
    // Back/B/R2 go through the panel's key handler below (a system
    // Back dismiss would close the panel from anywhere). The grow-open
    // morph, custom scrim and click-outside-to-close are re-expressed
    // inside the Dialog; the animation itself is unchanged.
    // onDismissRequest is only a safety net for a system-driven dismiss.
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
    ) {
    androidx.compose.runtime.CompositionLocalProvider(
        com.overclocked.launcher.ui.theme.LocalFocusOutlineReady provides settled
    ) {
    // B65: the scrim must NEVER take D-pad focus. It used to be a
    // house clickable, which is focusable and draws the focus ring
    // at its own bounds — so whenever focus placement missed the
    // first row (or D-pad search wandered onto it), the ring was
    // the whole screen and R2/B/Y went dead, because the key
    // handler lived on the panel container, a sibling the preview
    // dispatch never reaches from here. Tap-to-close is a plain
    // gesture detector now: no focus node, no ring, never a D-pad
    // stop. Same fix in SocialPanel.
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = anim.value }
            .background(Color(0x80080710))
            .focusProperties { canFocus = false }
            .pointerInput(Unit) { detectTapGestures { onClose() } }
    )
    var containerBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    androidx.compose.foundation.layout.BoxWithConstraints(
        Modifier.fillMaxSize()
            .onGloballyPositioned { containerBounds = it.boundsInRoot() }
            // B65: the panel key handler lives HERE, on the root that
            // contains the whole panel, not on the panel container.
            // On the container it sat AFTER focusable() in the
            // modifier chain — nested inside the focus node — so
            // preview dispatch (root down to the focused node) never
            // reached it while the container itself was focused, and
            // R2/B/Y silently died in exactly the state Chris hit.
            // From the root it fires no matter which row, button or
            // the container holds focus. B62: the panel is a Dialog,
            // so Activity-level onKeyDown never fires while it has
            // focus — Y (clear all) and R2 (close) live in the panel
            // so no key goes dead. L1/R1 have no job on this panel
            // (no tabs), so they simply do nothing while it is open
            // instead of cycling the home tabs behind it. B / Back /
            // Escape close; the friend-menu Dialog rule does not
            // apply here (no nested dialog).
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.ButtonB, Key.Back, Key.Escape, Key.ButtonR2 -> { onClose(); true }
                    Key.ButtonY -> { LauncherNotificationListener.clearAllNotifications(); true }
                    else -> false
                }
            }
    ) {
        // v0.4.0: the panel's top-right corner IS the status pill's top-right
        // corner, so the panel docks to the pill and grows out of it.
        // B63: the pill itself is not drawn inside any more — the
        // panel just pops out by itself from that corner.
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
                // B65: tap absorber only — a plain gesture detector,
                // NOT the house clickable. The clickable was focusable
                // and drew the focus ring at the container's bounds,
                // so the empty-state fallback (and any focus miss that
                // landed here) ringed the whole panel. focusable()
                // below still lets the container hold focus for the
                // empty state, it just draws no ring. Taps on empty
                // panel area are consumed here so they never fall
                // through to the scrim and close the panel.
                .pointerInput(Unit) { detectTapGestures { } }
                .focusRequester(panelFocus)
                .focusable()
                // B64: track whether focus is anywhere inside the
                // panel (hasFocus covers the container and its
                // descendants) and whether it sits on the container
                // itself (isFocused) — the retry effect below uses
                // both to decide whether to re-place focus.
                .onFocusChanged { panelHasFocus = it.hasFocus; containerFocused = it.isFocused }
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
                // B63: the status pill is gone from this header (see
                // the note at the bottom of the dialog) — the title
                // takes the full width now, and the panel still docks
                // to the pill's corner (topPad / endPad above).
            }
            Column(
                Modifier.fillMaxWidth().weight(1f).graphicsLayer {
                    val a = stage(anim.value, 0.45f, 0.90f)
                    alpha = a; translationY = (1f - a) * 22.dp.toPx()
                }
            ) {
            if (!granted) {
                GrantCard(accent, Modifier.focusRequester(grantFocus)) {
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
                // B65: attach firstRowFocus by the first note's key,
                // not a `var first` captured in the LazyColumn lambda.
                // The capture reset on every recomposition of the
                // content lambda while items compose lazily, so the
                // requester could end up on the wrong row, several
                // rows, or none — and requestFocus() then failed
                // silently, leaving focus wherever the system put it.
                val firstKey = groups.values.firstOrNull()?.firstOrNull()
                    ?.let { it.key.ifBlank { it.packageName + it.postedMs } }
                LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    groups.forEach { (pkg, list) ->
                        item(key = "h$pkg") {
                            // v0.4.3: the app name is the at-a-glance anchor —
                            // bigger, bold, and bright (was a small muted mono kicker).
                            // Chris feedback: +25% again (15 → 19sp).
                            Text(appLabel(context, pkg).uppercase(), style = sans(19f, 800, Cc.Ink), modifier = Modifier.padding(top = 6.dp))
                        }
                        items(list, key = { it.key.ifBlank { it.packageName + it.postedMs } }) { n ->
                            val mod = if (n.key.ifBlank { n.packageName + n.postedMs } == firstKey) {
                                Modifier.focusRequester(firstRowFocus)
                            } else Modifier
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
        // B63: the status pill (battery %, Wi-Fi, Bluetooth, DND,
        // time) is GONE from inside this panel — Chris, Dec 8: the
        // panel no longer grows out of the same pill, so the copy
        // inside it was a redundant double of the home status bar.
        // The panel still opens the same way (Dialog, grow-open
        // morph out of the pill's corner via the anchor, custom
        // scrim, R2/B/Back close, Y clear all) — it just pops out
        // by itself now. The home status bar is untouched. (B62 had
        // drawn the pill here, inside the dialog window, because a
        // main-window pill can never draw above a dialog window —
        // that reason is gone with the pill itself.)
    }
    }
    } // Dialog
    // B64: focus retry (same 120ms pattern as the Discord tab's B63
    // retry): the 50ms open request can fire before the dialog window
    // attaches and silently do nothing, and the first row may not be
    // composed yet when it fires — so re-place focus ~120ms after
    // the content settles. It fires only when the panel currently has
    // no focus, or focus sits on the container (a dead end for D-pad
    // search); it never yanks focus off a row or button the user is
    // already on, and a notification arriving mid-navigation (notes
    // 1 -> 2, isEmpty unchanged) doesn't restart it. Renders only:
    // previewProgress pins the morph, so there is no window to focus.
    LaunchedEffect(granted, notes.isEmpty()) {
        if (previewProgress != null) return@LaunchedEffect
        kotlinx.coroutines.delay(120)
        if (!panelHasFocus || containerFocused) {
            runCatching { primaryFocusTarget().requestFocus() }
        }
        // B65: one more attempt after the morph settles. The 120ms
        // request can still miss if the first row hasn't composed
        // yet, and with no further retry focus stayed wrong for the
        // whole open. Same guard — never yanks focus off a row.
        kotlinx.coroutines.delay(380)
        if (!panelHasFocus || containerFocused) {
            runCatching { primaryFocusTarget().requestFocus() }
        }
    }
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
