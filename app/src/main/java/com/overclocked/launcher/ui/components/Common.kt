package com.overclocked.launcher.ui.components

import android.Manifest
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.Lifecycle
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.app.NotificationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.ScanResult
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.fillMaxHeight
import com.overclocked.launcher.controlcenter.glow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.border
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.overclocked.launcher.R
import com.overclocked.launcher.data.BatteryDisplayMode
import com.overclocked.launcher.data.BatterySample
import com.overclocked.launcher.data.HomeBackground
import androidx.compose.runtime.collectAsState
import com.overclocked.launcher.data.MIN_GRID_TILE_SIZE
import com.overclocked.launcher.data.HOME_GRID_COLUMNS
import com.overclocked.launcher.data.spanCols
import com.overclocked.launcher.data.TileSize
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.readableOn
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.HomeGlassBorder
import com.overclocked.launcher.ui.theme.homeGlassBackground
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.darker
import java.time.LocalDateTime
import kotlin.math.roundToInt
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Monospace uppercase kicker label, Overclocked house style. */
@Composable
fun Kicker(text: String, color: Color? = null) {
    Text(
        text = text.uppercase(),
        // Control center kicker (mono 10, tracked .14em).
        style = com.overclocked.launcher.controlcenter.mono(10f, 600, color ?: LocalAccentColor.current, 0.14f),
    )
}

/**
 * Home-widget title in the glass kicker style (home refresh,
 * Dec 19, 2026): mono, tracked, uppercase, muted — the same
 * eyebrow language as the 0.5.6 widget headers, so every home
 * card reads as a sibling. Callers pass sentence case; the
 * uppercase is applied here.
 */
@Composable
fun WidgetTitle(text: String, color: Color = Color(0xFFB9B4C2)) {
    val pack = com.overclocked.launcher.data.RiftThemeLive.pack
    val base = com.overclocked.launcher.ui.theme.themeBaseId(pack)
    val label = com.overclocked.launcher.ui.theme.themeKicker(pack, text)
    val ink = when (base) {
        "zine" -> Color(pack.ink)
        "bit" -> Color(0xFFFFF7DC)
        "cyber" -> Color(pack.accent2)
        "field" -> Color(pack.accent2)
        else -> color
    }
    Text(
        text = if (base == "zine") label else label.uppercase(),
        style = if (base == "zine") {
            com.overclocked.launcher.controlcenter.sans(13f, 800, ink)
        } else {
            com.overclocked.launcher.controlcenter.mono(10.5f, 700, ink, 0.2f)
        },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * Pill-shaped action button in the house style (the segmented-pill /
 * emulator-chip look): filled rounded pill, hairline border, Plus
 * Jakarta ExtraBold label, focus ring via the house clickable wrapper. Use
 * instead of a bare TextButton where the action should look tappable.
 */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    textColor: Color = OverclockedColors.TextPrimary,
    containerColor: Color = Color(0xB324232B),
    enabled: Boolean = true
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(containerColor, RoundedCornerShape(999.dp))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(999.dp))
            .focusOutline()
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = com.overclocked.launcher.controlcenter.sans(
                12.5f, 800, if (enabled) textColor else OverclockedColors.TextMuted
            ),
            maxLines = 1
        )
    }
}

/**
 * A text field whose cursor never jumps (v0.2.0, items 1 + 3).
 *
 * The setup wizard's profile-name and API-key fields used to be
 * driven straight from a DataStore flow: every keystroke wrote to
 * DataStore, the flow re-emitted asynchronously, and the field got
 * a new plain-String value — which reset the cursor behind the
 * letter just typed (and swallowed pastes outright). This field
 * keeps its own [TextFieldValue] (text + selection) as the source
 * of truth while typing and only adopts upstream values that did
 * NOT come from this field (e.g. a restored value), so the cursor
 * stays exactly where the user put it. Upstream writes still go
 * out on every change via [onValueChange].
 */
@Composable
fun StableTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    // Setup Scrapers step: mask secret fields (passwords, client
    // secrets) the same way the Settings metadata dialogs do.
    password: Boolean = false
) {
    val accent = LocalAccentColor.current
    var field by remember { mutableStateOf(TextFieldValue(value)) }
    var lastSent by remember { mutableStateOf(value) }
    // Adopt an upstream change only when it is not the echo of what
    // this field just sent — otherwise the async DataStore round-trip
    // would yank the cursor on every keystroke.
    LaunchedEffect(value) {
        if (value != lastSent) {
            field = TextFieldValue(value, TextRange(value.length))
            lastSent = value
        }
    }
    OutlinedTextField(
        value = field,
        onValueChange = { new ->
            field = new
            lastSent = new.text
            onValueChange(new.text)
        },
        label = { Text(label, color = OverclockedColors.TextMuted) },
        singleLine = true,
        visualTransformation = if (password) {
            androidx.compose.ui.text.input.PasswordVisualTransformation()
        } else {
            androidx.compose.ui.text.input.VisualTransformation.None
        },
        modifier = modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = OverclockedColors.TextPrimary,
            unfocusedTextColor = OverclockedColors.TextPrimary,
            focusedBorderColor = accent,
            unfocusedBorderColor = OverclockedColors.CardElevated,
            cursorColor = accent
        )
    )
}

/**
 * The status bar (v0.1.10, item 1): battery % + Wi-Fi symbol + live
 * clock — the right-hand half of the pinned top bar. Split out of
 * [GreetingHeader] so the Games tab can show exactly this part (no
 * greeting) in its own bar, and the bar can slide between tabs.
 * Never a focus stop: stick navigation must never land on the
 * status readouts.
 *
 * v0.2.0, item 8: matches the mockup — the Wi-Fi symbol is green
 * (the mockup's "ok" green) as an accent against the black/purple
 * theme; a Bluetooth symbol appears ONLY when a device is actually
 * connected (never an on/off state); and the battery shows per the
 * [batteryDisplay] setting (percentage only, icon + percentage,
 * icon only, or the percentage drawn inside the icon).
 *
 * v0.2.1, item 25: the Bluetooth check is re-run on Bluetooth
 * connection broadcasts as well as the 1s clock tick, so the icon
 * appears promptly when a device connects (see [bluetoothConnected]
 * for why the v0.2.0 check never fired).
 *
 * v0.2.2, item 27: this REPLACES the v0.2.0 rule "Bluetooth only
 * when connected" — BOTH icons now show ALWAYS, colored by state.
 * Bluetooth is blue when a device is connected, gray when not (the
 * v0.2.1 connection check is unchanged, only the visibility/color);
 * Wi-Fi is gray when not connected and green with real signal bars
 * when connected (see [wifiSignalInfo] / [WifiGlyph]), with the
 * Wi-Fi generation (5 / 6 / 7) shown next to it when known.
 */
