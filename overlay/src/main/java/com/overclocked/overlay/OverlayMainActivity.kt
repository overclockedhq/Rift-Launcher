package com.overclocked.overlay

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.overclocked.launcher.controlcenter.CcConfig
import com.overclocked.launcher.controlcenter.CcRepository
import com.overclocked.launcher.controlcenter.ControlCenterOverlay
import com.overclocked.launcher.controlcenter.OdinControl
import com.overclocked.launcher.controlcenter.PanelSide
import com.overclocked.launcher.controlcenter.PanelWidth
import com.overclocked.launcher.controlcenter.ScreenshotService
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class OverlayMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { OverlayApp() }
    }

    override fun onResume() {
        super.onResume()
        OverlaySync.syncAll(this)
    }
}

private val Bg = Color(0xFF121116)
private val Card = Color(0xFF1C1B21)
private val Ink = Color(0xFFF2F0F5)
private val Muted = Color(0xFF9A98A6)
private val AccentChoices = listOf(
    0xFFE05A4E.toInt() to "Coral",
    0xFF2FB8C9.toInt() to "Teal",
    0xFF5B8DEF.toInt() to "Blue",
    0xFF57C785.toInt() to "Green",
    0xFFE8C15A.toInt() to "Gold",
    0xFFC258A0.toInt() to "Pink",
)

@Composable
private fun OverlayApp() {
    val context = LocalContext.current
    val prefs = remember { OverlayPrefs(context.applicationContext) }
    val setupDone by prefs.setupDone.collectAsState(initial = false)
    if (!setupDone) OverlaySetupScreen(prefs) else OverlaySettingsScreen(prefs)
}

