package com.overclocked.launcher.ui.screens.setup

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.data.DriverFolders
import com.overclocked.launcher.data.Permissions
import com.overclocked.launcher.services.LockScreenAccessibilityService
import com.overclocked.launcher.ui.components.LocalControllerType
import com.overclocked.launcher.ui.components.controllerKeyName
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.clickable
import kotlinx.coroutines.delay

internal enum class PermState { Pending, Granted, Skipped }

internal data class SetupPermItem(
    val id: String,
    val title: String,
    val description: String,
    val icon: SetupIcon,
    val action: String,
    val visualLabel: String,
    val group: String,
    val counted: Boolean,
    val optional: Boolean,
    val setting: Boolean = false,
    val driver: Boolean = false,
    val prompt: Boolean = false,
    val granted: Boolean,
    val visible: Boolean = true,
    val onAction: () -> Unit,
)

@Composable
internal fun SetupPermissionsPage(
    overlayGranted: Boolean,
    lockScreenEnabled: Boolean,
    onLockScreenChanged: (Boolean) -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onRequestHomeRole: () -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    refreshTick: Int,
    reduced: Boolean,
    compact: Boolean,
    onContinue: () -> Unit,
    skipSignal: Int,
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val r2 = controllerKeyName("R2", LocalControllerType.current)
    val hasFingerprint = remember {
        context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_FINGERPRINT)
    }
    var skipped by rememberSaveable { mutableStateOf(setOf<String>()) }
    var selectedId by rememberSaveable { mutableStateOf("home") }
    var grantBurst by remember { mutableStateOf(false) }
    var lastGranted by remember { mutableStateOf(setOf<String>()) }
    var driverTick by remember { mutableIntStateOf(0) }
    var pendingDest by remember { mutableStateOf<Uri?>(null) }

    val linked = remember(refreshTick, driverTick) { DriverFolders.linked(context) }
    val dest = remember(refreshTick, driverTick) { DriverFolders.downloadDest(context) }
    val defaultLabel = remember { DriverFolders.defaultLocationLabel(context) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            DriverFolders.takeRead(context, uri)
            DriverFolders.addLinked(context, uri.toString(), writable = false)
            pendingDest = uri
            driverTick++
        }
    }

    fun open(intent: Intent) {
        runCatching { context.startActivity(intent) }
    }

    val items = buildList {
        add(SetupPermItem("home", "Default home app", "Makes this launcher your home screen, so the Home key always comes back here.", SetupIcon.Home, "Choose default home app", "Your home", "Essentials", true, false, granted = Permissions.isDefaultHome(context), onAction = onRequestHomeRole))
        add(SetupPermItem("overlay", "Display over other apps", "Lets the custom lock screen show over the system lock screen.", SetupIcon.Layers, "Open display settings", "Lock screen", "Essentials", true, false, granted = overlayGranted, onAction = onOpenOverlaySettings))
        add(SetupPermItem("notifications", "Notification access", "Lets the Notifications panel ($r2) list your device notifications.", SetupIcon.Bell, "Open notification access", "Notifications", "Essentials", true, false, granted = Permissions.hasNotificationAccess(context), onAction = { open(Permissions.notificationAccessIntent()) }))
        add(SetupPermItem("settings", "Modify system settings", "Lets the brightness slider in the control center actually change brightness.", SetupIcon.Sun, "Open system settings", "Brightness", "Essentials", true, false, granted = Permissions.canWriteSettings(context), onAction = { open(Permissions.writeSettingsIntent(context)) }))
        add(SetupPermItem("dnd", "Do Not Disturb access", "Lets the Do Not Disturb toggle in the control center switch it on and off.", SetupIcon.Moon, "Open Do Not Disturb", "Quiet time", "Essentials", true, false, granted = Permissions.hasDndAccess(context), onAction = { open(Permissions.dndAccessIntent()) }))
        add(SetupPermItem("bluetooth", "Bluetooth", "Lets the Bluetooth toggle in the control center switch Bluetooth on and off.", SetupIcon.Bluetooth, "Allow Bluetooth", "Wireless", "Essentials", true, false, prompt = true, granted = Permissions.hasBluetoothConnect(context), onAction = onRequestBluetoothPermission))
        add(SetupPermItem("driver", "Driver folder", "Rift creates its own folder automatically. You can also link an existing folder to use alongside it.", SetupIcon.Folder, "Link an existing folder", "Driver folders", "Optional folders", false, true, driver = true, granted = linked.isNotEmpty(), onAction = { picker.launch(null) }))
        add(SetupPermItem("lock", "Custom lock screen", "Turn on Rift's custom lock screen. This needs Display over other apps. Android's lock screen still appears when you swipe up, so your PIN or fingerprint stays in place.", SetupIcon.Lock, if (lockScreenEnabled) "Turn off lock screen" else if (overlayGranted) "Turn on lock screen" else "Allow display over other apps", "Optional setting", "Lock screen options", false, true, setting = true, granted = lockScreenEnabled, onAction = {
            if (overlayGranted) onLockScreenChanged(!lockScreenEnabled) else onOpenOverlaySettings()
        }))
        add(SetupPermItem("fingerprint", "Fingerprint unlock", "Keeps your fingerprint working while the Rift lock screen is showing. Android will warn about accessibility access. Rift only uses it to draw the lock screen and reads nothing on screen.", SetupIcon.Finger, "Open accessibility settings", "Optional · Fingerprint devices", "Lock screen options", false, true, granted = LockScreenAccessibilityService.isEnabled(context), visible = hasFingerprint, onAction = { open(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)) }))
    }.filter { it.visible }

    val selected = items.indexOfFirst { it.id == selectedId }.let { if (it < 0) 0 else it }
    val current = items[selected]
    fun stateOf(item: SetupPermItem): PermState = when {
        item.granted -> PermState.Granted
        item.id in skipped -> PermState.Skipped
        else -> PermState.Pending
    }

    val grantedNow = items.filter { it.granted }.map { it.id }.toSet()
    LaunchedEffect(grantedNow) {
        val newly = grantedNow - lastGranted
        if (lastGranted.isNotEmpty() && newly.isNotEmpty()) {
            grantBurst = true
            delay(if (reduced) 0 else 320)
            grantBurst = false
        }
        lastGranted = grantedNow
        skipped = skipped - grantedNow
    }

    fun skipCurrent() {
        val item = items[selected]
        if (!item.granted) skipped = skipped + item.id
        val next = ((selected + 1) until items.size).firstOrNull { stateOf(items[it]) == PermState.Pending }
            ?: (0 until selected).firstOrNull { stateOf(items[it]) == PermState.Pending }
        if (next != null) selectedId = items[next].id
    }
    LaunchedEffect(skipSignal) { if (skipSignal > 0) skipCurrent() }

    val counted = items.filter { it.counted }
    val grantedCount = counted.count { it.granted }
    val skippedCount = counted.count { stateOf(it) == PermState.Skipped }
    val segs = counted.map { SetupRingSeg(it.granted, stateOf(it) == PermState.Skipped, it.id == current.id) }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().height(if (compact) 420.dp else 548.dp).padding(horizontal = 80.dp),
            horizontalArrangement = Arrangement.spacedBy(72.dp),
        ) {
            SetupHeroPanel(
                label = current.visualLabel,
                count = "$grantedCount / ${counted.size} granted",
                hint = if (grantedCount == counted.size) "All set. Your handheld is ready for the next step." else "Each part of the ring is one permission.",
                index = (selected + 1).toString().padStart(2, '0'),
                segments = segs,
                tall = false,
                reduced = reduced,
                grantBurst = grantBurst && current.granted && !current.driver,
                modifier = Modifier.width(900.dp).fillMaxHeight(),
            ) {
                AnimatedContent(
                    current.id,
                    transitionSpec = {
                        (slideInHorizontally(setupTween(300, reduced)) { 110 } + fadeIn(setupTween(300, reduced))) togetherWith
                            (slideOutHorizontally(setupTween(300, reduced)) { -110 } + fadeOut(setupTween(280, reduced)))
                    },
                    label = "perm-art",
                ) { id ->
                    if (id == "driver") DriverFolderArt(linked.map { DriverFolders.folderLabel(it.uri) }, dest != null)
                    else PermissionArt(id, reduced)
                }
            }
            PermissionDetails(
                item = current,
                state = stateOf(current),
                countedIndex = counted.indexOfFirst { it.id == current.id },
                countedSize = counted.size,
                overlayGranted = overlayGranted,
                linked = linked,
                dest = dest,
                defaultLabel = defaultLabel,
                pendingDest = pendingDest,
                onPendingDest = { pendingDest = it },
                onDriverTick = { driverTick++ },
                onPick = { picker.launch(null) },
                onSkip = { skipCurrent() },
                onLockOptions = { selectedId = "lock" },
                onNextItem = {
                    if (selected < items.lastIndex) selectedId = items[selected + 1].id else onContinue()
                },
                reduced = reduced,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
        Spacer(Modifier.height(28.dp))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 80.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Permissions", style = setupTitle(25f, 600, SetupText))
                Text("${current.group.uppercase()}  ·  ${selected + 1} OF ${items.size}", style = setupMono(15f, SetupMuted))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    counted.forEach { item ->
                        val c = when (stateOf(item)) {
                            PermState.Granted -> SetupSuccess
                            PermState.Skipped -> Color(0xFF777381)
                            else -> Color(0xFF393640)
                        }
                        Box(Modifier.size(20.dp, 5.dp).clip(RoundedCornerShape(9.dp)).background(c))
                    }
                }
                Text("$grantedCount of ${counted.size} granted", style = setupSans(17f, 600, SetupText))
                if (skippedCount > 0) Text("$skippedCount skipped", style = setupSans(17f, 600, SetupSecondary))
                if (items.size > 6) Text("← → for more", style = setupSans(17f, 600, SetupMuted))
            }
        }
        val scroll = rememberScrollState()
        LaunchedEffect(selected) {
            val tile = 310
            scroll.animateScrollTo((selected * tile - 40).coerceAtLeast(0))
        }
        Row(
            Modifier.fillMaxWidth().height(210.dp).horizontalScroll(scroll).padding(horizontal = 80.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items.forEachIndexed { index, item ->
                PermissionTile(
                    item = item,
                    state = stateOf(item),
                    selected = index == selected,
                    onClick = { selectedId = item.id },
                    modifier = Modifier.width(310.dp).height(168.dp),
                )
            }
        }
    }
}