@Composable
fun StatusBarContent(
    use24Hour: Boolean = false,
    batteryDisplay: BatteryDisplayMode = BatteryDisplayMode.ICON_AND_PERCENT,
    modifier: Modifier = Modifier,
    /** Kept for call site compatibility. Status bar battery fill now uses charge-level colors. */
    batteryAccent: androidx.compose.ui.graphics.Color? = null,
    /** Control Center uses the 1920-wide B1 sizes; home uses the 960-wide sizes. */
    controlCenter: Boolean = false,
) {
    val context = LocalContext.current
    LaunchedEffect(context) { com.overclocked.launcher.data.StatusBarChrome.init(context) }
    // v0.2.1, item 25: refresh the Bluetooth check the moment a
    // device connects/disconnects, instead of only on the 1s clock
    // tick above — a broadcast bumps [bluetoothTick], which re-runs
    // the check below. The receiver is unregistered when the bar
    // leaves composition; system broadcasts only, so no new
    // permission is involved.
    var bluetoothTick by remember { mutableIntStateOf(0) }
    var batteryTick by remember { mutableIntStateOf(0) }
    DisposableEffect(context) {
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                bluetoothTick++
            }
        }
        context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                batteryTick++
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    // Build 37: battery, Wi-Fi, Bluetooth and DND were all re-read on the MAIN thread every second
    // (four system-service binder calls) and the whole row recomposed with the clock. They are now
    // read on Dispatchers.IO every 3 s and on every Bluetooth event, into one snapshot: the row only
    // recomposes when a value actually changes. The clock is its own composable (minute tick).
    var status by remember { mutableStateOf(readStatusSnapshot(context)) }
    LaunchedEffect(bluetoothTick, batteryTick) {
        val lifecycle = lifecycleOwner.lifecycle
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val next = withContext(Dispatchers.IO) { readStatusSnapshot(context) }
                if (next != status) status = next
                delay(3_000)
            }
        }
    }
    val batteryLevel = status.battery
    // v0.2.2, item 27: null = not on Wi-Fi; non-null carries the real
    // signal level (0-3) and the generation label when known.
    val wifiSignal = status.wifi
    val bluetoothDeviceConnected = status.bluetooth
    val dndOn = status.dnd
    val accent = com.overclocked.launcher.ui.theme.LocalAccentColor.current
    val radio by com.overclocked.launcher.data.RiftRadio.state.collectAsState()
    // Chris Jan 1 (clarified): status bar stays normal while
    // the Radio panel is open; panel sits flush beneath it.
    val radioPanelOpen by com.overclocked.launcher.data.RiftRadio.sheetOpen.collectAsState()
    val gap = if (controlCenter) WhisperCc.clusterGap else WhisperHome.clusterGap
    val icon = if (controlCenter) WhisperCc.icon else WhisperHome.icon
    val ink = WhisperInk
    val batteryPaint = if (batteryLevel >= 0) rememberWhisperBatteryPaint(batteryLevel) else null
    Row(
        modifier = modifier.focusable(false),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(gap)
    ) {
        when (val radioState = radio) {
            is com.overclocked.launcher.data.RiftRadio.State.Off -> {}
            else -> {
                val playing = (radioState as? com.overclocked.launcher.data.RiftRadio.State.Ready)?.playing == true
                // Sally panel spec: while the dropdown is open the
                // equalizer icon is active — accent icon, 18% accent
                // background, 3px accent underline, .94 press scale,
                // 160-180ms transitions. Tapping toggles the panel.
                // Chris Jan 1: inside Control Center the EQ is a
                // readout only — it keeps dancing, but it is not
                // pressable there (tapping it opened the Radio
                // panel behind Control Center). Homepage behavior
                // is unchanged: tap toggles the panel, with the
                // active box/underline while it is open.
                val panelOpen = radioPanelOpen && !controlCenter
                val reduce = com.overclocked.launcher.ui.theme.LocalReduceEffects.current
                val bgAlpha by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (panelOpen) 0.18f else 0f,
                    animationSpec = androidx.compose.animation.core.tween(if (reduce) 0 else 160),
                    label = "radioEqBg",
                )
                val underlineScale by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (panelOpen) 1f else 0f,
                    animationSpec = androidx.compose.animation.core.tween(
                        if (reduce) 0 else 180,
                        easing = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f),
                    ),
                    label = "radioEqUnderline",
                )
                val iconScale by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (panelOpen) 0.94f else 1f,
                    animationSpec = androidx.compose.animation.core.tween(
                        if (reduce) 0 else 160,
                        easing = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f),
                    ),
                    label = "radioEqScale",
                )
                Box(
                    modifier = Modifier
                        // Intrinsic width: the fillMaxWidth underline
                        // otherwise stretches this box across the
                        // whole status row (accent band + red line).
                        .width(IntrinsicSize.Max)
                        .background(accent.copy(alpha = bgAlpha))
                        .then(
                            if (controlCenter) {
                                Modifier
                            } else {
                                Modifier.pointerInput(Unit) {
                                    detectTapGestures(
                                        onTap = { com.overclocked.launcher.data.RiftRadio.toggleSheet() }
                                    )
                                }
                            }
                        )
                        .padding(horizontal = canvasPx(10f), vertical = canvasPx(8f)),
                    contentAlignment = Alignment.Center,
                ) {
                    WhisperEqualizer(
                        playing = playing,
                        accent = accent,
                        height = if (controlCenter) WhisperCc.eqHeight else WhisperHome.eqHeight,
                        gap = if (controlCenter) WhisperCc.eqGap else WhisperHome.eqGap,
                        barWidth = if (controlCenter) WhisperCc.eqBar else WhisperHome.eqBar,
                        modifier = Modifier.graphicsLayer {
                            scaleX = iconScale
                            scaleY = iconScale
                        },
                    )
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(underlineScale)
                            .height(canvasPx(3f))
                            .background(accent)
                    )
                }
            }
        }
        MinuteClockText(
            use24Hour = use24Hour,
            sizeSp = if (controlCenter) WhisperCc.clockSp else WhisperHome.clockSp,
            color = ink,
        )
        WifiGlyph(
            connected = wifiSignal != null,
            signalLevel = wifiSignal?.level,
            standardLabel = wifiSignal?.standardLabel,
            monochrome = ink,
            glyphSize = icon,
        )
        BluetoothGlyph(
            connected = bluetoothDeviceConnected,
            monochrome = ink,
            glyphSize = icon,
        )
        if (dndOn) DndGlyph(color = ink, glyphSize = icon)
        if (batteryLevel >= 0 && batteryDisplay != BatteryDisplayMode.PERCENT_ONLY) {
            StatusBatteryGlyph(
                percent = batteryLevel,
                insideNumber = batteryDisplay == BatteryDisplayMode.INSIDE_PERCENT,
                controlCenter = controlCenter,
            )
        }
        if (batteryLevel >= 0 &&
            (batteryDisplay == BatteryDisplayMode.PERCENT_ONLY ||
                batteryDisplay == BatteryDisplayMode.ICON_AND_PERCENT)
        ) {
            Text(
                text = if (batteryDisplay == BatteryDisplayMode.PERCENT_ONLY) "$batteryLevel%" else "$batteryLevel%",
                style = com.overclocked.launcher.controlcenter.sans(
                    if (controlCenter) WhisperCc.batteryPctSp else WhisperHome.batteryPctSp,
                    700,
                    batteryPaint?.percent ?: ink,
                ),
            )
        }
    }
}

/** One read of everything the status row shows. Equal snapshots mean no recomposition. */
private data class StatusSnapshot(val battery: Int, val wifi: WifiSignal?, val bluetooth: Boolean, val dnd: Boolean)

private fun readStatusSnapshot(context: Context) = StatusSnapshot(
    battery = runCatching { batteryPercent(context) }.getOrDefault(-1),
    wifi = wifiSignalInfo(context),
    bluetooth = bluetoothConnected(context),
    dnd = isDndOn(context),
)

/** Milliseconds until the next wall-clock minute (at least 1). */
internal fun millisToNextMinute(nowMillis: Long): Long = 60_000L - (nowMillis % 60_000L)

/** The status clock. It shows hours and minutes, so it wakes once a minute (was every second) and only it recomposes. */
@Composable
private fun MinuteClockText(
    use24Hour: Boolean,
    sizeSp: Float = 19f,
    color: Color = WhisperInk,
) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(millisToNextMinute(System.currentTimeMillis()))
            now = LocalDateTime.now()
        }
    }
    Text(
        text = now.format(DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm a")),
        style = com.overclocked.launcher.controlcenter.sans(sizeSp, 700, color).copy(
            letterSpacing = (-0.2f).sp,
            shadow = androidx.compose.ui.graphics.Shadow(
                color = Color.Black.copy(alpha = 0.35f),
                offset = androidx.compose.ui.geometry.Offset(0f, 1f),
                blurRadius = 10f,
            ),
        ),
    )
}

/**
 * Is any Bluetooth audio device actually connected?
 *
 * v0.2.1, item 25: rewritten — the v0.2.0 check (A2DP / HEADSET /
 * GATT via BluetoothManager.getConnectedDevices()) never fired in
 * practice. Two causes, both fixed here:
 * (1) getConnectedDevices() only reports a profile whose proxy is
 * bound through getProfileProxy(); with no proxy bound it returns
 * an empty list even while a headset is connected. Adapter
 * .getProfileConnectionState() queries the adapter service directly
 * and needs no proxy — that is the check that actually answers.
 * (2) LE Audio headsets were missed entirely, and GATT is not an
 * audio profile (getConnectedDevices(GATT) can also throw) — so
 * LE_AUDIO (API 33+, minSdk is 33) and HEARING_AID are checked now
 * and GATT is dropped.
 * Still gated on BLUETOOTH_CONNECT — false when the permission is
 * genuinely missing, with no new prompt added (it is already
 * requested in first-run setup) — still connected-only, never an
 * on/off state, and still never throws.
 */
