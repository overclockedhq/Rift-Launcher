package com.overclocked.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.BatteryDisplayMode
import com.overclocked.launcher.ui.theme.LocalRiftTheme
import com.overclocked.launcher.ui.theme.themeBaseId
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun ThemeLauncherChrome(
    greeting: String?,
    greetingSubline: String?,
    userName: String,
    use24Hour: Boolean,
    batteryDisplay: BatteryDisplayMode,
    batteryPercent: Int,
    onLongPressGreeting: () -> Unit,
    scrim: Boolean,
    title: String?,
    subtitle: String?,
    showStatusPill: Boolean,
    titleVisible: Boolean,
    fullLayout: Boolean,
    modifier: Modifier = Modifier,
) {
    val pack = LocalRiftTheme.current
    val base = themeBaseId(pack)
    if (fullLayout) return
    when (base) {
        "glass" -> LauncherTopBar(
            greeting = greeting,
            use24Hour = use24Hour,
            batteryDisplay = batteryDisplay,
            onLongPressGreeting = onLongPressGreeting,
            modifier = modifier,
            scrim = scrim,
            title = title,
            subtitle = subtitle,
            showStatusPill = showStatusPill,
            titleVisible = titleVisible,
            greetingSubline = greetingSubline,
        )
        "cyber" -> CyberHeader(userName, use24Hour, showStatusPill, modifier)
        "aero" -> AeroHeader(modifier)
        "bit" -> BitHeader(userName, modifier)
        "field" -> FieldHeader(userName, batteryPercent, use24Hour, showStatusPill, modifier)
        "zine" -> ZineHeader(userName, use24Hour, batteryPercent, showStatusPill, modifier)
        else -> LauncherTopBar(
            greeting = greeting,
            use24Hour = use24Hour,
            batteryDisplay = batteryDisplay,
            onLongPressGreeting = onLongPressGreeting,
            modifier = modifier,
            scrim = scrim,
            title = title,
            subtitle = subtitle,
            showStatusPill = showStatusPill,
            titleVisible = titleVisible,
            greetingSubline = greetingSubline,
        )
    }
}

@Composable
fun ThemeStatusOverlay(
    use24Hour: Boolean,
    batteryPercent: Int,
    showStatus: Boolean,
    fullLayout: Boolean,
    modifier: Modifier = Modifier,
    nav: com.overclocked.launcher.data.ThemeNavStyle = com.overclocked.launcher.ui.theme.LocalRiftTheme.current.slots.nav,
) {
    if (!showStatus || fullLayout) return
    val clock = clockText(use24Hour)
    when (nav) {
        com.overclocked.launcher.data.ThemeNavStyle.ICON_RIBBON -> {
            Row(
                modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xCC0C2348))
                    .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(clock, style = sans(13f, 800, Color.White))
                Text("$batteryPercent%", style = sans(12f, 700, Color(0xFFB9D4EA)))
                val context = LocalContext.current
                val radioOn = context.getSharedPreferences("rift_y2k", android.content.Context.MODE_PRIVATE)
                    .getBoolean("status_radio", false)
                if (radioOn) {
                    val radioState by com.overclocked.launcher.data.RiftRadio.state.collectAsState()
                    val line = com.overclocked.launcher.data.RadioText.pillLine(radioState).ifBlank { "Rift Radio" }
                    Text(line, style = sans(11f, 700, Color(0xFFB9D4EA)), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(160.dp))
                }
            }
        }
        com.overclocked.launcher.data.ThemeNavStyle.CABINET_TABS -> {
            Row(
                modifier.fillMaxWidth()
                    .background(Color(0xFF12081F))
                    .border(2.dp, Color(0xFFF2E9C9))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("★ RIFT CARTRIDGE ★", style = mono(10f, 800, Color(0xFFFFE14A)))
                Text("1UP", style = mono(10f, 800, Color(0xFFFFE14A)))
                Text("$batteryPercent%", style = mono(10f, 800, Color(0xFFF2E9C9)))
                Text("WI-FI OK", style = mono(10f, 800, Color(0xFFF2E9C9)))
                Text("BT ON", style = mono(10f, 800, Color(0xFFF2E9C9)))
                Text(clock, style = mono(10f, 800, Color(0xFFFFE14A)))
                Text("CREDIT 01", style = mono(10f, 800, Color(0xFFFFE14A)))
            }
        }
        com.overclocked.launcher.data.ThemeNavStyle.LEFT_TELEMETRY -> {
            Column(
                modifier
                    .width(com.overclocked.launcher.ui.theme.ThemeRightSidebarWidth)
                    .fillMaxHeight()
                    .background(Color(0xEE07060F))
                    .border(1.dp, Color(0x6600F0FF))
                    .padding(vertical = 10.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(clock, style = mono(8f, 800, Color(0xFF00F0FF)))
                Text("$batteryPercent%", style = mono(9f, 800, Color(0xFFFFE14A)))
            }
        }
        else -> {}
    }
}

