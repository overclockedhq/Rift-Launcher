package com.overclocked.launcher.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.overclocked.launcher.controlcenter.CcConfig
import com.overclocked.launcher.controlcenter.CcRepository
import com.overclocked.launcher.controlcenter.EdgeHandleService
import com.overclocked.launcher.controlcenter.OdinControl
import com.overclocked.launcher.controlcenter.PanelSide
import com.overclocked.launcher.controlcenter.PanelWidth
import com.overclocked.launcher.controlcenter.ScreenshotService
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.focusOutline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * v0.4.0 (31): the Control Panel settings tab and the control center step of
 * first-run setup. Every control center option lives here and nowhere else.
 */
object RiftCc {
    /** Drop the Overclocked Discord invite in here when it is ready; the notice links it then. */
    const val DISCORD_INVITE_URL: String = ""

    const val BETA_NOTICE =
        "Heads up: Rift's control center is built mainly for the AYN Odin 3, but it should work on other " +
            "handhelds too. If something doesn't work right on your device, let us know in the Overclocked " +
            "Discord so we can fix it."
}

/** Live permission and device state behind the Control Panel rows. */
data class CcPerms(
    val accessibility: Boolean = false,
    val overlay: Boolean = false,
    val writeSettings: Boolean = false,
    val isAyn: Boolean = true,
    /** AYN's stock side bar: true on, false off, null unknown. */
    val aynFloatingIcon: Boolean? = true,
    val restrictedHint: Boolean = Build.VERSION.SDK_INT >= 33,
)

/** Everything a row can ask for; the stateful wrapper wires these to the system. */
open class CcPanelActions {
    open fun update(block: (CcConfig) -> CcConfig) {}
    open fun controllerShortcut(on: Boolean) {}
    open fun edgeHandle(on: Boolean) {}
    open fun master(on: Boolean) {}
    open fun openAccessibility() {}
    open fun openOverlay() {}
    open fun openWriteSettings() {}
    open fun openAppInfo() {}
    open fun aynFloatingIcon(on: Boolean) {}
    open fun openDiscord() {}
}

@Composable
fun rememberCcPanelState(): Triple<CcConfig, CcPerms, CcPanelActions> {
    // Previews (Paparazzi) get a still, sample state: no DataStore, no system calls.
    if (androidx.compose.ui.platform.LocalInspectionMode.current) {
        return Triple(
            CcConfig(edgeHandle = true, handleAlpha = 0.4f, glass = 0.8f),
            CcPerms(accessibility = true, overlay = true, writeSettings = false, isAyn = true, aynFloatingIcon = true, restrictedHint = true),
            CcPanelActions(),
        )
    }
    return rememberLiveCcPanelState()
}