fun bluetoothConnected(context: Context): Boolean {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) !=
        PackageManager.PERMISSION_GRANTED
    ) return false
    return runCatching {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val adapter = manager.adapter ?: return false
        if (!adapter.isEnabled) return false
        // Audio profiles only: classic A2DP + headset, LE Audio and
        // hearing aids.
        listOf(
            BluetoothProfile.A2DP,
            BluetoothProfile.HEADSET,
            BluetoothProfile.LE_AUDIO,
            BluetoothProfile.HEARING_AID
        ).any { profile ->
            runCatching {
                adapter.getProfileConnectionState(profile) == BluetoothProfile.STATE_CONNECTED
            }.getOrDefault(false)
        }
    }.getOrDefault(false)
}

/**
 * Personalized home-screen greeting. The launcher never shows branding
 * text on the home screen — it greets the user by the profile name from
 * Settings, or a neutral "Hello" when no name is set.
 *
 * v0.1.5: a small live clock sits to the right of the greeting —
 * 12-hour by default, 24-hour when the Settings toggle is on — and
 * long-pressing the greeting (empty home space) opens the
 * add-widget / edit-home menu.
 *
 * v0.1.6: battery % and a Wi-Fi symbol sit in the top bar next to
 * the clock, so the status is always visible without a tile slot
 * (the battery tile left the default home layout). And the greeting
 * is NEVER focusable: the old `combinedClickable` made the whole top
 * bar a focus target, so analog-stick / D-pad navigation landed on
 * "Hello, …" — an area that does nothing on activation. Long-press
 * is now a pointer gesture only (no focus node), so stick navigation
 * moves between actual clickable tiles and controls.
 *
 * v0.1.10, item 1: the status half is [StatusBarContent] now — the
 * Games tab renders that same content in its own bar, with no
 * greeting, so the bar can slide between tabs.
 *
 * v0.1.11: the status bar is a FIXED bar in MainActivity that never
 * slides, and the greeting is part of the Home tab content (it slides
 * away with the tab). [showStatus] renders the greeting only — the
 * home screens pass false now that the fixed bar shows the status.
 */
@Composable
fun GreetingHeader(
    userName: String,
    use24Hour: Boolean = false,
    onLongPress: (() -> Unit)? = null,
    showStatus: Boolean = true,
    modifier: Modifier = Modifier,
    // Home refresh (Dec 19, 2026): muted line under the
    // greeting (date · Home · Page x of y).
    subline: String? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            // Explicitly out of the focus order (v0.1.6): stick /
            // D-pad navigation must never land on the greeting bar.
            .focusable(false)
            .then(
                if (onLongPress != null) {
                    Modifier.pointerInput(onLongPress) {
                        detectTapGestures(onLongPress = { onLongPress() })
                    }
                } else Modifier
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f, fill = false)) {
            Text(
                text = if (userName.isBlank()) "Hello" else "Hello, $userName",
                style = com.overclocked.launcher.controlcenter.riftTitle(20f, 800, OverclockedColors.TextPrimary),
                maxLines = 1
            )
            if (subline != null) {
                Text(
                    text = subline,
                    style = com.overclocked.launcher.controlcenter.sans(11f, 600, OverclockedColors.TextMuted),
                    maxLines = 1
                )
            }
        }
        if (showStatus) StatusBarContent(use24Hour = use24Hour)
    }
}

/**
 * Live Wi-Fi signal (v0.2.2, item 27): null when the device is not
 * on Wi-Fi at all; otherwise the real signal level (0–3, from
 * [WifiManager.calculateSignalLevel] on the live RSSI — 0 is the
 * weakest usable signal, 3 is full strength) and the Wi-Fi
 * generation label ("4" / "5" / "6" / "7") when the radio reports
 * one. Connectedness comes from ConnectivityManager (no permission
 * needed); the RSSI/generation read is best-effort — on some builds
 * WifiManager only hands out connection info with a location
 * permission the launcher does not hold, in which case [level] is
 * null and the glyph draws full green bars rather than guessing a
 * strength. Never throws.
 */
data class WifiSignal(val level: Int?, val standardLabel: String?)

fun wifiSignalInfo(context: Context): WifiSignal? {
    val onWifi = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
        caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    }.getOrDefault(false)
    if (!onWifi) return null
    val (level, standard) = runCatching {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val info: WifiInfo? = wifi?.connectionInfo
        val lvl = if (info != null && info.networkId != -1) {
            WifiManager.calculateSignalLevel(info.rssi, 4).coerceIn(0, 3)
        } else null
        val std = when (info?.wifiStandard) {
            // v0.2.2, item 27: the WIFI_STANDARD_* constants live
            // on ScanResult, not WifiInfo (getWifiStandard returns
            // one of ScanResult's values).
            ScanResult.WIFI_STANDARD_11N -> "4"
            ScanResult.WIFI_STANDARD_11AC -> "5"
            ScanResult.WIFI_STANDARD_11AX -> "6"
            ScanResult.WIFI_STANDARD_11BE -> "7"
            else -> null
        }
        lvl to std
    }.getOrDefault(null to null)
    return WifiSignal(level = level, standardLabel = standard)
}

/**
 * Small Wi-Fi symbol: three arcs + a dot, drawn with Canvas.
 *
 * v0.2.2, item 27: bars reflect REAL signal strength — [signalLevel]
 * 0 lights just the innermost arc, 3 lights all three (plus the dot,
 * always lit). Unlit arcs stay visible as faint outlines so the
 * shape still reads as Wi-Fi at a glance. When connected but the
 * strength could not be read ([signalLevel] null) all arcs draw
 * green — full bars rather than a guessed strength. Not connected:
 * the whole symbol draws in muted gray, the no-connection look.
 * Green is the mockup's "ok" green (OverclockedColors.Ok, #57C785).
 */
@Composable
fun WifiGlyph(
    connected: Boolean,
    signalLevel: Int?,
    modifier: Modifier = Modifier,
    standardLabel: String? = null,
    monochrome: Color? = null,
    glyphSize: androidx.compose.ui.unit.Dp = 20.dp,
) {
  Box(modifier = modifier.size(glyphSize)) {
    // v0.2.0, item 8: green when on (the mockup's "ok" green — the
    // accent against the black/purple theme); muted when off.
    val lit = monochrome ?: OverclockedColors.Ok
    val unlit = (monochrome ?: OverclockedColors.Ok).copy(alpha = 0.25f)
    val off = monochrome?.copy(alpha = 0.45f) ?: OverclockedColors.TextMuted
    // Arcs, innermost first: lit count is level + 1 (level 0 = one
    // arc, level 3 = all three); unknown strength lights them all.
    val litArcs = when {
        !connected -> 0
        signalLevel == null -> 3
        else -> (signalLevel + 1).coerceIn(1, 3)
    }
    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
        val stroke = 1.6.dp.toPx()
        val cx = size.width / 2f
        val cy = size.height * 0.82f
        listOf(4.5.dp, 8.dp, 11.5.dp).forEachIndexed { index, radius ->
            val r = radius.toPx()
            val color = when {
                !connected -> off
                index < litArcs -> lit
                else -> unlit
            }
            drawArc(
                color = color,
                startAngle = 210f,
                sweepAngle = 120f,
                useCenter = false,
                topLeft = androidx.compose.ui.geometry.Offset(cx - r, cy - r),
                size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke)
            )
        }
        drawCircle(
            color = if (connected) lit else off,
            radius = 1.6.dp.toPx(),
            center = androidx.compose.ui.geometry.Offset(cx, cy)
        )
    }
    // v0.3.4, item 5: the generation number ("5"/"6"/"7") is a solid
    // green badge with dark text and a dark keyline, bottom-right of the
    // glyph, so it reads clearly instead of blending into the green arcs.
    if (connected && standardLabel != null) {
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 6.dp, y = 2.dp)
                .background(Color(0xFF121116), RoundedCornerShape(4.dp))
                .padding(1.dp)
                .background(monochrome ?: OverclockedColors.Ok, RoundedCornerShape(3.dp))
                .padding(horizontal = 2.5.dp, vertical = 0.5.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = standardLabel,
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.Black,
                    lineHeight = 8.sp,
                    color = Color(0xFF0E0D12),
                    platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false)
                )
            )
        }
    }
  }
}