@Composable
private fun OverlaySetupScreen(prefs: OverlayPrefs) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by remember { mutableIntStateOf(0) }
    var tick by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    val bluetoothLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    val notifyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }

    val overlayOk = remember(tick) { Settings.canDrawOverlays(context) }
    val accessOk = remember(tick) { ScreenshotService.isEnabled(context) }
    val notificationAccessOk = remember(tick) { OverlayNotificationListener.isEnabled(context) }
    val writeOk = remember(tick) { Settings.System.canWrite(context) }
    val dndOk = remember(tick) {
        context.getSystemService(android.app.NotificationManager::class.java).isNotificationPolicyAccessGranted
    }
    val btOk = remember(tick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
    }
    val camOk = remember(tick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }
    val notifyOk = remember(tick) {
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }
    val usageOk = remember(tick) { hasUsageAccess(context) }
    val isAyn = remember { OdinControl.isAyn(context) }
    val isRetroid = remember { isRetroid(context) }
    val aynBarOn = remember(tick) {
        OdinControl.readRaw(context, OdinControl.Key.FLOATING_ICON.setting)?.trim()?.let { it != "0" }
    }

    data class Step(
        val title: String,
        val why: String,
        val done: Boolean,
        val action: String,
        val optional: Boolean = false,
        val onAction: () -> Unit,
    )

    val steps = buildList {
        add(
            Step(
                "Display over other apps",
                "The edge handle, Control Center, and metrics overlay draw on top of games. Android only allows that after you turn this on for Rift Overlay.",
                overlayOk,
                "Open display over other apps",
            ) { open(context, Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:${context.packageName}") },
        )
        add(
            Step(
                "Accessibility service",
                "Hold Select and press R3 in a game to open the Control Center. The Screenshot tile also uses this service. It only watches that button combo and reads nothing on screen.",
                accessOk,
                "Open accessibility settings",
            ) { open(context, Settings.ACTION_ACCESSIBILITY_SETTINGS) },
        )
        add(
            Step(
                "Notification access",
                "The Discord overlay uses this to see when the Discord app is in a voice call, and to use Discord's mute, deafen, and leave actions. It does not read message contents for that overlay.",
                notificationAccessOk,
                "Open notification access",
                optional = true,
            ) { open(context, Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) },
        )
        if (Build.VERSION.SDK_INT >= 33) {
            add(
                Step(
                    "Allow restricted settings",
                    "Android 13 and up can grey out Accessibility for apps installed from an APK. Open App info, tap the menu in the top corner, choose Allow restricted settings, then come back and turn the service on.",
                    accessOk,
                    "Open app info",
                    optional = true,
                    onAction = { open(context, Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}") },
                ),
            )
        }
        add(
            Step(
                "Modify system settings",
                "The brightness slider and the fan, performance, and refresh rate tiles need this so they can change device settings.",
                writeOk,
                "Open modify system settings",
            ) { open(context, Settings.ACTION_MANAGE_WRITE_SETTINGS, "package:${context.packageName}") },
        )
        add(
            Step(
                "Do Not Disturb access",
                "The Do Not Disturb tile in the Control Center can only switch DND on and off after this is allowed.",
                dndOk,
                "Open Do Not Disturb access",
            ) { open(context, Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS) },
        )
        add(
            Step(
                "Bluetooth",
                "The Bluetooth tile needs this permission to turn Bluetooth on and off.",
                btOk,
                "Grant Bluetooth",
            ) { bluetoothLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT) },
        )
        add(
            Step(
                "Camera",
                "The Flashlight tile uses the camera flash. Android treats that as camera access.",
                camOk,
                "Grant camera",
            ) { cameraLauncher.launch(Manifest.permission.CAMERA) },
        )
        add(
            Step(
                "Usage access",
                "Now Playing in the Control Center uses usage access to see which game is in front.",
                usageOk,
                "Open usage access",
            ) { open(context, Settings.ACTION_USAGE_ACCESS_SETTINGS) },
        )
        if (Build.VERSION.SDK_INT >= 33) {
            add(
                Step(
                    "Notifications",
                    "The overlay runs as a foreground service. Android shows a quiet notification while the edge handle or metrics overlay is on.",
                    notifyOk,
                    "Allow notifications",
                ) { notifyLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
            )
        }
        if (isAyn) {
            add(
                Step(
                    "Turn off the AYN side bar",
                    "AYN's stock Floating Icon sits on the same screen edge as the Rift handle. Turn it off so the Rift overlay can work over it.",
                    aynBarOn == false,
                    "Turn off AYN side bar",
                ) {
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            OdinControl.writeInt(context, OdinControl.Key.FLOATING_ICON, 0)
                        }
                        tick++
                    }
                },
            )
        } else if (isRetroid) {
            add(
                Step(
                    "Turn off the Retroid sidebar",
                    "The stock Retroid sidebar sits on the screen edge. Turn it off in the device settings so the Rift overlay can sit on top.",
                    false,
                    "Open device settings",
                    optional = true,
                    onAction = { open(context, Settings.ACTION_SETTINGS) },
                ),
            )
        }
    }

    val current = steps[step.coerceIn(0, steps.lastIndex)]
    Column(
        Modifier.fillMaxSize().background(Bg).verticalScroll(rememberScrollState()).padding(36.dp),
    ) {
        Text("Rift Overlay setup", style = riftTitle(26f, 800, Ink))
        Spacer(Modifier.height(6.dp))
        Text(
            "Step ${step + 1} of ${steps.size}. Do these in order. You can skip a step and finish it later in settings.",
            style = sans(14f, 600, Muted),
        )
        Spacer(Modifier.height(18.dp))
        CardBlock {
            Text(current.title, style = riftTitle(22f, 800, Ink))
            Spacer(Modifier.height(8.dp))
            Text(current.why, style = sans(14f, 600, Muted))
            Spacer(Modifier.height(12.dp))
            Text(if (current.done) "Done" else "Not yet", style = sans(13f, 800, if (current.done) Color(0xFF57C785) else Color(0xFFE8C15A)))
            Spacer(Modifier.height(12.dp))
            Pill(current.action, onClick = current.onAction)
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (step > 0) Pill("Back") { step-- }
            if (step < steps.lastIndex) Pill("Next") { step++ }
            else Pill("Finish setup") {
                scope.launch {
                    val repo = CcRepository(context.applicationContext)
                    repo.update { it.copy(edgeHandle = true, controllerShortcut = true) }
                    prefs.setSetupDone(true)
                    OverlaySync.syncAll(context)
                }
            }
        }
    }
}