@Composable
private fun rememberLiveCcPanelState(): Triple<CcConfig, CcPerms, CcPanelActions> {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { CcRepository(context.applicationContext) }
    val cfg by repo.config.collectAsState(initial = CcConfig())
    var tick by remember { mutableStateOf(0) }
    var aynNote by remember { mutableStateOf<Boolean?>(null) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    val perms = remember(tick, aynNote) {
        CcPerms(
            accessibility = ScreenshotService.isEnabled(context),
            overlay = android.provider.Settings.canDrawOverlays(context),
            writeSettings = android.provider.Settings.System.canWrite(context),
            isAyn = runCatching { OdinControl.isAyn(context) }.getOrDefault(false),
            aynFloatingIcon = OdinControl.readRaw(context, OdinControl.Key.FLOATING_ICON.setting)?.trim()?.let { it != "0" },
        )
    }
    LaunchedEffect(cfg.edgeHandle, perms.overlay) {
        if (cfg.edgeHandle && perms.overlay) EdgeHandleService.sync(context.applicationContext, true)
    }
    val actions = remember(perms) {
        fun open(i: Intent) { runCatching { context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
        object : CcPanelActions() {
            override fun update(block: (CcConfig) -> CcConfig) { scope.launch { repo.update(block) } }
            override fun controllerShortcut(on: Boolean) {
                update { it.copy(controllerShortcut = on) }
                if (on && !perms.accessibility) openAccessibility()
            }
            override fun edgeHandle(on: Boolean) {
                update { it.copy(edgeHandle = on) }
                if (on && !perms.overlay) openOverlay() else EdgeHandleService.sync(context.applicationContext, on)
            }
            override fun master(on: Boolean) {
                update { it.copy(controllerShortcut = on, edgeHandle = on) }
                if (!on) EdgeHandleService.sync(context.applicationContext, false)
                else if (perms.overlay) EdgeHandleService.sync(context.applicationContext, true)
                else openOverlay()
            }
            override fun openAccessibility() = open(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
            override fun openOverlay() = open(Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
            override fun openWriteSettings() = open(Intent(android.provider.Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}")))
            override fun openAppInfo() = open(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
            override fun openDiscord() { if (RiftCc.DISCORD_INVITE_URL.isNotBlank()) open(Intent(Intent.ACTION_VIEW, Uri.parse(RiftCc.DISCORD_INVITE_URL))) }
            override fun aynFloatingIcon(on: Boolean) {
                scope.launch {
                    val r = withContext(Dispatchers.IO) { setAynFloatingIcon(context, on) }
                    aynNote = r
                    tick++
                }
            }
        }
    }
    return Triple(cfg, perms.copy(aynFloatingIcon = perms.aynFloatingIcon), actions)
}

/**
 * AYN's side bar is the `is_show_floatingIcon` system setting (1 on, 0 off),
 * the same switch as "Floating Icon" in AYN's quick panel. Written through
 * Settings.System, then AYN's PServerBinder, and read back. False when the
 * device refused both, so the UI shows the manual instruction.
 */
fun setAynFloatingIcon(context: Context, on: Boolean): Boolean =
    runCatching { OdinControl.writeInt(context, OdinControl.Key.FLOATING_ICON, if (on) 1 else 0).ok }.getOrDefault(false)

const val AYN_FLOATING_ICON_STEPS = "If it doesn't change, swipe down from the top of the screen and turn off Floating Icon in AYN's quick panel."

// ---------------------------------------------------------------- UI pieces

@Composable
private fun CpCard(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier.fillMaxWidth().padding(bottom = 10.dp)
            .background(com.overclocked.launcher.ui.components.GlassFill, shape)
            .border(1.dp, Color.White.copy(alpha = 0.07f), shape)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) { content() }
}

@Composable
private fun CpTitle(title: String, description: String?) {
    Text(title, style = sans(15f, 800, OverclockedColors.TextPrimary))
    if (description != null) Text(description, style = sans(11.5f, 600, OverclockedColors.TextMuted))
}

@Composable
private fun CpSeg(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val accent = LocalAccentColor.current
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            val shape = RoundedCornerShape(999.dp)
            Text(
                label,
                style = sans(13f, 800, if (on) Color.White else OverclockedColors.TextMuted),
                modifier = Modifier
                    .clip(shape)
                    .background(if (on) accent else Color(0xFF1E1D24), shape)
                    .border(1.dp, if (on) accent else Color.White.copy(alpha = 0.08f), shape)
                    .clickable { onSelect(i) }
                    .focusOutline()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun CpRow(title: String, description: String?, trailing: @Composable () -> Unit) {
    CpCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) { CpTitle(title, description) }
            trailing()
        }
    }
}

@Composable
private fun CpOnOff(title: String, description: String?, on: Boolean, onChange: (Boolean) -> Unit) =
    CpRow(title, description) { CpSeg(listOf("Off", "On"), if (on) 1 else 0) { onChange(it == 1) } }

/** 0..100% in 10% steps; d-pad left/right, tap or drag. */
@Composable
private fun CpSlider(title: String, description: String, value: Float, onChange: (Float) -> Unit) {
    val accent = LocalAccentColor.current
    fun snap(v: Float) = ((v * 10).roundToInt().coerceIn(0, 10)) / 10f
    var w by remember { mutableStateOf(1) }
    CpCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { CpTitle(title, description) }
            Text("${(value * 100).roundToInt()}%", style = riftTitle(18f, 800, OverclockedColors.TextPrimary))
        }
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier.fillMaxWidth().height(28.dp)
                .onSizeChanged { w = it.width.coerceAtLeast(1) }
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (e.key) {
                        Key.DirectionLeft -> { onChange(snap(value - 0.1f)); true }
                        Key.DirectionRight -> { onChange(snap(value + 0.1f)); true }
                        else -> false
                    }
                }
                .focusOutline()
                .focusable()
                .pointerInput(Unit) { detectTapGestures { onChange(snap(it.x / w)) } }
                .pointerInput(Unit) { detectDragGestures { ch, _ -> onChange(snap(ch.position.x / w)) } },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(Modifier.fillMaxWidth().height(8.dp).background(Color(0xFF24232B), RoundedCornerShape(4.dp)))
            Box(Modifier.fillMaxWidth(value.coerceIn(0f, 1f)).height(8.dp).background(accent, RoundedCornerShape(4.dp)))
            Box(Modifier.fillMaxWidth(value.coerceIn(0.03f, 1f)), contentAlignment = Alignment.CenterEnd) {
                Box(Modifier.size(22.dp).background(Color.White, RoundedCornerShape(11.dp)).border(3.dp, accent, RoundedCornerShape(11.dp)))
            }
        }
    }
}

@Composable
fun CcBetaNotice(actions: CcPanelActions) {
    val accent = LocalAccentColor.current
    val redesign = hostedSettingsSkin() == HostedSettingsSkin.None
    val m = LocalSettingsMetrics.current
    val shape = RoundedCornerShape(if (redesign) m.px(12f) else 16.dp)
    Row(
        Modifier.fillMaxWidth().padding(bottom = if (redesign) m.px(8f) else 12.dp)
            .then(if (redesign) Modifier else Modifier.background(accent.copy(alpha = 0.10f), shape).border(1.dp, accent.copy(alpha = 0.45f), shape))
            .then(if (RiftCc.DISCORD_INVITE_URL.isNotBlank()) Modifier.clip(shape).clickable { actions.openDiscord() }.focusOutline() else Modifier)
            .padding(horizontal = if (redesign) m.px(4f) else 16.dp, vertical = if (redesign) m.px(14f) else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(if (redesign) m.px(3f) else 4.dp).height(if (redesign) m.px(40f) else 40.dp).background(accent, RoundedCornerShape(2.dp)))
        Spacer(Modifier.width(if (redesign) m.px(16f) else 12.dp))
        Column {
            Text("BETA", style = if (redesign) settingsMono(12f, 600, accent) else sans(11f, 800, accent))
            Text(RiftCc.BETA_NOTICE, style = if (redesign) settingsBody(15f, 500, SettingsSec) else sans(13f, 600, OverclockedColors.TextPrimary))
        }
    }
    if (redesign) Box(Modifier.fillMaxWidth().height(1.dp).background(SettingsLine))
}

@Composable
private fun PermRow(title: String, description: String, granted: Boolean, onOpen: () -> Unit) =
    CpRow(title, description) {
        if (granted) Text("Allowed", style = sans(13f, 800, Color(0xFF57C785)))
        else com.overclocked.launcher.ui.components.PillButton("Allow", onClick = onOpen, small = true)
    }

@Composable
private fun AynSideBarRow(perms: CcPerms, actions: CcPanelActions) {
    val on = perms.aynFloatingIcon != false
    CpOnOff(
        "AYN side bar",
        "AYN's stock Floating Icon strip on the screen edge. Turn it off so it doesn't overlap Rift's edge handle. " +
            if (perms.aynFloatingIcon == null) AYN_FLOATING_ICON_STEPS else "",
        on,
    ) { actions.aynFloatingIcon(it) }
}

/** Settings > Control Panel. */
@Composable
fun ControlPanelSettings(cfg: CcConfig, perms: CcPerms, actions: CcPanelActions) {
    Column(Modifier.fillMaxWidth()) {
        CcBetaNotice(actions)
        CpOnOff(
            "Control center in games",
            "Hold Select, press R3 in any game or emulator. " +
                if (perms.accessibility) "Accessibility is on." else "Needs Accessibility: tap On to allow it.",
            cfg.controllerShortcut && perms.accessibility,
        ) { actions.controllerShortcut(it) }
        CpOnOff(
            "Control center edge handle",
            "Swipe in or tap the screen edge over any app. " +
                if (perms.overlay) "Display over other apps is on." else "Needs Display over other apps: tap On to allow it.",
            cfg.edgeHandle && perms.overlay,
        ) { actions.edgeHandle(it) }
        CpSlider(
            "Edge handle visibility",
            "100% is fully visible. At 0% the handle is invisible, but its edge still opens the panel with a swipe or tap.",
            cfg.handleAlpha,
        ) { v -> actions.update { it.copy(handleAlpha = v) } }
        CpSlider(
            "Panel visibility",
            "How solid the control center glass is. 0% is fully see-through.",
            cfg.glass,
        ) { v -> actions.update { it.copy(glass = v) } }
        CpRow("Panel side", "Which edge the control center slides in from.") {
            CpSeg(listOf("Left", "Right"), if (cfg.panelSide == PanelSide.LEFT) 0 else 1) { i ->
                actions.update { it.copy(side = if (i == 0) PanelSide.LEFT.name else PanelSide.RIGHT.name) }
            }
        }
        CpRow("Panel width", null) {
            CpSeg(PanelWidth.entries.map { it.label }, cfg.panelWidth.ordinal) { i -> actions.update { it.copy(width = PanelWidth.entries[i].name) } }
        }
        PermRow("Modify system settings", "Lets the fan, performance and refresh rate tiles change device settings.", perms.writeSettings) { actions.openWriteSettings() }
        if (perms.isAyn) AynSideBarRow(perms, actions)
    }
}

/** First-run setup: the control center step (permissions, on/off, AYN side bar, beta notice). */
@Composable
fun ControlCenterSetupStep(cfg: CcConfig, perms: CcPerms, actions: CcPanelActions) {
    Text("Control center", style = riftTitle(22f, 800, OverclockedColors.TextPrimary))
    Spacer(Modifier.height(4.dp))
    Text(
        "Rift's control center slides in over any game for performance, fan, brightness and quick tiles. " +
            "Allow what it needs here, or switch it off.",
        style = sans(13f, 600, OverclockedColors.TextMuted),
    )
    Spacer(Modifier.height(12.dp))
    CcBetaNotice(actions)
    CpOnOff("Control center", "Edge handle and the Select + R3 shortcut over other apps.", cfg.controllerShortcut || cfg.edgeHandle) { actions.master(it) }
    PermRow("Accessibility service", "Opens the panel with Select + R3 in games and takes screenshots.", perms.accessibility) { actions.openAccessibility() }
    PermRow("Display over other apps", "Draws the edge handle and the panel over games.", perms.overlay) { actions.openOverlay() }
    PermRow("Modify system settings", "Lets the fan, performance and refresh rate tiles change device settings.", perms.writeSettings) { actions.openWriteSettings() }
    if (perms.restrictedHint) {
        CpRow(
            "Setting greyed out?",
            "Android 13 and up can block Accessibility for sideloaded apps. Open App info for Rift, tap the menu in the top corner, " +
                "choose Allow restricted settings, then come back and allow it.",
        ) { com.overclocked.launcher.ui.components.PillButton("App info", onClick = { actions.openAppInfo() }, small = true) }
    }
    if (perms.isAyn) AynSideBarRow(perms, actions)
}