/**
 * Is Do Not Disturb on? (v0.2.3, bug 47) Any interruption filter other
 * than ALL / UNKNOWN counts as DND. Never throws.
 */
fun isDndOn(context: Context): Boolean = runCatching {
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val f = nm.currentInterruptionFilter
    f != NotificationManager.INTERRUPTION_FILTER_ALL &&
        f != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
}.getOrDefault(false)

/**
 * DND status-bar glyph (v0.2.3, bug 47): hand-drawn circle outline with
 * a horizontal minus bar, same stroke style as [WifiGlyph], TextPrimary.
 */
@Composable
fun DndGlyph(
    modifier: Modifier = Modifier,
    color: Color = OverclockedColors.TextPrimary,
    glyphSize: androidx.compose.ui.unit.Dp = 16.dp,
) {
    androidx.compose.foundation.Canvas(modifier = modifier.size(glyphSize)) {
        val stroke = 1.6.dp.toPx()
        val r = size.minDimension / 2f - stroke
        val c = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
        drawCircle(
            color = color,
            radius = r,
            center = c,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke)
        )
        drawLine(
            color = color,
            start = androidx.compose.ui.geometry.Offset(c.x - r * 0.5f, c.y),
            end = androidx.compose.ui.geometry.Offset(c.x + r * 0.5f, c.y),
            strokeWidth = stroke * 1.2f,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
    }
}

/**
 * Bluetooth glyph (v0.2.2, item 27): the standard Material
 * Bluetooth mark from res/drawable/ic_bluetooth.xml — the old
 * hand-drawn Canvas zigzags did not read as a real Bluetooth icon.
 * material-icons-extended is banned (it OOMs dexing) and
 * Icons.Filled.Bluetooth is not in material-icons-core, so the
 * glyph lives as a vector drawable like the dock icons.
 *
 * ALWAYS shown now (this replaces the v0.2.0 "connected only" rule):
 * blue when a device is connected, gray when not.
 */
@Composable
fun BluetoothGlyph(
    connected: Boolean,
    modifier: Modifier = Modifier,
    monochrome: Color? = null,
    glyphSize: androidx.compose.ui.unit.Dp = 16.dp,
) {
    Icon(
        painter = painterResource(R.drawable.ic_bluetooth),
        contentDescription = null,
        tint = when {
            monochrome != null && connected -> monochrome
            monochrome != null -> monochrome.copy(alpha = 0.45f)
            connected -> Color(0xFF5B9BF5)
            else -> OverclockedColors.TextMuted
        },
        modifier = modifier.size(glyphSize)
    )
}

/** Live battery percentage from the system battery service. */
fun batteryPercent(context: Context): Int = runCatching {
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
}.getOrDefault(84) // only render tests (no battery service) hit the fallback

/** Whether the device is currently charging, from the sticky battery intent. Never throws. */
fun isBatteryCharging(context: Context): Boolean {
    return runCatching {
        val intent = context.registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
    }.getOrDefault(false)
}

/** Internal-storage summary, e.g. "42 GB free of 512 GB". */
fun storageSummary(): String {
    val (total, free, _) = storageStats()
    val totalGb = total / 1_000_000_000.0
    val freeGb = free / 1_000_000_000.0
    return "%.0f GB free of %.0f GB".format(freeGb, totalGb)
}

/** Internal-storage totals in bytes: total, free, used. */
fun storageStats(): Triple<Long, Long, Long> {
    // Render tests (no real filesystem) get a fixed 512 GB / 200 GB free.
    val stat = runCatching { StatFs(Environment.getDataDirectory().path).let { it.totalBytes to it.availableBytes } }
        .getOrDefault(512_000_000_000L to 200_000_000_000L)
    val total = stat.first
    val free = stat.second
    return Triple(total, free, (total - free).coerceAtLeast(0L))
}

/** Formats a byte count as gigabytes with one decimal, e.g. "42.3 GB". */
fun formatGb(bytes: Long): String = "%.1f GB".format(bytes / 1_000_000_000.0)

/**
 * The stats strip (v0.1.3): battery / storage / games count, front and
 * center. A standard element on ALL three home styles — Showroom had it
 * already, Now Playing and Essential gain the same strip.
 *
 * v0.1.3 (item 6): each stat is its own home item — long-press the strip
 * to enter on-home edit mode, then each stat can be removed (minus badge
 * → confirmation dialog), resized, or moved left / right on its own.
 * Hidden stats come back from the add-widgets picker.
 *
 * v0.1.4:
 * - Tap a stat (not long-press) opens its detail popup — battery
 *   details, storage breakdown, or the flat all-games list. Taps do
 *   nothing while editing, so nothing opens by accident.
 * - Sizes are continuous, not S / M / L: each stat's width is its
 *   weight in the row and its height is its own, both set by dragging
 *   the corner handle in edit mode (min 0.12 of the row / 88dp — a
 *   stat shrinks down to one small square — max full row width /
 *   180dp). The dragged size persists via [onResizeStat].
 * - The press highlight is clipped to the card's own rounded shape
 *   (16dp), never a square overlay spilling past the corners.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StatsStrip(
    gamesCount: Int,
    hiddenStats: Set<String> = emptySet(),
    statSizes: Map<String, TileSize> = emptyMap(),
    statOrder: List<String> = listOf("storage", "games"),
    // v0.1.10, item 4: each stat's column on the invisible home grid.
    // Absent = never placed — derived from the strip order below.
    statGridCols: Map<String, Int> = emptyMap(),
    batterySamples: List<BatterySample> = emptyList(),
    editing: Boolean = false,
    pickedUpStat: String? = null,
    onLongPressStat: (String) -> Unit = {},
    onTapStat: (String) -> Unit = {},
    onRemoveStat: (String) -> Unit = {},
    onResizeStat: (String, TileSize) -> Unit = { _, _ -> },
    // v0.1.10, item 4: the grid column the stat was dropped on —
    // the repository swaps it with whoever covers that column, and
    // never packs or renumbers anything else.
    onMoveStat: (String, Int) -> Unit = { _, _ -> },
    onDrop: () -> Unit = {},
    // v0.1.7, item 7: a stat dragged down out of the strip leaves it
    // and becomes a STAT widget in the widgets flow. Reports the stat
    // key, its grid column (so the widget keeps its horizontal spot),
    // and the dragged tile's bottom edge in px below the strip's top,
    // so the home screen can resolve the drop row in the widgets flow.
    onDropStatOutside: (String, Int, Float) -> Unit = { _, _, _ -> },
    // v0.1.12: drag auto-scroll — the dragged tile's center Y in px
    // below the strip's top, reported live while dragging, so the
    // home screen can scroll when the finger nears an edge.
    onDragFingerY: (Float) -> Unit = {},
    // v0.1.12: drag auto-scroll compensation (see
    // DragAutoScrollState).
    dragScrollCompPx: Float = 0f,
    // Home refresh focus sweep: strip tiles report focus like
    // flow widgets, so Y never opens a stale tile's menu.
    onFocusedItem: (FocusedHomeItem?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val visible = statOrder.filter { it !in hiddenStats }
    if (visible.isEmpty()) return
    // Live drag sizes, per stat — the persisted size only changes when
    // a corner drag ends (see ResizeHandle), so a drag never hammers
    // DataStore on every pixel.
    var dragSizes by remember { mutableStateOf<Map<String, TileSize>>(emptyMap()) }
    var pendingSizes by remember { mutableStateOf<Map<String, TileSize>>(emptyMap()) }
    LaunchedEffect(statSizes, pendingSizes) {
        if (pendingSizes.isEmpty()) return@LaunchedEffect
        val remaining = pendingSizes.filter { (k, pending) -> statSizes[k] != pending }
        if (remaining.size != pendingSizes.size) pendingSizes = remaining
        if (remaining.isNotEmpty()) {
            kotlinx.coroutines.delay(450)
            pendingSizes = emptyMap()
        }
    }
    // Effective grid column per stat (v0.1.10, item 4): the stored
    // column, or — for a stat placed before the grid existed — the
    // column its order position implies, laid out left-to-right by
    // width. Gaps are real: nothing here is packed or renumbered.
    val effCols = remember(visible, statGridCols, statSizes) {
        val cols = mutableMapOf<String, Int>()
        var cursor = 0
        visible.forEach { key ->
            val stored = statGridCols[key]
            val col = stored ?: cursor
            cols[key] = col
            cursor = col + (statSizes[key] ?: TileSize(0.31f, 110f)).spanCols()
        }
        cols
    }
    val stripHeightDp = (visible.maxOfOrNull {
        (dragSizes[it] ?: statSizes[it] ?: TileSize(0.31f, 110f)).heightDp
    } ?: 110f).dp
    // Absolute grid layout (v0.1.10, item 4): each stat sits at its
    // own grid column instead of in a packed Row — a stat can sit
    // anywhere across the strip with empty cells beside it, exactly
    // like the widgets flow below.
    BoxWithConstraints(modifier = modifier.fillMaxWidth().height(stripHeightDp)) {
        val availableWidth = maxWidth
        val density = LocalDensity.current
        val cellWidthDp = availableWidth / HOME_GRID_COLUMNS
        val cellWidthPx = with(density) { cellWidthDp.toPx() }.coerceAtLeast(1f)
        if (!editing && pickedUpStat == null) {
            val occupiedCols = remember(visible, effCols, statSizes, dragSizes) {
                buildSet {
                    visible.forEach { key ->
                        val col = effCols[key] ?: 0
                        val span = (dragSizes[key] ?: statSizes[key] ?: TileSize(0.31f, 110f)).spanCols()
                        for (c in col until (col + span).coerceAtMost(HOME_GRID_COLUMNS)) add(c)
                    }
                }
            }
            for (col in 0 until HOME_GRID_COLUMNS) {
                if (col in occupiedCols) continue
                key("strip-empty-$col") {
                    var cellFocused by remember { mutableStateOf(false) }
                    Box(
                        modifier = Modifier
                            .offset { IntOffset((col * cellWidthPx).roundToInt(), 0) }
                            .width(cellWidthDp)
                            .fillMaxHeight()
                            .padding(4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (cellFocused) Color.White.copy(alpha = 0.05f)
                                else Color.Transparent
                            )
                            .onFocusChanged {
                                cellFocused = it.isFocused
                                if (it.isFocused) onFocusedItem(null)
                            }
                            .focusOutline(12.dp)
                            .focusable()
                    )
                }
            }
        }
        visible.forEach { key ->
            val storedSize = statSizes[key] ?: TileSize(0.31f, 110f)
            val size = dragSizes[key] ?: pendingSizes[key] ?: storedSize
            // v0.1.8, item 10: the only minimum is the grid
            // floor — a stat shrinks all the way down, even
            // if its text clips; the user asked for that size.
            val minSize = MIN_GRID_TILE_SIZE
            val col = effCols[key] ?: 0
            key(key) {
            StatTile(
                statKey = key,
                size = size,
                gamesCount = gamesCount,
                batterySamples = batterySamples,
                editing = editing,
                pickedUp = pickedUpStat == key,
                gridCol = col,
                originXPx = col * cellWidthPx,
                cellWidthPx = cellWidthPx,
                availableWidth = availableWidth,
                onTap = { if (!editing) onTapStat(key) },
                onLongPress = { onLongPressStat(key) },
                onRemove = { onRemoveStat(key) },
                onMove = { newCol -> onMoveStat(key, newCol) },
                onDrop = onDrop,
                onDropOutside = { bottomEdgePx -> onDropStatOutside(key, col, bottomEdgePx) },
                onDragFingerY = onDragFingerY,
                dragScrollCompPx = dragScrollCompPx,
                onFocused = { onFocusedItem(FocusedHomeItem(widgetId = "stat:$key")) },
                onFocusLost = { onFocusedItem(focusLostItem("stat:$key")) },
                onResizeLive = { dragSizes = dragSizes + (key to it) },
                onResizeEnd = {
                    dragSizes = dragSizes - key
                    if (it != storedSize) pendingSizes = pendingSizes + (key to it)
                    onResizeStat(key, it)
                },
                minSize = minSize
            )
            }
        }
    }
}

/**
 * Resolve a drop point below a section into a widgets-grid row
 * (v0.1.10, item 4): [dropY] and [sectionTopY] are in the same root
 * coordinate space; rows are one square cell tall ([rowHeightPx]
 * in pixels), so the row is the distance down the section in row
 * units. The column comes from the tile being dropped (its own grid
 * column), never from Y. Replaces the old slot-index helper, which
 * inserted the tile into a packed list — there is no packed list
 * any more, so a drop lands in a cell and the gap stays a gap.
 */