@Composable
private fun PermissionDetails(
    item: SetupPermItem,
    state: PermState,
    countedIndex: Int,
    countedSize: Int,
    overlayGranted: Boolean,
    linked: List<DriverFolders.LinkedFolder>,
    dest: String?,
    defaultLabel: String,
    pendingDest: Uri?,
    onPendingDest: (Uri?) -> Unit,
    onDriverTick: () -> Unit,
    onPick: () -> Unit,
    onSkip: () -> Unit,
    onLockOptions: () -> Unit,
    onNextItem: () -> Unit,
    reduced: Boolean,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val stateText = when {
        item.driver && item.granted -> "Linked"
        item.driver && state == PermState.Skipped -> "Using default"
        item.driver -> "Default"
        item.setting && item.granted -> "On"
        item.setting && state == PermState.Skipped -> "Skipped"
        item.setting -> "Off"
        state == PermState.Granted -> "Granted"
        state == PermState.Skipped -> "Skipped"
        else -> "Not granted"
    }
    val kind = when {
        item.granted -> "granted"
        state == PermState.Skipped -> "skipped"
        else -> ""
    }
    Column(
        modifier.padding(top = 8.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center,
    ) {
        AnimatedContent(item.id, label = "perm-copy") { _ ->
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Text(
                        if (countedIndex >= 0) "${(countedIndex + 1).toString().padStart(2, '0')} / ${countedSize.toString().padStart(2, '0')}" else item.group.uppercase(),
                        style = setupMono(15f, accent),
                    )
                    StatusChip(stateText, kind)
                }
                Spacer(Modifier.height(24.dp))
                Text(item.title, style = setupTitle(if (item.driver && item.granted) 58f else 68f, 600, SetupText, 1.02f))
                Spacer(Modifier.height(if (item.driver && item.granted) 14.dp else 24.dp))
                Text(
                    when {
                        item.driver && linked.isNotEmpty() -> "Linked folder: ${linked.joinToString { DriverFolders.folderLabel(it.uri) }}. Rift uses this folder alongside the one it created automatically."
                        item.driver -> "Rift creates its own folder automatically at $defaultLabel. You can also link an existing folder to use alongside it."
                        else -> item.description
                    },
                    style = setupSans(if (item.driver && item.granted) 22f else 25f, 500, SetupSecondary, 1.48f),
                )
                Spacer(Modifier.height(22.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SetupGlyph(if (item.setting) SetupIcon.Lock else if (item.driver) SetupIcon.Folder else SetupIcon.External, SetupMuted, size = 19.dp)
                    Text(
                        when {
                            item.setting && !overlayGranted -> "Allow Display over other apps first."
                            item.setting -> "Optional setting. Turning it on opens no Android permission page."
                            item.driver && linked.isNotEmpty() -> "Both folders are available. Your Rift folder stays in place."
                            item.driver -> "Opens the Android folder picker."
                            item.prompt -> "Opens an Android permission prompt."
                            else -> "Opens Android settings. Rift checks for changes when you return."
                        },
                        style = setupSans(17f, 500, SetupMuted),
                    )
                }
            }
        }
        if (item.driver && linked.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            Text("SAVE NEW DRIVER DOWNLOADS TO", style = setupMono(15f, SetupSecondary))
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DestChoice("Rift drivers", "Default folder", dest == null, Modifier.weight(1f)) {
                    DriverFolders.setDownloadDest(context, null); onDriverTick()
                }
                linked.forEach { folder ->
                    DestChoice(DriverFolders.folderLabel(folder.uri), "Linked folder", dest == folder.uri, Modifier.weight(1f)) {
                        val uri = Uri.parse(folder.uri)
                        val ok = folder.writable || DriverFolders.takeWrite(context, uri)
                        if (ok) {
                            DriverFolders.markWritable(context, folder.uri, true)
                            DriverFolders.setDownloadDest(context, folder.uri)
                        } else {
                            DriverFolders.setDownloadDest(context, null)
                        }
                        onDriverTick()
                    }
                }
            }
        }
        pendingDest?.let { uri ->
            Spacer(Modifier.height(16.dp))
            Text("Save new drivers in ${DriverFolders.folderLabel(uri.toString())}?", style = setupSans(17f, 600, SetupText))
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SetupPill("Save new drivers here", {
                    val ok = DriverFolders.takeWrite(context, uri)
                    if (ok) {
                        DriverFolders.markWritable(context, uri.toString(), true)
                        DriverFolders.setDownloadDest(context, uri.toString())
                    }
                    onPendingDest(null); onDriverTick()
                }, primary = true)
                SetupPill("Keep default folder", { onPendingDest(null) }, ghost = true)
            }
        }
        Spacer(Modifier.height(28.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            val primary = when {
                item.driver && linked.isNotEmpty() -> "Next"
                item.driver -> "Link an existing folder"
                item.setting -> item.action
                item.granted -> if (item.id == "fingerprint") "Next" else "Next permission"
                else -> item.action
            }
            SetupPill(primary, {
                when {
                    item.driver && linked.isEmpty() -> onPick()
                    item.granted && !item.setting -> onNextItem()
                    else -> item.onAction()
                }
            }, primary = true)
            if (item.driver && linked.isEmpty() && state != PermState.Skipped) {
                SetupPill("Keep default", onSkip, ghost = true)
            } else if (!item.granted && state != PermState.Skipped && !item.driver) {
                SetupPill("Skip for now", onSkip, ghost = true)
            }
            if (item.id == "overlay") SetupPill("Lock screen options", onLockOptions, ghost = true)
            if (item.driver && linked.isNotEmpty()) {
                SetupPill("Link another folder", onPick, ghost = true)
                SetupPill("Unlink folder", {
                    linked.forEach { DriverFolders.unlink(context, it.uri) }
                    onDriverTick()
                }, ghost = true)
            }
        }
        Spacer(Modifier.height(28.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(SetupLine))
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SetupGlyph(SetupIcon.Shield, SetupMuted, size = 20.dp)
            Text("Skip any permission. Rift still works, and you can re-run this wizard from Settings any time.", style = setupSans(17f, 500, SetupMuted, 1.5f))
        }
    }
}