@Composable
private fun CyberHeader(userName: String, use24Hour: Boolean, showStatus: Boolean, modifier: Modifier) {
    val hour = LocalTime.now().hour
    val session = when {
        hour < 12 -> "morning_session"
        hour < 18 -> "afternoon_session"
        else -> "evening_session"
    }
    val user = userName.ifBlank { "player" }.lowercase().replace(" ", "_")
    val stamp = LocalDate.now().format(DateTimeFormatter.ISO_DATE) + " " + clockText(true)
    Row(
        modifier.fillMaxWidth().padding(start = 18.dp, end = 40.dp, top = 10.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("> $session --user $user", style = mono(13f, 800, Color(0xFF00F0FF)), modifier = Modifier.weight(1f))
        if (showStatus) Text("[TUE $stamp]", style = mono(11f, 700, Color(0xFFFFE14A)))
    }
}

@Composable
private fun AeroHeader(modifier: Modifier) {
    Row(
        modifier.fillMaxWidth().padding(start = 22.dp, end = 18.dp, top = 10.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Rift Aero", style = sans(18f, 800, Color.White), modifier = Modifier.weight(1f))
    }
}

@Composable
private fun BitHeader(userName: String, modifier: Modifier) {
    val name = userName.ifBlank { "PLAYER" }.uppercase()
    val date = LocalDate.now().format(DateTimeFormatter.ofPattern("EEE MMM d")).uppercase()
    Row(
        modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("HELLO, $name!", style = riftTitle(20f, 800, Color(0xFFFFE14A)))
        Spacer(Modifier.width(12.dp))
        Text("$date · PLAYER 1", style = mono(11f, 700, Color(0xFFF2E9C9)))
    }
}

@Composable
private fun FieldHeader(userName: String, batteryPercent: Int, use24Hour: Boolean, showStatus: Boolean, modifier: Modifier) {
    val hour = LocalTime.now().hour
    val shift = when {
        hour < 12 -> "MORNING"
        hour < 18 -> "AFTERNOON"
        else -> "EVENING"
    }
    val name = userName.ifBlank { "OPERATOR" }.uppercase()
    val date = LocalDate.now().format(DateTimeFormatter.ofPattern("EEE MM-dd")).uppercase()
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (showStatus) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("● FIELD UNIT 01", style = mono(11f, 800, Color(0xFFFF6A2A)), modifier = Modifier.weight(1f))
                Text("BAT $batteryPercent%    WIFI OK    BT ON    CLK ${clockText(use24Hour)}", style = mono(11f, 700, Color(0xFFE8E0D4)))
            }
            Spacer(Modifier.height(6.dp))
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text("OPERATOR $name", style = riftTitle(18f, 800, Color.White))
            Spacer(Modifier.width(10.dp))
            Text("SHIFT $shift · $date", style = mono(11f, 700, Color(0xFFFF6A2A)))
        }
    }
}

@Composable
private fun ZineHeader(userName: String, use24Hour: Boolean, batteryPercent: Int, showStatus: Boolean, modifier: Modifier) {
    val date = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d"))
    val name = userName.ifBlank { "reader" }
    Column(modifier.fillMaxWidth().background(Color(0xFFF4EFE4)).padding(horizontal = 18.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Vol. 1 · Issue 22 · $date", style = sans(11f, 600, Color(0xFF141311)), modifier = Modifier.weight(1f))
            if (showStatus) Text("Wi-Fi connected   Bluetooth on   Battery $batteryPercent%   ${clockText(use24Hour)}", style = sans(11f, 600, Color(0xFF141311)))
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text("The Rift Zine", style = riftTitle(22f, 800, Color(0xFF141311)))
            Spacer(Modifier.width(10.dp))
            Text("Evening edition for $name", style = sans(12f, 600, Color(0xFF5A5348)))
        }
    }
}

private fun clockText(use24Hour: Boolean): String {
    val pattern = if (use24Hour) "HH:mm" else "h:mm a"
    return LocalTime.now().format(DateTimeFormatter.ofPattern(pattern))
}