fun widgetGridRowForDropY(
    dropY: Float,
    sectionTopY: Float,
    rowHeightPx: Float
): Int = ((dropY - sectionTopY) / rowHeightPx.coerceAtLeast(1f)).roundToInt().coerceAtLeast(0)

/**
 * One stat tile in the strip (v0.1.5): free drag-and-drop moving with
 * grid snap — in edit mode, dragging the picked-up tile's body moves
 * it freely under the finger, and on release it snaps to the nearest
 * grid column. The old left/right arrow buttons are gone entirely.
 * A shrunken battery tile renders compact: just the battery icon +
 * percentage, so it fits one small square even at "100%".
 *
 * v0.1.7, item 7: the drag is free in BOTH axes now — the tile
 * follows the finger up/down as well as left/right. Dropped below
 * the strip (further than its own height down) the stat leaves the
 * strip and becomes a STAT widget in the widgets flow, at the drop
 * position.
 *
 * v0.1.10, item 4: the strip is a grid row now, not a packed list.
 * The tile follows the finger with NO live reflow — the other stats
 * never shift while dragging — and on release it snaps to the
 * nearest grid column (swapping with whoever covers that column,
 * or landing in the empty cell with the gap preserved).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StatTile(
    statKey: String,
    size: TileSize,
    gamesCount: Int,
    batterySamples: List<BatterySample> = emptyList(),
    editing: Boolean,
    pickedUp: Boolean,
    gridCol: Int,
    originXPx: Float,
    cellWidthPx: Float,
    availableWidth: androidx.compose.ui.unit.Dp,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onRemove: () -> Unit,
    onMove: (Int) -> Unit,
    onDrop: () -> Unit = {},
    onDropOutside: (Float) -> Unit = {},
    // v0.1.12: drag auto-scroll — the dragged tile's center Y in px
    // below the strip's top, reported live while dragging.
    onDragFingerY: (Float) -> Unit = {},
    // v0.1.12: drag auto-scroll compensation (see
    // DragAutoScrollState) — the distance the screen has scrolled
    // during this drag.
    dragScrollCompPx: Float = 0f,
    onFocused: () -> Unit = {},
    // Fix round (Notes 12/22): report focus loss too, so the
    // X key never acts on a stat tile focus has left.
    onFocusLost: () -> Unit = {},
    onResizeLive: (TileSize) -> Unit,
    onResizeEnd: (TileSize) -> Unit,
    minSize: TileSize
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val accent = LocalAccentColor.current
    var dragOffsetX by remember { mutableStateOf(0f) }
    var dragOffsetY by remember { mutableStateOf(0f) }
    var resizeTouchGrabbed by remember { mutableStateOf(false) }
    // Note 3 (Dec 19): a press-and-hold pickup claims this
    // tile's focus deterministically (bounded retry, logged),
    // the same claim discipline the widget frames use — the
    // outline lands on the grabbed stat once, immediately.
    val statFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    var statFocused by remember { mutableStateOf(false) }
    LaunchedEffect(pickedUp) {
        if (pickedUp) {
            repeat(10) { attempt ->
                if (statFocused) return@LaunchedEffect
                val ok = runCatching { statFocus.requestFocus() }.getOrNull()
                RiftEditFocus.log(
                    "stat claim $statKey try $attempt req=$ok focused=$statFocused"
                )
                kotlinx.coroutines.delay(100)
            }
            if (!statFocused) {
                RiftEditFocus.log("stat claim $statKey FAILED")
            }
        }
    }
    val tileWidthDp = (size.widthFraction * availableWidth.value).dp
        .coerceIn(0.dp, availableWidth)
    val tileHeightPx = with(density) { size.heightDp.dp.toPx() }.coerceAtLeast(1f)
    val compactBattery = statKey == "battery" &&
        (size.heightDp <= 72f || size.widthFraction <= 0.18f)
    // Battery tile (v0.1.6, opt-in widget): shows the level plus the
    // estimated time left from the drain history — "Charging" while
    // plugged in. Tapping still opens the battery detail sheet.
    val batteryLevel = if (statKey == "battery") {
        runCatching { batteryPercent(context) }.getOrDefault(-1)
    } else -1
    val batteryCharging = statKey == "battery" && isBatteryCharging(context)
    val batteryHoursLeft = if (statKey == "battery" && !batteryCharging && batteryLevel >= 0) {
        estimateBatteryHoursLeft(batterySamples, batteryLevel)
    } else null
    val batterySubtext = if (statKey == "battery") {
        when {
            batteryCharging -> "Charging"
            batteryHoursLeft != null -> "≈ %.1f h left".format(batteryHoursLeft)
            else -> null
        }
    } else null

    Box(
        modifier = Modifier
            // Absolute grid position (v0.1.10, item 4): the tile sits
            // at its grid column, at its own width — never packed.
            .offset { IntOffset(originXPx.roundToInt(), 0) }
            .width(tileWidthDp)
            .graphicsLayer {
                translationX = dragOffsetX
                // v0.1.12: auto-scroll compensation — the tile stays
                // under the finger while the content scrolls beneath it.
                translationY = dragOffsetY + dragScrollCompPx
                if (pickedUp) {
                    scaleX = 1.03f
                    scaleY = 1.03f
                }
            }
            // v0.1.11: the unified long-press drag (TileDrag) is
            // ALWAYS installed — not gated on `editing && pickedUp`.
            // The v0.1.10 gate meant the detector was only added
            // AFTER the long-press, and a newly installed pointerInput
            // cannot see a pointer already down; and the inner
            // combinedClickable consumed the down before the outer
            // detectDragGestures ever saw it. Together those two made
            // body dragging effectively never start — which is why
            // the storage and games tiles (the ones Chris grabs
            // first) felt locked in place. homeTileDrag sees the down
            // even when consumed, waits for the long-press, then
            // drags in the same gesture; when already picked up it
            // starts on touch slop with no long-press wait.
            .homeTileDrag(
                tileKey = statKey,
                pickedUp = pickedUp,
                isBlocked = { resizeTouchGrabbed },
                onPickUp = onLongPress,
                onDrag = { dragAmount ->
                    dragOffsetX += dragAmount.x
                    dragOffsetY += dragAmount.y
                    // v0.1.12: drag auto-scroll — report the tile's
                    // center Y below the strip's top, live, with the
                    // scroll compensation included.
                    onDragFingerY(dragOffsetY + dragScrollCompPx + tileHeightPx / 2f)
                },
                onDragEnd = {
                    // Free 2D drag (v0.1.7, item 7): dropped below
                    // the strip the stat leaves for the widgets
                    // flow. Otherwise it snaps to the nearest grid
                    // column on release (v0.1.10, item 4) — no live
                    // reflow, so a drag never fights the finger.
                    // Clamped so the whole tile stays on the grid
                    // (v0.1.11: 15 boxes across).
                    // v0.1.12: the effective drag includes the
                    // auto-scroll compensation.
                    val effDragY = dragOffsetY + dragScrollCompPx
                    val droppedOut = effDragY >
                        tileHeightPx + with(density) { 12.dp.toPx() }
                    val bottomEdgePx = effDragY + tileHeightPx
                    val targetCol = ((originXPx + dragOffsetX) / cellWidthPx)
                        .roundToInt()
                        .coerceIn(0, HOME_GRID_COLUMNS - size.spanCols())
                    dragOffsetX = 0f
                    dragOffsetY = 0f
                    if (droppedOut) onDropOutside(bottomEdgePx)
                    else if (targetCol != gridCol) onMove(targetCol)
                    onDrop()
                },
                onDragCancel = {
                    dragOffsetX = 0f
                    dragOffsetY = 0f
                    onDrop()
                }
            )
    ) {
        if (compactBattery) {
            CompactBatteryCard(
                percent = batteryPercent(context),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(size.heightDp.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .focusRequester(statFocus)
                    .onFocusChanged {
                        statFocused = it.isFocused
                        if (it.hasFocus) onFocused() else onFocusLost()
                    }
                    .focusOutline()
                    .combinedClickable(onClick = onTap, onLongClick = onLongPress)
            )
        } else {
            val (stTotal, _, stUsed) = remember { storageStats() }
            StatCard(
                kicker = when (statKey) {
                    "battery" -> "Battery"
                    "storage" -> "Storage"
                    else -> "Library"
                },
                // v0.3.0: the redesign's value + unit, with a ring gauge for
                // storage used and battery level, an icon tile for the library.
                value = when (statKey) {
                    "battery" -> batterySubtext?.takeIf { batteryHoursLeft != null }
                        ?.let { "%.0f h %02d m".format(Math.floor(batteryHoursLeft!!), ((batteryHoursLeft % 1.0) * 60).roundToInt()) }
                        ?: "${batteryLevel.coerceAtLeast(0)}%"
                    "storage" -> "%.0f".format(stUsed / 1_000_000_000.0)
                    else -> "$gamesCount"
                },
                unit = when (statKey) {
                    "battery" -> if (batteryHoursLeft != null) "left" else if (batteryCharging) "charging" else null
                    "storage" -> "/ %.0f GB".format(stTotal / 1_000_000_000.0)
                    else -> if (gamesCount == 1) "game" else "games"
                },
                ringPercent = when (statKey) {
                    "battery" -> batteryLevel.coerceAtLeast(0)
                    "storage" -> if (stTotal > 0) (stUsed * 100 / stTotal).toInt() else 0
                    else -> null
                },
                ringColor = if (statKey == "battery") (if (batteryLevel in 0..20) OverclockedColors.Bad else accent) else null,
                icon = if (statKey == "games") com.overclocked.launcher.controlcenter.CcIcons.Pad else null,
                subtext = if (statKey == "games" && gamesCount == 0) "link a ROM folder" else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(size.heightDp.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .focusRequester(statFocus)
                    .onFocusChanged {
                        statFocused = it.isFocused
                        if (it.hasFocus) onFocused() else onFocusLost()
                    }
                    .focusOutline()
                    .combinedClickable(onClick = onTap, onLongClick = onLongPress)
            )
        }
        if (editing) {
            RemoveBadge(
                onClick = onRemove,
                modifier = Modifier.align(Alignment.TopEnd)
            )
            ResizeHandle(
                size = size,
                minSize = minSize,
                maxSize = TileSize(1f, 180f),
                availableWidth = availableWidth,
                onResizeLive = onResizeLive,
                onResizeEnd = onResizeEnd,
                onTouchGrabChanged = { resizeTouchGrabbed = it },
                modifier = Modifier.align(Alignment.BottomEnd)
            )
        }
    }
}

/** Battery tile at its smallest: icon + percentage, nothing else. */
@Composable
private fun CompactBatteryCard(percent: Int, modifier: Modifier = Modifier) {
    val accent = LocalAccentColor.current
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent), border = HomeGlassBorder,
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().homeGlassBackground().padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Battery outline with a fill level, drawn from boxes.
            BatteryGlyph(percent = percent)
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                "$percent%",
                style = OverclockedTypography.titleMedium,
                color = OverclockedColors.TextPrimary,
                maxLines = 1
            )
        }
    }
}