@Composable
private fun DestChoice(title: String, sub: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val accent = LocalAccentColor.current
    Row(
        modifier
            .height(92.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) Brush.horizontalGradient(listOf(accent.copy(alpha = 0.16f), SetupCard)) else Brush.horizontalGradient(listOf(SetupCard, SetupCard)))
            .border(1.dp, if (selected) accent else Color.White.copy(alpha = 0.11f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier.size(22.dp).border(if (selected) 7.dp else 2.dp, if (selected) accent else SetupMuted, CircleShape)
        )
        Column {
            Text(title, style = setupSans(18f, 700, SetupText), maxLines = 1)
            Text(sub, style = setupSans(15f, 500, SetupMuted))
        }
    }
}

@Composable
private fun PermissionTile(
    item: SetupPermItem,
    state: PermState,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val accent = LocalAccentColor.current
    Column(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .background(if (selected) SetupElevated else SetupCard.copy(alpha = 0.88f))
            .background(if (selected) Brush.verticalGradient(listOf(Color.Transparent, accent.copy(alpha = 0.20f))) else Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent)))
            .border(if (selected) 2.dp else 1.dp, if (selected) Color(0xFFF2F0F5) else SetupLine, RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 17.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Box(
                Modifier.size(43.dp).clip(RoundedCornerShape(13.dp)).background(if (selected) accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.055f)),
                contentAlignment = Alignment.Center,
            ) {
                SetupGlyph(item.icon, when {
                    item.granted -> SetupSuccess
                    selected -> accent
                    else -> SetupSecondary
                }, size = 23.dp)
            }
            Box(
                Modifier.size(28.dp).clip(CircleShape).background(if (item.granted) SetupSuccess else Color.Transparent).border(1.5.dp, if (item.granted) SetupSuccess else Color.White.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    item.granted -> SetupGlyph(SetupIcon.Check, Color(0xFF121116), size = 17.dp, stroke = 3f)
                    state == PermState.Skipped -> Text("–", style = setupSans(16f, 700, SetupMuted))
                }
            }
        }
        Column {
            Text(item.title, style = setupTitle(20f, 600, SetupText), maxLines = 1, softWrap = false)
            val st = when {
                item.driver && item.granted -> "Linked"
                item.driver -> "Default"
                item.setting && item.granted -> "On"
                item.setting -> "Off"
                state == PermState.Granted -> "Granted"
                state == PermState.Skipped -> "Skipped"
                else -> "Not granted"
            }
            Text(st + if (item.optional) " · Optional" else "", style = setupSans(15f, 600, if (item.granted) SetupSuccess else SetupMuted))
        }
    }
}
