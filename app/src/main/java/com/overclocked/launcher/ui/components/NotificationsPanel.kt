package com.overclocked.launcher.ui.components

import androidx.compose.foundation.focusable

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.storage.StorageManager
import android.provider.DocumentsContract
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
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.ui.theme.LocalOverlayChrome
import androidx.compose.foundation.border
import com.overclocked.launcher.ui.theme.rememberOverlayChrome
import com.overclocked.launcher.ui.theme.themedOverlayCard
import com.overclocked.launcher.services.LauncherNotificationListener
import com.overclocked.launcher.services.PostedNotification
import com.overclocked.launcher.services.ScrapeProgressCenter
import com.overclocked.launcher.data.UpdateAlerts
import com.overclocked.launcher.data.AppUpdate
import com.overclocked.launcher.data.DownloadManager
import com.overclocked.launcher.data.DownloadsHub
import android.widget.Toast
import kotlinx.coroutines.launch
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
    /**
     * Chris, Dec 12: selecting the scrape-progress item returns to
     * the SteamGridDB artwork screen. The caller closes the panel
     * and navigates; default keeps renders/previews inert.
     */
    onOpenScraper: () -> Unit = {},
    /**
     * 0.5.6: a Downloads update-alert entry lands on Settings ->
     * Downloads. The caller closes the panel and navigates.
     */
    onOpenDownloads: () -> Unit = {},
    /** Paparazzi draws the panel in the test composition instead of a Dialog window. */
    previewInline: Boolean = false,
    /** Render the first row focused so the accent bar and dismiss x are visible. */
    previewForceFocus: Boolean = false,
) {
    val context = LocalContext.current
    val live by LauncherNotificationListener.notifications.collectAsState()
    val sourceNotes = preview ?: live
    var goneKeys by remember { mutableStateOf(setOf<String>()) }
    var dismissStarted by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var removalBusy by remember { mutableStateOf(false) }
    var pendingClose by remember { mutableStateOf(false) }
    var clockMs by remember { mutableStateOf(0L) }
    val notes = sourceNotes.filter { noteKey(it) !in goneKeys }
    LaunchedEffect(dismissStarted) {
        if (dismissStarted.isEmpty()) return@LaunchedEffect
        while (dismissStarted.isNotEmpty()) {
            clockMs = android.os.SystemClock.uptimeMillis()
            kotlinx.coroutines.delay(16)
        }
    }
    // Chris, Dec 12: live scrape progress rides at the top of the
    // panel while a scrape runs in the background.
    val scrapeItem by ScrapeProgressCenter.item.collectAsState()
    // 0.5.6: Downloads update alerts are internal entries (not
    // system notifications): they render above the posted list
    // and show even without notification access.
    val updateAlerts by UpdateAlerts.entries(context).collectAsState(initial = emptyList())
    // Blade-first downloads (Chris, Dec 16): live download
    // progress rides in the notification center too — active
    // tasks with their %, finished emulator APKs one A-press
    // from the installer. Same internal-entry treatment as the
    // update alerts (shows without notification access).
    val downloadTasks by DownloadManager.tasks.collectAsState()
    val downloadRows = downloadTasks.values
        .filter { it.status != DownloadManager.Status.CANCELLED }
        .sortedWith(
            compareByDescending<DownloadManager.TaskState> { it.isActive }
                .thenByDescending { it.finishedAtMs }
        )
    val panelScope = androidx.compose.runtime.rememberCoroutineScope()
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
    // theirs, and the watcher below only places focus when the panel
    // has none (or it sits on the container, which is a dead end for
    // D-pad search — see the B63 note in DiscordFriendsTab).
    val panelFocus = remember { FocusRequester() }
    val firstRowFocus = remember { FocusRequester() }
    val grantFocus = remember { FocusRequester() }
    val progressFocus = remember { FocusRequester() }
    val downloadsFocus = remember { FocusRequester() }
    val alertFocus = remember { FocusRequester() }
    // Whether focus is anywhere inside the panel (container or a
    // descendant), and whether it sits on the container itself.
    var panelHasFocus by remember { mutableStateOf(false) }
    var containerFocused by remember { mutableStateOf(false) }
    /** The node focus should land on for the current content. */
    fun primaryFocusTarget(): FocusRequester = when {
        // The progress item sits above every notification row, so
        // it is the first D-pad stop while a scrape is showing;
        // update-alert entries come next (they are Rift's own and
        // actionable without notification access).
        scrapeItem != null -> progressFocus
        downloadRows.isNotEmpty() -> downloadsFocus
        updateAlerts.isNotEmpty() -> alertFocus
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
            // request fails silently and the focus watcher below
            // re-places it.
            kotlinx.coroutines.delay(50)
            runCatching { primaryFocusTarget().requestFocus() }
            anim.animateTo(1f, androidx.compose.animation.core.tween(320, easing = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)))
        } else {
            anim.animateTo(0f, androidx.compose.animation.core.tween(200, easing = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0f, 0.6f, 1f)))
            onClosed()
        }
    }
    val anchor = LocalStatusPillAnchor.current
    var panelBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    val settled by remember { androidx.compose.runtime.derivedStateOf { anim.value >= 0.999f } }
    LaunchedEffect(previewForceFocus, notes.size, previewProgress) {
        if (previewForceFocus && notes.isNotEmpty()) {
            kotlinx.coroutines.delay(40)
            runCatching { firstRowFocus.requestFocus() }
        }
    }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val overlay = rememberOverlayChrome()
    val panelRadiusPx = with(density) { (if (overlay.themed) overlay.morphRadius else 28.dp).toPx() }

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
    val panelBody: @Composable () -> Unit = {
    androidx.compose.runtime.CompositionLocalProvider(
        com.overclocked.launcher.ui.theme.LocalFocusOutlineReady provides settled,
        LocalOverlayChrome provides overlay,
    ) {
    // B65: the key handler lives on this root Box, not the panel
    // container. Preview key events travel root -> focused node, so
    // B / R2 / Y now work no matter which node inside the panel
    // holds focus (same fix as the Social panel, Chris Dec 11).
    Box(
        Modifier.fillMaxSize()
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                // B62: the panel is a Dialog now, so Activity-level
                // onKeyDown never fires while it has focus — Y
                // (clear all) and R2 (close) live HERE, on the
                // panel's own key handler, so no key goes dead.
                // L1/R1 have no job on this panel (no tabs), so
                // they simply do nothing while it is open instead
                // of cycling the home tabs behind it. B / Back /
                // Escape close; the friend-menu Dialog rule does
                // not apply here (no nested dialog).
                when (e.key) {
                    Key.ButtonY -> {
                        if (!removalBusy && notes.isNotEmpty()) {
                            removalBusy = true
                            panelScope.launch {
                                val ordered = notes.toList()
                                val start = android.os.SystemClock.uptimeMillis()
                                ordered.forEachIndexed { index, note ->
                                    dismissStarted = dismissStarted + (noteKey(note) to (start + index * 55L))
                                }
                                kotlinx.coroutines.delay((ordered.size - 1).coerceAtLeast(0) * 55L + 550L)
                                goneKeys = goneKeys + ordered.map { noteKey(it) }
                                dismissStarted = emptyMap()
                                if (preview == null) {
                                    LauncherNotificationListener.clearAllNotifications()
                                    UpdateAlerts.clearAll(context)
                                }
                                removalBusy = false
                                if (pendingClose) {
                                    pendingClose = false
                                    onClose()
                                }
                            }
                        }
                        true
                    }
                    Key.ButtonB, Key.Back, Key.Escape, Key.ButtonR2 -> {
                        if (removalBusy) pendingClose = true else onClose()
                        true
                    }
                    else -> false
                }
            }
    ) {
    // Scrim: tap anywhere outside the panel to close. B65:
    // detectTapGestures, NOT the theme clickable — that wrapper is
    // focusable and draws the focus ring at the node's bounds, so
    // focus landing here drew a ring around the whole screen
    // (Chris, Dec 11). A tap gesture creates no focus target.
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = anim.value }
            .background(Color(0x7A050408))
            .pointerInput(Unit) { detectTapGestures { onClose() } }
    )
    var containerBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { containerBounds = it.boundsInRoot() }) {
        // v0.4.0: the panel's top-right corner IS the status pill's top-right
        // corner, so the panel docks to the pill and grows out of it.
        // B63: the pill itself is not drawn inside any more — the
        // panel just pops out by itself from that corner.
        val cb = containerBounds
        val pillNow = anchor?.bounds?.takeIf { cb != null }?.translate(-cb!!.left, -cb.top)
        val rootW = constraints.maxWidth.toFloat()
        val config = androidx.compose.ui.platform.LocalConfiguration.current
        val fit = minOf(config.screenWidthDp / 1920f, config.screenHeightDp / 1080f)
        fun px(v: Float) = (v * fit).dp
        val topPad = pillNow?.let { with(density) { it.top.coerceAtLeast(0f).toDp() } } ?: 14.dp
        val endPad = pillNow?.let { with(density) { (rootW - it.right).coerceAtLeast(0f).toDp() } } ?: 22.dp
        Column(
            Modifier
                .align(Alignment.Center)
                .width(px(1640f))
                .height(px(840f))
                .graphicsLayer {
                    val t = anim.value
                    translationY = -24f * fit * (1f - t)
                    val s = 0.96f + 0.04f * t
                    scaleX = s
                    scaleY = s
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
                    alpha = (t / 0.55f).coerceIn(0f, 1f)
                }
                .onGloballyPositioned { panelBounds = it.boundsInRoot() }
                // Accent glow and glass surface drawn on the morphing rect.
                .drawBehind {
                    val t = anim.value
                    val (r, rad) = morphRect(t, size.width, size.height)
                    val glowColor = if (overlay.themed) overlay.themeAccent else accent
                    drawGlowRoundRect(r, rad, glowColor.copy(alpha = androidx.compose.ui.util.lerp(0.32f, 0.18f, t)), androidx.compose.ui.util.lerp(14.dp.toPx(), 40.dp.toPx(), t))
                }
                .clip(RoundedCornerShape(px(28f)))
                .drawBehind {
                    val t = anim.value.coerceIn(0f, 1f)
                    val cr = androidx.compose.ui.geometry.CornerRadius(28f * fit)
                    drawRoundRect(Color(0xF7121116), cornerRadius = cr)
                    drawRect(
                        Brush.radialGradient(
                            listOf(accent.copy(alpha = 0.10f * t), Color.Transparent),
                            Offset(size.width * 0.5f, 0f),
                            size.width * 0.47f,
                        ),
                    )
                    drawRoundRect(
                        Color.White.copy(alpha = 0.12f),
                        cornerRadius = cr,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()),
                    )
                }
                // B65: tap absorber only — NOT the theme clickable
                // (focusable + ring at panel bounds whenever focus
                // stranded on the container; Chris, Dec 11).
                // detectTapGestures eats taps on the panel
                // background so they don't reach the scrim, without
                // creating a focus target. The plain focusable()
                // below stays as the invisible focus anchor for the
                // empty state — it draws no ring.
                .pointerInput(Unit) { detectTapGestures { } }
                .focusRequester(panelFocus)
                .focusable()
                // B64: track whether focus is anywhere inside the
                // panel (hasFocus covers the container and its
                // descendants) and whether it sits on the container
                // itself (isFocused) — the watcher below uses both
                // to decide whether to re-place focus.
                .onFocusChanged { panelHasFocus = it.hasFocus; containerFocused = it.isFocused }
                .padding(start = px(48f), end = px(48f), top = px(28f), bottom = px(16f))
        ) {
            Row(
                Modifier.fillMaxWidth().height(px(96f)).graphicsLayer {
                    val a = stage(anim.value, 0.18f, 0.75f)
                    alpha = a
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Notifications",
                        style = riftTitle(44f * canvasScale(), 600, Cc.Ink, 1.14f),
                    )
                    Spacer(Modifier.height(px(6f)))
                    Text(
                        "Opened with ${controllerKeyName("R2", LocalControllerType.current)}. Press ${controllerKeyName("R2", LocalControllerType.current)} or ${controllerKeyName("B", LocalControllerType.current)} to close.",
                        style = sans(17f * canvasScale(), 500, Color(0xFF8F8D99)),
                    )
                }
                Text("${notes.size} active", style = mono(14f * canvasScale(), 500, Color(0xFF8F8D99), 0.09f))
                Spacer(Modifier.width(px(28f)))
                Text(
                    "Clear all",
                    style = sans(20f * canvasScale(), 600, if (notes.isEmpty()) accent.copy(alpha = 0.35f) else accent),
                    modifier = Modifier
                        .ccClick(8.dp) {
                            if (!removalBusy && notes.isNotEmpty()) {
                                removalBusy = true
                                panelScope.launch {
                                    val ordered = notes.toList()
                                    val start = android.os.SystemClock.uptimeMillis()
                                    ordered.forEachIndexed { index, note ->
                                        dismissStarted = dismissStarted + (noteKey(note) to (start + index * 55L))
                                    }
                                    kotlinx.coroutines.delay((ordered.size - 1).coerceAtLeast(0) * 55L + 550L)
                                    goneKeys = goneKeys + ordered.map { noteKey(it) }
                                    dismissStarted = emptyMap()
                                    if (preview == null) {
                                        LauncherNotificationListener.clearAllNotifications()
                                        UpdateAlerts.clearAll(context)
                                    }
                                    removalBusy = false
                                }
                            }
                        }
                        .padding(vertical = px(8f)),
                )
            }
            Column(
                Modifier.fillMaxWidth().weight(1f).graphicsLayer {
                    val a = stage(anim.value, 0.45f, 0.90f)
                    alpha = a; translationY = (1f - a) * 22.dp.toPx()
                }
            ) {
            // Dec 15 scroll fix: scrape progress and update alerts
            // used to sit OUTSIDE the LazyColumn as fixed siblings,
            // so with two emulator-update alerts present the notes
            // list was squeezed to a sliver and D-pad focus could
            // not travel past the fixed rows to the notes below
            // (Chris's repro). Everything now scrolls as ONE list:
            // finger scroll and D-pad focus both traverse scrape,
            // update alerts, and notifications in order.
            val listState = androidx.compose.foundation.lazy.rememberLazyListState()
            LaunchedEffect(listState) {
                androidx.compose.runtime.snapshotFlow {
                    Triple(listState.firstVisibleItemIndex, listState.layoutInfo.totalItemsCount, listState.layoutInfo.viewportSize.height)
                }.collect { (first, total, viewport) ->
                    android.util.Log.d("RiftNotifScroll", "first=$first total=$total viewportH=$viewport alerts=${updateAlerts.size} notes=${notes.size}")
                }
            }
            val groups = notes.groupBy { it.packageName }
            // B65: first-row identity computed, not a mutated
            // `var first` — LazyColumn item lambdas re-run on
            // recomposition (every morph frame), so the flag
            // could attach firstRowFocus to the wrong row or
            // detach it mid-flight.
            val firstNoteKey = groups.values.firstOrNull()?.firstOrNull()
                ?.let { it.key.ifBlank { it.packageName + it.postedMs } }
            LazyColumn(
                Modifier.fillMaxWidth().weight(1f),
                state = listState,
            ) {
                scrapeItem?.let { item ->
                    item(key = "scrape") {
                        ScrapeProgressRow(item, accent, Modifier.focusRequester(progressFocus)) {
                            onOpenScraper()
                            onClose()
                        }
                    }
                }
                if (downloadRows.isNotEmpty()) {
                    item(key = "downloads-head") { Kicker("Downloads", accent) }
                    items(downloadRows, key = { "dl-${it.id}" }) { task ->
                        DownloadRow(
                            task = task,
                            accent = accent,
                            modifier = if (task.id == downloadRows.first().id) Modifier.focusRequester(downloadsFocus) else Modifier,
                            onInstall = { location ->
                                when (DownloadsHub.installApk(context, location)) {
                                    AppUpdate.InstallResult.Started -> {
                                        DownloadManager.dismiss(task.id)
                                        onClose()
                                    }
                                    AppUpdate.InstallResult.NeedsUnknownSources ->
                                        Toast.makeText(context, "Allow Rift to install apps (system Settings), then tap Install again", Toast.LENGTH_LONG).show()
                                    AppUpdate.InstallResult.Failed ->
                                        Toast.makeText(context, "Couldn't open the installer for ${task.label}", Toast.LENGTH_LONG).show()
                                }
                            },
                            onOpenDownloads = { onOpenDownloads(); onClose() },
                            onCancelOrDismiss = {
                                if (task.isActive) DownloadManager.cancel(task.id)
                                else DownloadManager.dismiss(task.id)
                            },
                        )
                    }
                }
                if (updateAlerts.isNotEmpty()) {
                    item(key = "alerts-head") { Kicker("Downloads updates", accent) }
                    items(updateAlerts, key = { "alert-${it.id}" }) { alert ->
                        UpdateAlertRow(
                            alert = alert,
                            accent = accent,
                            modifier = if (alert.id == updateAlerts.first().id) Modifier.focusRequester(alertFocus) else Modifier,
                            onOpen = { onOpenDownloads(); onClose() },
                            onDismiss = { panelScope.launch { UpdateAlerts.dismiss(context, alert.id) } },
                        )
                    }
                }
                if (!granted) {
                    item(key = "grant") {
                        GrantCard(accent, Modifier.focusRequester(grantFocus)) {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        }
                    }
                } else if (notes.isEmpty()) {
                    // With downloads or update alerts above, there
                    // is no "caught up" state to show — they ARE
                    // the content.
                    if (updateAlerts.isEmpty() && downloadRows.isEmpty()) {
                        item(key = "empty") {
                            Box(Modifier.fillMaxWidth().padding(vertical = 36.dp), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(Modifier.size(48.dp).background(Cc.OrbOff, CircleShape), contentAlignment = Alignment.Center) {
                                        CcIcon(CcIcons.Bell, Cc.Muted, 20.dp)
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Text("You're all caught up", style = riftTitle(38f * canvasScale(), 500))
                                    Text("No active notifications.", style = sans(18f * canvasScale(), 500, Color(0xFF8F8D99)))
                                }
                            }
                        }
                    }
                } else {
                    groups.forEach { (pkg, list) ->
                        item(key = "h$pkg") {
                            // Compact group label (Dec 15 mockup):
                            // slim uppercase app name, was 19sp.
                            Row(
                                Modifier.fillMaxWidth().height(px(38f)),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(appLabel(context, pkg).uppercase(), style = mono(14f * canvasScale(), 500, Color(0xFFC9C6D1), 0.09f))
                                Spacer(Modifier.width(px(12f)))
                                Text("${list.size}", style = mono(14f * canvasScale(), 500, Color(0xFF8F8D99), 0.09f))
                            }
                            Box(Modifier.fillMaxWidth().height(1.dp).background(Cc.Line))
                        }
                        items(list, key = { it.key.ifBlank { it.packageName + it.postedMs } }) { n ->
                            val key = noteKey(n)
                            val mod = if (key == firstNoteKey) Modifier.focusRequester(firstRowFocus) else Modifier
                            val started = dismissStarted[key]
                            val elapsed = if (started == null) null else (clockMs - started).coerceAtLeast(0L)
                            NoteRow(
                                n,
                                accent,
                                mod,
                                forceFocused = previewForceFocus && key == firstNoteKey,
                                dismissElapsedMs = elapsed,
                                closeT = if (visible) 0f else (1f - anim.value),
                                rowIndexFromEnd = notes.indexOf(n).let { notes.lastIndex - it },
                                onOpen = { open(context, n); onClose() },
                                onDismiss = {
                                    if (!removalBusy) {
                                        removalBusy = true
                                        val next = notes.getOrNull(notes.indexOf(n) + 1) ?: notes.getOrNull(notes.indexOf(n) - 1)
                                        dismissStarted = dismissStarted + (key to android.os.SystemClock.uptimeMillis())
                                        panelScope.launch {
                                            kotlinx.coroutines.delay(550)
                                            goneKeys = goneKeys + key
                                            dismissStarted = dismissStarted - key
                                            if (preview == null) LauncherNotificationListener.cancelNotification(n)
                                            removalBusy = false
                                            if (pendingClose) {
                                                pendingClose = false
                                                onClose()
                                            }
                                        }
                                        next
                                    }
                                },
                            )
                        }
                    }
                }
            }
            }
            Column(
                Modifier.graphicsLayer { alpha = stage(anim.value, 0.60f, 1f) }
            ) {
            Spacer(Modifier.height(px(12f)))
            Row(
                Modifier.fillMaxWidth().height(px(66f)).drawBehind { drawLine(Cc.Line, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) },
                horizontalArrangement = Arrangement.spacedBy(px(22f)), verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(Triple("A", Cc.Ok, "Open"), Triple("X", Color(0xFF6F9DF2), "Dismiss"), Triple("Y", Color(0xFFE5C15B), "Clear all"), Triple("B", accent, "Close")).forEach { (g, c, l) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(px(28f)).border(px(1.5f), c, CircleShape), contentAlignment = Alignment.Center) {
                            Text(g, style = sans(14f * canvasScale(), 500, c))
                        }
                        Spacer(Modifier.width(px(10f)))
                        Text(l.uppercase(), style = mono(13f * canvasScale(), 500, Color(0xFFB7B4C1), 0.07f))
                    }
                }
                Spacer(Modifier.weight(1f))
                Text("R2 CLOSE", style = mono(13f * canvasScale(), 500, Color(0xFF8F8D99), 0.09f))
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
    }
    }
    if (previewInline) {
        panelBody()
    } else {
        Dialog(
            onDismissRequest = onClose,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            val dialogView = androidx.compose.ui.platform.LocalView.current
            androidx.compose.runtime.SideEffect {
                val window = (dialogView.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
                if (window != null) {
                    androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
                    window.setLayout(
                        android.view.WindowManager.LayoutParams.MATCH_PARENT,
                        android.view.WindowManager.LayoutParams.MATCH_PARENT,
                    )
                    window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
                    window.setDimAmount(0f)
                    window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    if (android.os.Build.VERSION.SDK_INT >= 31) window.setBackgroundBlurRadius(0)
                }
            }
            Box(Modifier.fillMaxSize()) { panelBody() }
        }
    }
    // B65: focus watcher (replaces the B64 one-shot 120ms retry).
    // The one-shot retry lost races Chris hit Dec 11: the first row
    // not composed yet when it fired, or the focused row leaving
    // composition later (dismissed, list replaced), stranded focus
    // on the container/scrim with nothing left to re-place it. This
    // loop re-checks while the panel is open and only acts when
    // focus is nowhere in the panel or stranded on the container,
    // so it never yanks focus off a row/button the user is on; a
    // notification arriving mid-navigation changes nothing. Empty
    // state: the target IS the container anchor (invisible, no
    // ring), so the loop idles. Renders only: previewProgress pins
    // the morph, so there is no window to focus.
    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        if (previewProgress != null && !previewForceFocus) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(90)
            val target = primaryFocusTarget()
            if (!panelHasFocus) {
                val placed = runCatching { target.requestFocus(); true }.getOrDefault(false)
                if (!placed) runCatching { panelFocus.requestFocus() }
            } else if (containerFocused && target !== panelFocus) {
                // Fails silently while the first row isn't composed
                // yet; the next tick retries once it exists.
                runCatching { target.requestFocus() }
            }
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
            .themedOverlayCard(16.dp, Color.Black.copy(alpha = 0.28f), Cc.Warn.copy(alpha = 0.4f))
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

/**
 * 0.5.6: one Downloads update-alert entry — same row language as
 * [NoteRow]. A opens Downloads, X dismisses the entry.
 */
@Composable
private fun UpdateAlertRow(
    alert: UpdateAlerts.AlertEntry,
    accent: Color,
    modifier: Modifier,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    val kindColor = if (alert.kind == "driver") Color(0xFFC258A0) else Color(0xFF4CC9E8)
    Row(
        modifier.fillMaxWidth()
            .themedOverlayCard(14.dp, Cc.Card2.copy(alpha = 0.55f), kindColor.copy(alpha = 0.45f))
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.ButtonA, Key.Enter, Key.NumPadEnter, Key.DirectionCenter -> { onOpen(); true }
                    Key.ButtonX -> { onDismiss(); true }
                    else -> false
                }
            }
            .ccClick(14.dp, onClick = onOpen)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (alert.kind == "emulator") {
            val emuId = alert.key.removePrefix("emu:")
            val entry = com.overclocked.launcher.data.EmulatorCatalog.byId(emuId)
            EmulatorLogoTile(
                name = alert.name,
                id = emuId,
                logoUrl = entry?.logoUrl,
                logoRes = entry?.logoRes,
                size = 26.dp,
                corner = 8.dp,
                letter = alert.name.take(1).uppercase(),
                maxDim = 96,
            )
        } else {
            Box(Modifier.size(26.dp).background(Cc.Card2, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                CcIcon(CcIcons.Ram, kindColor, 13.dp)
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(alert.name, style = riftTitle(15.5f, 700), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "Version ${alert.tag} is out — open Downloads to grab it",
                style = sans(12.5f, 400, Cc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(SimpleDateFormat("h:mm", Locale.getDefault()).format(Date(alert.atMs)), style = mono(11f, 600, Cc.Muted))
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier.size(24.dp).focusProperties { canFocus = false }.ccClick(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) { Text("×", style = sans(16f, 500, Cc.Muted)) }
    }
}

private fun noteKey(n: PostedNotification) = n.key.ifBlank { n.packageName + n.postedMs }

private fun dismissEase(t: Float): Float {
    // cubic-bezier(.3, 0, .65, 1) approximation via the unit curve sample used by the prototype timing.
    val x = t.coerceIn(0f, 1f)
    return 1f - (1f - x) * (1f - x) * (1f - 0.35f * x)
}

@Composable
private fun NoteRow(
    n: PostedNotification,
    accent: Color,
    modifier: Modifier,
    forceFocused: Boolean = false,
    dismissElapsedMs: Long? = null,
    closeT: Float = 0f,
    rowIndexFromEnd: Int = 0,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    var focusedNow by remember { mutableStateOf(false) }
    val focused = focusedNow || forceFocused
    val focusT by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(230, easing = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)),
        label = "note-focus",
    )
    val compact = n.text.isBlank()
    val fit = canvasScale()
    fun px(v: Float) = (v * fit).dp
    val dismissT = dismissElapsedMs?.let { dismissEase((it / 280f).coerceIn(0f, 1f)) } ?: 0f
    val fadeT = dismissElapsedMs?.let { (((it - 196f) / 84f).coerceIn(0f, 1f)) } ?: 0f
    val collapseT = dismissElapsedMs?.let { (((it - 200f) / 340f).coerceIn(0f, 1f)) } ?: 0f
    val closeDelay = (rowIndexFromEnd.coerceAtMost(8) * 8f)
    val rowClose = if (closeT <= 0f) 0f else ((closeT * 200f - closeDelay) / 136f).coerceIn(0f, 1f)
    val baseHeight = if (compact) 66f else 80f
    Row(
        modifier.fillMaxWidth()
            .height(px(baseHeight * (1f - collapseT)))
            .graphicsLayer {
                translationX = dismissT * size.width * 1.10f
                alpha = (1f - fadeT) * (1f - rowClose)
                translationY = -10f * fit * rowClose
            }
            .background(
                Brush.horizontalGradient(
                    listOf(accent.copy(alpha = 0.16f * focusT), accent.copy(alpha = 0.035f * focusT)),
                ),
            )
            .drawBehind {
                if (focusT > 0f) {
                    drawRect(
                        accent.copy(alpha = focusT),
                        topLeft = Offset(0f, 12f * fit),
                        size = androidx.compose.ui.geometry.Size(3f * fit, (size.height - 24f * fit).coerceAtLeast(0f)),
                    )
                }
                drawLine(Cc.Line, Offset(0f, size.height), Offset(size.width, size.height), 1f)
            }
            .onFocusChanged { focusedNow = it.isFocused || it.hasFocus }
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.ButtonA, Key.Enter, Key.NumPadEnter, Key.DirectionCenter -> { onOpen(); true }
                    Key.ButtonX -> { onDismiss(); true }
                    else -> false
                }
            }
            .ccClick(0.dp, onClick = onOpen)
            .padding(start = px(20f), end = px(12f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(px(40f))
                .graphicsLayer { val s = 1f + 0.06f * focusT; scaleX = s; scaleY = s }
                .background(accent.copy(alpha = 0.10f + 0.08f * focusT), RoundedCornerShape(px(8f))),
            contentAlignment = Alignment.Center,
        ) {
            CcIcon(CcIcons.Bell, if (n.packageName.contains("discord")) Color(0xFF9299F5) else accent, px(24f))
        }
        Spacer(Modifier.width(px(20f)))
        Column(Modifier.weight(1f)) {
            Text(n.title.ifBlank { "Notification" }, style = riftTitle(24f * fit, 500), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (n.text.isNotBlank()) Text(n.text, style = sans(17f * fit, 400, Color(0xFF8F8D99)), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(px(12f)))
        Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(n.postedMs)), style = mono(15f * fit, 400, Color(0xFF8F8D99)))
        Box(
            Modifier.width(px(44f)).height(px(52f)).focusProperties { canFocus = false }.graphicsLayer { alpha = focusT }.ccClick(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) { Text("×", style = sans(21f * fit, 400, Color(0xFF8F8D99))) }
    }
}

private fun appLabel(context: Context, pkg: String): String = runCatching {
    val pm = context.packageManager
    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
}.getOrElse {
    when {
        pkg == "com.overclocked.launcher" -> "Rift"
        pkg.contains("discord") -> "Discord"
        else -> pkg
    }
}

/**
 * Chris, Dec 12: the scrape-progress item. Same row language as
 * [NoteRow] (glass card, accent icon tile), plus a progress bar
 * and percentage that update live while the scrape runs in the
 * background. A / tap returns to the SteamGridDB artwork screen.
 */
@Composable
private fun ScrapeProgressRow(item: ScrapeProgressCenter.Item, accent: Color, modifier: Modifier, onOpen: () -> Unit) {
    val barColor = when {
        item.running -> accent
        item.finishedOk -> Cc.Ok
        else -> Cc.Bad
    }
    Column(
        modifier.fillMaxWidth()
            .themedOverlayCard(14.dp, Cc.Card2.copy(alpha = 0.55f), accent.copy(alpha = 0.45f))
            .onPreviewKeyEvent { e ->
                if (e.type == KeyEventType.KeyDown &&
                    (e.key == Key.ButtonA || e.key == Key.Enter || e.key == Key.NumPadEnter || e.key == Key.DirectionCenter)
                ) { onOpen(); true } else false
            }
            .ccClick(14.dp, onClick = onOpen)
            .padding(horizontal = 11.dp, vertical = 7.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(26.dp).background(Cc.Card2, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                CcIcon(CcIcons.Bell, accent, 13.dp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.title, style = sans(15.5f, 700), maxLines = 1, overflow = TextOverflow.Ellipsis)
                val sub = when {
                    item.running && item.detail.isNotBlank() -> item.detail
                    item.running -> "Scraping in the background…"
                    else -> item.detail
                }
                if (sub.isNotBlank()) Text(sub, style = sans(12.5f, 400, Cc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            Text("${item.percent}%", style = mono(13f, 700, barColor))
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier.fillMaxWidth().height(6.dp)
                .background(Cc.OrbOff, RoundedCornerShape(3.dp))
        ) {
            Box(
                Modifier.fillMaxWidth(item.fraction).height(6.dp)
                    .background(barColor, RoundedCornerShape(3.dp))
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            if (item.running) "${item.done} of ${item.total} · press ${controllerKeyName("A", LocalControllerType.current)} to open the scraper"
            else "${item.done} of ${item.total}",
            style = mono(11f, 600, Cc.Muted)
        )
    }
}

/**
 * Blade-first download row (Chris, Dec 16): live % while a
 * download runs; A on a finished emulator APK opens the
 * installer, A on anything else opens Downloads; X cancels an
 * active download or dismisses a finished one. Mirrors
 * [ScrapeProgressRow]'s shape so progress reads the same way.
 */
@Composable
private fun DownloadRow(
    task: DownloadManager.TaskState,
    accent: Color,
    modifier: Modifier,
    onInstall: (String) -> Unit,
    onOpenDownloads: () -> Unit,
    onCancelOrDismiss: () -> Unit,
) {
    val downloading = task.status == DownloadManager.Status.DOWNLOADING
    val queued = task.status == DownloadManager.Status.QUEUED
    val done = task.status == DownloadManager.Status.DONE
    val failed = task.status == DownloadManager.Status.FAILED
    val installable = done && task.kind == DownloadManager.Kind.EMULATOR &&
        task.resultLocation != null
    val barColor = when {
        failed -> Cc.Bad
        done -> Cc.Ok
        else -> accent
    }
    val percent = if (task.progress < 0f) null else (task.progress * 100).toInt()
    fun primary() {
        if (installable) onInstall(task.resultLocation!!) else onOpenDownloads()
    }
    Column(
        modifier.fillMaxWidth()
            .themedOverlayCard(14.dp, Cc.Card2.copy(alpha = 0.55f), barColor.copy(alpha = 0.45f))
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.ButtonA, Key.Enter, Key.NumPadEnter, Key.DirectionCenter -> { primary(); true }
                    Key.ButtonX -> { onCancelOrDismiss(); true }
                    else -> false
                }
            }
            .ccClick(14.dp, onClick = { primary() })
            .padding(horizontal = 11.dp, vertical = 7.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(26.dp).background(Cc.Card2, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                CcIcon(CcIcons.Bell, barColor, 13.dp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(task.label, style = sans(15.5f, 700), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    when {
                        downloading -> "Downloading…"
                        queued -> "Queued"
                        installable -> "Ready to install — press ${controllerKeyName("A", LocalControllerType.current)} to install"
                        done -> "Saved — open Downloads to import it"
                        else -> "Download failed — open Downloads to retry"
                    },
                    style = sans(12.5f, 400, Cc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                when {
                    downloading && percent != null -> "$percent%"
                    downloading -> "…"
                    done -> "Done"
                    failed -> "Failed"
                    else -> ""
                },
                style = mono(13f, 700, barColor)
            )
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(24.dp).background(Cc.OrbOff, CircleShape).focusProperties { canFocus = false }
                    .ccClick(onClick = onCancelOrDismiss),
                contentAlignment = Alignment.Center,
            ) { Text("×", style = sans(12f, 800, Cc.Muted)) }
        }
        if (task.isActive) {
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier.fillMaxWidth().height(6.dp)
                    .background(Cc.OrbOff, RoundedCornerShape(3.dp))
            ) {
                Box(
                    Modifier.fillMaxWidth(if (task.progress < 0f) 0f else task.progress).height(6.dp)
                        .background(barColor, RoundedCornerShape(3.dp))
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "press ${controllerKeyName("X", LocalControllerType.current)} to cancel · ${controllerKeyName("A", LocalControllerType.current)} opens Downloads",
                style = mono(11f, 600, Cc.Muted)
            )
        }
    }
}

/**
 * Open a notification the way Android does (Chris, Dec 12): fire
 * its content intent — a finished download opens its install/file,
 * a Play Store notification opens Play Store. The send carries
 * the background-activity-launch opt-in (API 34+): without it,
 * sending another app's content intent from a listener can be
 * silently dropped by BAL rules, which is how A used to just
 * close the panel. Fallbacks, in order: launch the posting app;
 * for system storage notifications (the USB-drive one, posted by
 * "android", which has no launcher activity) open Files at the
 * drive; last resort, that app's notification settings — A
 * always lands somewhere real.
 */
private fun open(context: Context, n: PostedNotification) {
    val pi = n.contentIntent
    // Diagnostics (big PR): BAL drops are silent, so log every step
    // — one logcat pass (tag RiftNotif) names the failure mode.
    android.util.Log.d("RiftNotif", "open pkg=${n.packageName} pi=${pi != null}")
    val sent = pi != null && runCatching {
        // Sender-side BAL opt-in (Chris, Dec 12 night: A did
        // nothing — the #68 hand-written bundle keys did not match
        // what API 34 reads, so BAL silently dropped the send and
        // the fallbacks below never ran). Use the real framework
        // setter (public on compileSdk 34); toBundle() is not
        // public on the 34 stub, so read the bundle reflectively,
        // falling back to the raw keys if that ever fails.
        val options = runCatching {
            val ao = android.app.ActivityOptions.makeBasic()
            if (Build.VERSION.SDK_INT >= 34) {
                ao.setPendingIntentBackgroundActivityStartMode(
                    android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                )
            } else if (Build.VERSION.SDK_INT >= 33) {
                @Suppress("DEPRECATION")
                ao.setPendingIntentBackgroundActivityLaunchAllowed(true)
            }
            android.app.ActivityOptions::class.java
                .getMethod("toBundle").invoke(ao) as android.os.Bundle
        }.getOrElse {
            android.util.Log.d("RiftNotif", "options via raw keys: $it")
            android.os.Bundle().apply {
                putBoolean("android.pendingIntent.backgroundActivityAllowed", true)
                putInt("android.pendingIntent.backgroundActivityStartMode", 1)
            }
        }
        pi.send(context, 0, null, null, null, null, options)
        android.util.Log.d("RiftNotif", "send ok pkg=${n.packageName}")
        true
    }.onFailure {
        android.util.Log.d("RiftNotif", "send failed pkg=${n.packageName}: $it")
    }.getOrDefault(false)
    if (sent) return
    android.util.Log.d("RiftNotif", "fallback launch pkg=${n.packageName}")
    val launched = runCatching {
        context.packageManager.getLaunchIntentForPackage(n.packageName)?.let {
            context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
        } ?: false
    }.getOrDefault(false)
    if (launched) return
    if (n.packageName == "android" ||
        n.packageName == "com.android.externalstorage" ||
        n.packageName == "com.android.providers.media.module"
    ) {
        openStorage(context)
        return
    }
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, n.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

/** Open Files at the external drive (or primary storage) — the
 * USB-drive notification's normal Android behavior. */
private fun openStorage(context: Context) {
    val opened = runCatching {
        val sm = context.getSystemService(StorageManager::class.java)
        val volume = sm?.storageVolumes?.firstOrNull { it.isRemovable && it.state == android.os.Environment.MEDIA_MOUNTED }
            ?: sm?.primaryStorageVolume
        val intent = volume?.createOpenDocumentTreeIntent()
        if (intent != null) {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
        } else false
    }.getOrDefault(false)
    if (opened) return
    val rootOpened = runCatching {
        val rootUri = DocumentsContract.buildRootUri("com.android.externalstorage.documents", "primary")
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(rootUri, DocumentsContract.Root.MIME_TYPE_ITEM)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ); true
    }.getOrDefault(false)
    if (rootOpened) return
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