/**
 * Estimated hours of battery left (v0.1.5, item 11), from the recent
 * drain rate in the recorded samples: percent-per-hour over the
 * samples, then current level / rate. Returns null ("—" in the UI)
 * until there are at least two samples spanning 30+ minutes with a
 * real drop — no invented numbers. Charging returns null too.
 */
fun estimateBatteryHoursLeft(samples: List<BatterySample>, currentLevel: Int): Double? {
    val rate = batteryDrainRatePerHour(samples) ?: return null
    if (rate <= 0.0) return null
    return currentLevel / rate
}

/**
 * Downsample factor for decoding an image file (v0.1.12): the
 * largest power of two that still leaves the decoded image at or
 * above [targetMaxDim] on its long edge — BitmapFactory only honors
 * powers of two for inSampleSize anyway, so the old `(maxDim / 800)`
 * arithmetic silently rounded DOWN and over-shrank images. A source
 * smaller than the target is never upsampled here (sample 1); the
 * renderer's scaling handles that case instead.
 */
internal fun decodeSampleSize(maxDim: Int, targetMaxDim: Int): Int {
    var sample = 1
    while (maxDim / (sample * 2) >= targetMaxDim) sample *= 2
    return sample
}

/**
 * Loads an artwork bitmap for a game/console (v0.1.5): a cached file
 * path (legacy SteamGridDB scrape, under filesDir/artwork/) is decoded
 * from disk; an SAF content URI — a manual pick, or a scrape saved
 * into the picked launcher data folder (v0.2.0, bug 2) — goes through
 * the same downsampled photo loader as the photo widget. The stored
 * path already points at the right location in either case, so no
 * probing is needed; legacy art keeps working untouched. Null when
 * unreadable.
 *
 * v0.1.12: the decode cap is 1600px on the long edge, not 800 —
 * the old cap decoded a 920px SteamGridDB grid to 460px and then
 * stretched it across a full-width hero (~1000dp wide, ~2000px at
 * 2x density), which is where the softness came from. 1600px stays
 * crisp at every tile size the launcher shows, and the decode is
 * still downsampled so a huge source does not blow up memory.
 */
