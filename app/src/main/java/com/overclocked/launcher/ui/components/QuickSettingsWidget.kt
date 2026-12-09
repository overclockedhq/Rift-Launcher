package com.overclocked.launcher.ui.components

import androidx.lifecycle.repeatOnLifecycle
import android.bluetooth.BluetoothManager
import android.content.Context
import android.net.wifi.WifiManager
import android.provider.Settings
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.overclocked.launcher.ui.theme.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.CcIcons
import com.overclocked.launcher.controlcenter.SliderTrack
import com.overclocked.launcher.controlcenter.glow
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.QuickSettingsToggleDefaults as Q
import com.overclocked.launcher.data.TileSize
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.TileBorder
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.tileCardColor
import kotlinx.coroutines.delay

/** Live Wi-Fi state (no permission needed to read). Never throws. */
fun wifiEnabled(context: Context): Boolean = runCatching {
    (context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager)?.isWifiEnabled == true
}.getOrDefault(false)

/** Live Bluetooth state (no permission needed to read). Never throws. */
fun bluetoothEnabled(context: Context): Boolean = runCatching {
    (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter?.isEnabled == true
}.getOrDefault(false)

/** Live airplane-mode state. Never throws. */
fun airplaneEnabled(context: Context): Boolean = runCatching {
    Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
}.getOrDefault(false)

private fun batterySaverOn(context: Context): Boolean = runCatching {
    (context.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager).isPowerSaveMode
}.getOrDefault(false)

private fun brightnessFraction(context: Context): Float? = runCatching {
    Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
}.getOrNull()

private data class QsState(val label: String, val sub: String, val icon: ImageVector, val on: Boolean)

/** One toggle's current state, read-only (the control center changes them). */
private fun qsState(context: Context, id: String): QsState? = when (id) {
    Q.WIFI -> wifiEnabled(context).let { QsState("Wi-Fi", if (it) "On" else "Off", CcIcons.Wifi, it) }
    Q.BLUETOOTH -> bluetoothEnabled(context).let { QsState("Bluetooth", if (it) "On" else "Off", CcIcons.Bluetooth, it) }
    Q.AIRPLANE -> airplaneEnabled(context).let { QsState("Airplane", if (it) "On" else "Off", CcIcons.Plane, it) }
    Q.DND -> isDndOn(context).let { QsState("Do Not Disturb", if (it) "On" else "Off", CcIcons.Moon, it) }
    Q.BATTERY_SAVER -> batterySaverOn(context).let { QsState("Battery Saver", if (it) "On" else "Off", CcIcons.Bolt, it) }
    Q.KEEP_SCREEN_ON -> QsState("Keep screen on", "Control center", CcIcons.ScreenOn, false)
    Q.FLASHLIGHT -> QsState("Flashlight", "Control center", CcIcons.Flashlight, false)
    Q.SMOOTH_DISPLAY -> QsState("Smooth display", "Control center", CcIcons.Hz, false)
    else -> null
}

/**
 * The Quick settings home widget (v0.3.0): the user's chosen toggles as
 * the redesign's glowing orb chips (live state, in their saved order, as
 * many as fit) plus the current brightness. Tapping it opens the control
 * center, where everything is changed; R2 is the Notifications panel now.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QuickSettingsWidgetCard(
    size: TileSize,
    toggles: List<String> = Q.ALL.toList(),
    onClick: () -> Unit,
    onLongPress: () -> Unit = {}
) {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    // Build 37: poll only while the launcher is on screen (was: also while a game ran in front of it).
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(Unit) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while (true) { delay(2_000); tick++ }
        }
    }
    val accent = LocalAccentColor.current
    @Suppress("UNUSED_EXPRESSION") tick
    val states = toggles.mapNotNull { qsState(context, it) }
    val brightness = brightnessFraction(context)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(size.heightDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongPress)
            .focusOutline(),
        colors = CardDefaults.cardColors(containerColor = tileCardColor()), border = TileBorder
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp)) {
            val fit = ((maxWidth.value - 8f) / 128f).toInt().coerceIn(1, 6)
            val showBrightness = brightness != null && maxHeight.value >= 120f
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    states.take(fit).forEach { st -> QsChip(st, accent, Modifier.weight(1f)) }
                }
                if (showBrightness) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(CcIcons.Sun, null, tint = OverclockedColors.TextMuted, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(10.dp))
                        SliderTrack(brightness!!, accent, 6.dp, Modifier.weight(1f).height(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("${(brightness * 100).toInt()}%", style = mono(10f, 600, OverclockedColors.TextMuted))
                    }
                }
            }
        }
    }
}

@Composable
private fun QsChip(st: QsState, accent: Color, modifier: Modifier) {
    Row(
        modifier
            .background(Color(0x8C24232B), RoundedCornerShape(14.dp))
            .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(14.dp))
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(28.dp)
                .then(if (st.on) Modifier.glow(accent.copy(alpha = 0.5f), 10.dp) else Modifier)
                .background(if (st.on) accent else Color(0xFF2C2B33), CircleShape),
            contentAlignment = Alignment.Center
        ) { Icon(st.icon, null, tint = if (st.on) Color.White else OverclockedColors.TextMuted, modifier = Modifier.size(14.dp)) }
        Spacer(Modifier.width(8.dp))
        Column {
            Text(st.label, style = sans(11f, 800, OverclockedColors.TextPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(st.sub, style = sans(9.5f, 700, OverclockedColors.TextMuted), maxLines = 1)
        }
    }
}