@Composable
private fun OverlaySettingsScreen(prefs: OverlayPrefs) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { CcRepository(context.applicationContext) }
    val cfg by repo.config.collectAsState(initial = CcConfig())
    val accent by prefs.accentArgb.collectAsState(initial = OverlayPrefs.DEFAULT_ACCENT)
    val dual by prefs.dualScreen.collectAsState(initial = false)
    val bottom by prefs.bottomOverlay.collectAsState(initial = true)
    var tick by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    val launcherPresent = remember(tick) { OverlayAppHost.launcherInstalled(context) }
    val overlayOk = remember(tick) { Settings.canDrawOverlays(context) }
    val accessOk = remember(tick) { ScreenshotService.isEnabled(context) }
    val writeOk = remember(tick) { Settings.System.canWrite(context) }
    val isAyn = remember { OdinControl.isAyn(context) }
    val isRetroid = remember { isRetroid(context) }
    val aynBarOn = remember(tick) {
        OdinControl.readRaw(context, OdinControl.Key.FLOATING_ICON.setting)?.trim()?.let { it != "0" }
    }
    val accentColor = Color(accent)

    LaunchedEffect(cfg, dual, bottom, tick) { OverlaySync.syncAll(context) }

    Column(
        Modifier.fillMaxSize().background(Bg).verticalScroll(rememberScrollState()).padding(36.dp),
    ) {
        Text("Rift Overlay", style = riftTitle(28f, 800, Ink))
        Spacer(Modifier.height(6.dp))
        Text("Control Center, edge handle, and metrics overlay without the full launcher.", style = sans(14f, 600, Muted))
        Spacer(Modifier.height(14.dp))

        if (launcherPresent) {
            CardBlock {
                Text("Rift launcher is installed", style = sans(16f, 800, Ink))
                Spacer(Modifier.height(6.dp))
                Text(
                    "The launcher already draws the overlay and edge handle, so this app steps aside and does not draw a second copy. Uninstall the launcher if you want this app to run the overlay instead.",
                    style = sans(13f, 600, Muted),
                )
            }
        }

        CardBlock {
            Text("Also try our launcher if you like the overlay", style = sans(14f, 700, accentColor))
            Spacer(Modifier.height(4.dp))
            Text(
                "Rift is the handheld launcher from the same team. Open overclockedhq.com/rift to learn more.",
                style = sans(12.5f, 600, Muted),
                modifier = Modifier.clickable {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://overclockedhq.com/rift")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                },
            )
        }

        Section("Overlay")
        ToggleRow("Control Center in games", "Hold Select, press R3 in any game or emulator.", cfg.controllerShortcut && accessOk) { on ->
            scope.launch { repo.update { it.copy(controllerShortcut = on) } }
            if (on && !accessOk) open(context, Settings.ACTION_ACCESSIBILITY_SETTINGS)
        }
        ToggleRow("Edge handle", "Swipe in from the screen edge over any app.", cfg.edgeHandle && overlayOk) { on ->
            scope.launch { repo.update { it.copy(edgeHandle = on) } }
            OverlaySync.syncAll(context)
        }
        ToggleRow("Metrics overlay", "Show FPS, temps, and battery over games.", cfg.overlayOn) { on ->
            scope.launch { repo.update { it.copy(overlayOn = on) } }
            OverlaySync.syncAll(context)
        }
        CardBlock {
            Text("Edge handle visibility", style = sans(15f, 800, Ink))
            Text("${(cfg.handleAlpha * 100).toInt()}%", style = sans(13f, 600, Muted))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Less") { scope.launch { repo.update { it.copy(handleAlpha = (it.handleAlpha - 0.1f).coerceIn(0f, 1f)) } } }
                Pill("More") { scope.launch { repo.update { it.copy(handleAlpha = (it.handleAlpha + 0.1f).coerceIn(0f, 1f)) } } }
            }
        }

        Section("Appearance")
        CardBlock {
            Text("Accent color", style = sans(15f, 800, Ink))
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AccentChoices.forEach { (argb, label) ->
                    val on = accent == argb
                    Text(
                        label,
                        style = sans(12f, 800, if (on) Color.White else Muted),
                        modifier = Modifier
                            .background(if (on) Color(argb) else Card, RoundedCornerShape(999.dp))
                            .border(1.dp, Color(argb), RoundedCornerShape(999.dp))
                            .clickable {
                                scope.launch {
                                    prefs.setAccent(argb)
                                    repo.update { it.copy(accent = argb.toLong() and 0xFFFFFFFFL) }
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
        ChoiceRow("Panel side", listOf("Left", "Right"), if (cfg.panelSide == PanelSide.LEFT) "Left" else "Right") { label ->
            scope.launch { repo.update { it.copy(side = if (label == "Left") PanelSide.LEFT.name else PanelSide.RIGHT.name) } }
        }
        ChoiceRow(
            "Panel width",
            listOf("Slim", "Standard", "Wide"),
            when (cfg.panelWidth) {
                PanelWidth.NARROW -> "Slim"
                PanelWidth.WIDE -> "Wide"
                else -> "Standard"
            },
        ) { label ->
            scope.launch {
                repo.update {
                    it.copy(
                        width = when (label) {
                            "Slim" -> PanelWidth.NARROW.name
                            "Wide" -> PanelWidth.WIDE.name
                            else -> PanelWidth.MEDIUM.name
                        },
                    )
                }
            }
        }
        CardBlock {
            Text("Panel visibility", style = sans(15f, 800, Ink))
            Text("${(cfg.glass * 100).toInt()}%", style = sans(13f, 600, Muted))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Less") { scope.launch { repo.update { it.copy(glass = (it.glass - 0.1f).coerceIn(0f, 1f)) } } }
                Pill("More") { scope.launch { repo.update { it.copy(glass = (it.glass + 0.1f).coerceIn(0f, 1f)) } } }
            }
        }

        Section("Tiles and layout")
        CardBlock {
            Text("Move and arrange tiles", style = sans(15f, 800, Ink))
            Spacer(Modifier.height(6.dp))
            Text(
                "Open the Control Center, then press Y to adjust. Move tiles and sections, add or remove them, then press A when you are done. The same edit mode works from the in-overlay controls.",
                style = sans(13f, 600, Muted),
            )
            Spacer(Modifier.height(10.dp))
            Pill("Open Control Center") {
                if (!launcherPresent) ControlCenterOverlay.open(context)
            }
            Spacer(Modifier.height(8.dp))
            Pill("Edit tiles now") {
                if (!launcherPresent && ControlCenterOverlay.open(context)) {
                    // Edit mode is entered from the panel with Y, matching the launcher overlay.
                }
            }
        }

        if (isAyn || isRetroid) {
            Section("Device sidebar")
            if (isAyn) {
                ToggleRow(
                    "AYN side bar",
                    "AYN's stock Floating Icon strip. Turn it off so it does not overlap the Rift handle.",
                    aynBarOn != false,
                ) { on ->
                    scope.launch {
                        withContext(Dispatchers.IO) { OdinControl.writeInt(context, OdinControl.Key.FLOATING_ICON, if (on) 1 else 0) }
                        tick++
                    }
                }
            }
            if (isRetroid) {
                CardBlock {
                    Text("Retroid sidebar", style = sans(15f, 800, Ink))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Turn off the stock Retroid sidebar so the Rift overlay can sit on top.",
                        style = sans(13f, 600, Muted),
                    )
                    Spacer(Modifier.height(8.dp))
                    Pill("Open device settings") { open(context, Settings.ACTION_SETTINGS) }
                }
            }
        }

        Section("Dual screen")
        ToggleRow(
            "Dual screen",
            "On handhelds with two screens, such as the AYN Thor, use the second display for the overlay.",
            dual,
        ) { on ->
            scope.launch { prefs.setDualScreen(on) }
        }
        if (dual) {
            ToggleRow(
                "Overlay on the bottom screen",
                "Show the Control Center on the bottom screen, the same place the launcher uses for its dual-screen Control Center.",
                bottom,
            ) { on ->
                scope.launch { prefs.setBottomOverlay(on) }
            }
        }

        Section("Permissions")
        PermLine("Display over other apps", overlayOk) { open(context, Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:${context.packageName}") }
        PermLine("Accessibility", accessOk) { open(context, Settings.ACTION_ACCESSIBILITY_SETTINGS) }
        PermLine("Notification access", remember(tick) { OverlayNotificationListener.isEnabled(context) }) {
            open(context, Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        }
        PermLine("Modify system settings", writeOk) { open(context, Settings.ACTION_MANAGE_WRITE_SETTINGS, "package:${context.packageName}") }
        Spacer(Modifier.height(8.dp))
        Pill("Run setup again") { scope.launch { prefs.setSetupDone(false) } }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Section(title: String) {
    Spacer(Modifier.height(10.dp))
    Text(title, style = riftTitle(18f, 800, Ink))
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun CardBlock(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(bottom = 10.dp)
            .background(Card, RoundedCornerShape(16.dp))
            .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) { content() }
}

@Composable
private fun ToggleRow(title: String, why: String, on: Boolean, onChange: (Boolean) -> Unit) {
    CardBlock {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(title, style = sans(15f, 800, Ink))
                Text(why, style = sans(12.5f, 600, Muted))
            }
            Pill(if (on) "On" else "Off") { onChange(!on) }
        }
    }
}

@Composable
private fun ChoiceRow(title: String, options: List<String>, selected: String, onSelect: (String) -> Unit) {
    CardBlock {
        Text(title, style = sans(15f, 800, Ink))
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { label ->
                Pill(if (label == selected) "$label selected" else label) { onSelect(label) }
            }
        }
    }
}

@Composable
private fun PermLine(title: String, granted: Boolean, onOpen: () -> Unit) {
    CardBlock {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = sans(15f, 800, Ink), modifier = Modifier.weight(1f))
            if (granted) Text("Allowed", style = sans(13f, 800, Color(0xFF57C785)))
            else Pill("Allow", onClick = onOpen)
        }
    }
}

@Composable
private fun Pill(label: String, onClick: () -> Unit) {
    Text(
        label,
        style = sans(13f, 800, Color.White),
        modifier = Modifier
            .background(Color(0xFFE05A4E), RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

private fun open(context: android.content.Context, action: String, data: String? = null) {
    val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (data != null) intent.data = Uri.parse(data)
    runCatching { context.startActivity(intent) }
}

private fun hasUsageAccess(context: android.content.Context): Boolean {
    val appOps = context.getSystemService(android.app.AppOpsManager::class.java)
    val mode = appOps.checkOpNoThrow(
        android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
        android.os.Process.myUid(),
        context.packageName,
    )
    return mode == android.app.AppOpsManager.MODE_ALLOWED
}

private fun isRetroid(context: android.content.Context): Boolean {
    val blob = (Build.MANUFACTURER + " " + Build.BRAND + " " + Build.MODEL).lowercase()
    return "retroid" in blob || "rp5" in blob || "rp6" in blob || "rp4" in blob
}