@Composable
fun rememberArtworkBitmap(context: Context, path: String?, maxDim: Int = ARTWORK_MAX_DIM): androidx.compose.ui.graphics.ImageBitmap? =
    rememberArtworkLoad(context, path, maxDim).bitmap

/**
 * The minus badge (v0.1.3, item 6): a small red circle in the top corner
 * of a home item while the home screen is in edit mode. Tapping it asks
 * for confirmation before the item is removed — it never removes on tap
 * alone.
 */
@Composable
fun RemoveBadge(onClick: () -> Unit, modifier: Modifier = Modifier) {
    // Home refresh (Dec 19, 2026): accent × circle.
    val accent = LocalAccentColor.current
    Box(
        modifier = modifier
            .padding(4.dp)
            .size(28.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(accent)
            .focusOutline(14.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text("×", style = OverclockedTypography.titleMedium, color = accent.readableOn())
    }
}

/**
 * The small move controls shown under a home item in edit mode:
 * up/down (or left/right, depending on the section). Resizing is done
 * with the corner handle on the tile itself (v0.1.4) — the old
 * size-cycling button is gone.
 */
@Composable
fun EditControlRow(
    onMoveUp: () -> Unit,
    moveUpEnabled: Boolean,
    onMoveDown: () -> Unit,
    moveDownEnabled: Boolean,
    moveUpText: String = "↑",
    moveDownText: String = "↓",
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        EditMiniButton(text = moveUpText, enabled = moveUpEnabled, onClick = onMoveUp)
        EditMiniButton(text = moveDownText, enabled = moveDownEnabled, onClick = onMoveDown)
    }
}

@Composable
private fun EditMiniButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = OverclockedColors.CardElevated),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .focusOutline(12.dp)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = OverclockedTypography.labelSmall,
            color = if (enabled) OverclockedColors.TextPrimary else OverclockedColors.TextMuted
        )
    }
}

/** A dark stat card: kicker label + big value + optional subtext. */
@Composable
fun StatCard(
    kicker: String,
    value: String,
    subtext: String? = null,
    modifier: Modifier = Modifier,
    /** v0.3.0: ring gauge (0-100) on the left, as in the redesign. */
    ringPercent: Int? = null,
    ringColor: Color? = null,
    /** v0.3.0: icon tile on the left when there is no ring. */
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    /** v0.3.0: small muted unit after the value ("/ 512 GB", "games"). */
    unit: String? = null,
) {
    val accent = LocalAccentColor.current
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent), border = HomeGlassBorder,
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().homeGlassBackground().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (ringPercent != null) {
                RingGauge(ringPercent, ringColor ?: accent, Modifier.size(46.dp))
                Spacer(Modifier.width(12.dp))
            } else if (icon != null) {
                Box(
                    Modifier.size(34.dp)
                        .background(accent.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                        .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) { androidx.compose.material3.Icon(icon, null, tint = accent, modifier = Modifier.size(18.dp)) }
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                WidgetTitle(kicker)
                Spacer(modifier = Modifier.height(2.dp))
                // A stat can be dragged down to one small square: the value
                // ellipsizes instead of spilling out of the card.
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        value,
                        style = com.overclocked.launcher.controlcenter.riftTitle(24f, 800, OverclockedColors.TextPrimary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (unit != null) {
                        Spacer(Modifier.width(5.dp))
                        Text(unit, style = com.overclocked.launcher.controlcenter.sans(11f, 700, OverclockedColors.TextMuted), maxLines = 1, modifier = Modifier.padding(bottom = 3.dp))
                    }
                }
                if (subtext != null) {
                    Text(
                        subtext,
                        style = com.overclocked.launcher.controlcenter.sans(11f, 600, OverclockedColors.TextMuted),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** Render-test hook: artwork path to a preloaded bitmap (empty in the app). */
val LocalPreviewArtwork = androidx.compose.runtime.staticCompositionLocalOf<Map<String, androidx.compose.ui.graphics.ImageBitmap>> { emptyMap() }

/** v0.3.0 ring gauge (the redesign's conic ring with a dark core and glow). */
@Composable
fun RingGauge(percent: Int, color: Color, modifier: Modifier = Modifier) {
    val p = percent.coerceIn(0, 100) / 100f
    Box(
        modifier
            .glow(color.copy(alpha = 0.35f), 12.dp)
            .drawBehind {
                val sw = size.minDimension * 0.12f
                drawCircle(Color.White.copy(alpha = 0.08f), radius = size.minDimension / 2 - sw / 2, style = androidx.compose.ui.graphics.drawscope.Stroke(sw))
                drawArc(color, -90f, 360f * p, false,
                    topLeft = androidx.compose.ui.geometry.Offset(sw / 2, sw / 2),
                    size = androidx.compose.ui.geometry.Size(size.width - sw, size.height - sw),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                drawCircle(Color(0xFF17161C), radius = size.minDimension / 2 - sw - 1f)
            },
        contentAlignment = Alignment.Center
    ) {
        Text("${percent.coerceIn(0, 100)}%", style = com.overclocked.launcher.controlcenter.sans(10.5f, 800, OverclockedColors.TextPrimary))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppRow(
    label: String,
    packageName: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    icon: androidx.compose.ui.graphics.ImageBitmap? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .focusOutline(12.dp)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            androidx.compose.foundation.Image(
                bitmap = icon,
                contentDescription = null,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(LocalAccentColor.current.darker()),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label.firstOrNull()?.uppercase() ?: "?",
                    style = OverclockedTypography.titleMedium,
                    color = Color.White
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = OverclockedTypography.bodyLarge,
                color = OverclockedColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = packageName,
                style = OverclockedTypography.bodyMedium,
                color = OverclockedColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        trailing?.invoke()
    }
}

/**
 * Loads a photo bitmap off the main thread, downsampled so a big camera
 * photo does not blow up memory. Returns null when the image cannot be
 * read (e.g. permission revoked) — callers show a placeholder instead.
 * Shared by the photo home widget and the custom home background.
 *
 * v0.1.12: same 1600px cap as artwork (was 800) — a photo widget or
 * background stretched across the screen was visibly soft before.
 */
@Composable
fun rememberPhotoBitmap(context: Context, uriString: String): androidx.compose.ui.graphics.ImageBitmap? =
    rememberArtworkLoad(context, uriString, ARTWORK_MAX_DIM).bitmap

/**
 * Decode an animated GIF off the main thread (B69, shared by the home
 * background layer and the stock-wallpaper thumbnails/preview).
 * [uriString] is either an SAF document URI (user-picked GIF) or an
 * `asset://` URI for a bundled stock wallpaper, decoded from the APK's
 * assets via [ImageDecoder.createSource] with the AssetManager. The
 * decode is capped at [maxDim] on the long edge with LOW_RAM policy,
 * matching the background layer's old 720px cap. Returns null when the
 * file cannot be decoded.
 */
suspend fun decodeGifDrawable(
    context: Context,
    uriString: String,
    maxDim: Int,
): android.graphics.drawable.Drawable? = withContext(Dispatchers.IO) {
    runCatching {
        // 0.5.0: stock wallpapers are downloaded on demand. A stock
        // value (or a pre-0.5.0 asset:// one) resolves to the local GIF
        // in Rift Launcher/Live Wallpapers; not downloaded = null, and
        // the caller shows the still preview instead.
        val stockId = com.overclocked.launcher.data.StockWallpapers.idOf(uriString)
        val location = if (stockId != null) {
            com.overclocked.launcher.data.StockWallpapers.localLocation(context, stockId) ?: return@withContext null
        } else uriString
        val source = if (location.startsWith("content://")) {
            ImageDecoder.createSource(context.contentResolver, Uri.parse(location))
        } else if (location.startsWith("/")) {
            ImageDecoder.createSource(java.io.File(location))
        } else {
            ImageDecoder.createSource(context.contentResolver, Uri.parse(location))
        }
        ImageDecoder.decodeDrawable(source) { decoder, info, _ ->
            decoder.memorySizePolicy = ImageDecoder.MEMORY_POLICY_LOW_RAM
            val max = maxOf(info.size.width, info.size.height)
            if (max > maxDim) {
                val scale = maxDim.toFloat() / max
                decoder.setTargetSize(
                    (info.size.width * scale).toInt().coerceAtLeast(1),
                    (info.size.height * scale).toInt().coerceAtLeast(1),
                )
            }
        }
    }.getOrNull()
}

/** 0.5.0: the bundled still preview (first frame) of a stock wallpaper, cropped to fill. */
@Composable
fun StockWallpaperStill(id: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    // Previews / render tests decode inline (no IO dispatcher there).
    val inline = if (androidx.compose.ui.platform.LocalInspectionMode.current) remember(id) {
        runCatching { context.assets.open("wallpaper_previews/$id.webp").use { android.graphics.BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull()
    } else null
    val bitmap by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(inline, id) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open("wallpaper_previews/$id.webp").use {
                    android.graphics.BitmapFactory.decodeStream(it)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    val b = bitmap
    if (b != null) Image(b, null, contentScale = ContentScale.Crop, modifier = modifier)
    else Box(modifier.background(Color(0xFF1C1B21)))
}

/**
 * A small animated GIF view (B69): decodes [uriString] (SAF or
 * `asset://`) and plays it in an AndroidView ImageView, CENTER_CROP.
 * Used for the stock-wallpaper thumbnails in Settings — the grid only
 * composes visible items, so only a handful of drawables are alive at
 * once. The animation starts once the view is attached and stops on
 * release, mirroring the background layer's v0.1.6 attach ordering.
 */
@Composable
fun AnimatedGifView(
    uriString: String,
    modifier: Modifier = Modifier,
    /** Long-edge decode cap; thumbnails use 320, the background uses 720. */
    maxDim: Int = 320,
) {
    val context = LocalContext.current
    var drawable by remember(uriString) {
        mutableStateOf<android.graphics.drawable.Drawable?>(null)
    }
    LaunchedEffect(uriString) {
        drawable = decodeGifDrawable(context, uriString, maxDim)
    }
    val current = drawable
    if (current != null) {
        AndroidView(
            factory = { ctx ->
                ImageView(ctx).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                }
            },
            update = { view ->
                view.setImageDrawable(current)
                (current as? android.graphics.drawable.AnimatedImageDrawable)?.start()
            },
            onRelease = { view ->
                (view.drawable as? android.graphics.drawable.AnimatedImageDrawable)?.stop()
            },
            modifier = modifier
        )
    } else {
        Box(modifier = modifier.background(Color(0xFF1C1B21)))
    }
}

/**
 * The home background layer (v0.1.2): the built-in color, or the user's
 * custom image on top of it. A custom image gets a dark scrim so text
 * stays readable over it; if the image cannot be read, the built-in
 * color underneath is what shows.
 *
 * v0.1.5: an animated GIF can be the background instead — decoded
 * with ImageDecoder into an AnimatedImageDrawable and played in an
 * AndroidView ImageView (no new dependencies; Coil-gif is not on the
 * classpath). Falls back to the static image / built-in color when no
 * GIF is set or it fails to decode.
 */
@Composable
fun HomeBackgroundLayer(
    background: HomeBackground,
    modifier: Modifier = Modifier,
    /** Render-test hook: draws this instead of the user's image. */
    previewImage: androidx.compose.ui.graphics.painter.Painter? = null,
    /** All Apps draws its own dark gradient, so the default veil stays off there. */
    readabilityVeil: Boolean = true,
    /** False pauses the GIF while another opaque page covers this layer. */
    playing: Boolean = true,
    /**
     * False drops the GIF AndroidView. A hardware ImageView can composite
     * above later Compose layers, so a game-details page must not leave it
     * in the window.
     */
    liveView: Boolean = true,
    /** The missing-download line belongs only on Settings, Home background. */
    showMissingPrompt: Boolean = false,
) {
    val context = LocalContext.current
    val customBitmap = background.customImageUri?.let { rememberPhotoBitmap(context, it) }
    // Animated GIF, decoded off the main thread. The drawable is kept
    // in state so the AndroidView below can start/stop it with the
    // composition lifecycle.
    var gifDrawable by remember(background.gifUri) {
        mutableStateOf<android.graphics.drawable.Drawable?>(null)
    }
    // 0.5.0: re-resolve when a stock wallpaper is downloaded or deleted.
    val stockRevision by com.overclocked.launcher.data.StockWallpapers.revision.collectAsState()
    val stockId = remember(background.gifUri) { com.overclocked.launcher.data.StockWallpapers.idOf(background.gifUri) }
    var stockMissing by remember(background.gifUri) { mutableStateOf(false) }
    LaunchedEffect(background.gifUri, stockRevision) {
        val decoded = background.gifUri?.let { uriString ->
            // B69: shared helper; 0.5.0: resolves stock:// to the downloaded GIF.
            decodeGifDrawable(context, uriString, 720)
        }
        gifDrawable = decoded
        stockMissing = stockId != null && decoded == null
    }
    // v0.1.6: start the animation in the AndroidView update, right
    // after setImageDrawable — that runs once the view is attached, so
    // the start can never race ahead of the attach and leave the first
    // frame frozen (the old DisposableEffect ordering could do exactly
    // that, which is why a picked GIF sometimes never animated).
    Box(modifier = modifier.background(Color(background.builtIn.argb))) {
        if (gifDrawable == null && stockMissing && stockId != null) {
            // 0.5.0: a stock wallpaper that is not downloaded (never, or
            // deleted): its bundled still preview, with a small prompt.
            StockWallpaperStill(stockId, Modifier.fillMaxSize())
            if (readabilityVeil) Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f)))
            if (showMissingPrompt) Text(
                "Live wallpaper not downloaded. Download it in Settings, Home background.",
                style = com.overclocked.launcher.controlcenter.mono(10f, 500, Color.White.copy(alpha = 0.7f)),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 24.dp, bottom = 148.dp)
                    .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            )
        } else if (gifDrawable != null && liveView) {
            val drawable = gifDrawable
            AndroidView(
                factory = { ctx ->
                    ImageView(ctx).apply {
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
                    }
                },
                update = { view ->
                    runCatching {
                        if (view.drawable !== drawable) view.setImageDrawable(drawable)
                        val animated = drawable as? android.graphics.drawable.AnimatedImageDrawable
                        if (playing) animated?.start() else animated?.stop()
                    }
                },
                onRelease = { view ->
                    runCatching {
                        (view.drawable as? android.graphics.drawable.AnimatedImageDrawable)?.stop()
                        view.setImageDrawable(null)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            if (readabilityVeil) Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.3f))
            )
        } else if (customBitmap != null || previewImage != null) {
            if (previewImage != null) {
                Image(previewImage, null, contentScale = ContentScale.Crop, alignment = BiasAlignment(0f, -0.24f), modifier = Modifier.fillMaxSize())
            } else if (customBitmap != null && runCatching { !customBitmap.asAndroidBitmap().isRecycled }.getOrDefault(true)) {
                Image(
                    bitmap = customBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            // v0.3.0: the redesign's dark veil (darker toward the dock)
            // instead of a flat 30% black, so glass tiles read cleanly.
            if (readabilityVeil) Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0x66121116), Color(0xA8121116))))
            )
        }
        // v0.3.0: the redesign's soft accent wash from the top-left corner.
        if (readabilityVeil) Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        listOf(LocalAccentColor.current.copy(alpha = 0.16f), Color.Transparent),
                        center = androidx.compose.ui.geometry.Offset.Zero,
                        radius = 1400f
                    )
                )
        )
    }
}

/** Formats accumulated playtime: 45 → "45m", 135 → "2h 15m". */
fun formatPlaytime(totalMinutes: Int): String {
    if (totalMinutes <= 0) return "0m"
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
}
