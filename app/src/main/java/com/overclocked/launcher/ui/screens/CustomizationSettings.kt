package com.overclocked.launcher.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.BuiltInSoundPack
import com.overclocked.launcher.data.CallSound
import com.overclocked.launcher.data.ColorSlot
import com.overclocked.launcher.data.GamesViewMode
import com.overclocked.launcher.data.GlyphOverride
import com.overclocked.launcher.data.RiftCustomizationStore
import com.overclocked.launcher.data.SoundVolumes
import com.overclocked.launcher.data.TransitionStyle
import com.overclocked.launcher.data.UiSounds
import com.overclocked.launcher.ui.components.ColorWheelPicker
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.focusOutline
import kotlinx.coroutines.launch

@Composable
fun CustomizationFold(entryId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by RiftCustomizationStore.state.collectAsState()
    val callSoundRevision by CallSound.revision.collectAsState()
    val callVolume by SoundVolumes.callFlow(context).collectAsState(initial = SoundVolumes.DEFAULT)
    val menuMoveVolume by SoundVolumes.menuMoveFlow(context).collectAsState(initial = SoundVolumes.DEFAULT)
    val focusMoveVolume by SoundVolumes.focusMoveFlow(context).collectAsState(initial = SoundVolumes.DEFAULT)
    val accent = LocalAccentColor.current
    androidx.compose.runtime.LaunchedEffect(Unit) {
        RiftCustomizationStore.init(context)
        CallSound.init(context)
    }

    val iconImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val pack = RiftCustomizationStore.importIconPack(context, uri)
            Toast.makeText(
                context,
                if (pack != null) "Imported ${pack.name}" else "Could not import that icon pack",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
    val soundImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val pack = RiftCustomizationStore.importSoundPack(context, uri)
            Toast.makeText(
                context,
                if (pack != null) "Imported ${pack.name}" else "Could not import that sound pack",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
    var pendingSoundRole by remember { mutableStateOf<String?>(null) }
    val soundFileImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val role = pendingSoundRole
        pendingSoundRole = null
        if (uri == null || role == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = RiftCustomizationStore.importSoundFile(context, uri, role)
            Toast.makeText(context, if (ok) "Saved $role sound" else "Could not import that sound", Toast.LENGTH_SHORT).show()
        }
    }
    val callSoundImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = CallSound.importIncoming(context, uri)
            Toast.makeText(
                context,
                if (ok) "Saved call sound" else "Could not import that call sound",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
    var pendingTitleFont by remember { mutableStateOf(true) }
    val fontImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = RiftCustomizationStore.importFont(context, uri, pendingTitleFont)
            Toast.makeText(context, if (ok) "Font applied" else "Use a TTF or OTF file", Toast.LENGTH_SHORT).show()
        }
    }

    Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (entryId) {
            "custom_icon_pack" -> {
                Text("Rift icons stay the default. A pack matches files to short system names such as PS2, GBA, and WII U. Missing icons fall back to Rift.", style = hostedSettingsSkin().bodyStyle(12f, 500, hostedSettingsSkin().textMuted()))
                ChoiceLine("Rift icons", state.iconPackId == RiftCustomizationStore.RIFT_ICONS) {
                    scope.launch { RiftCustomizationStore.setIconPack(context, RiftCustomizationStore.RIFT_ICONS) }
                }
                RiftCustomizationStore.importedIconPacks(context).forEach { pack ->
                    ChoiceLine(pack.name, state.iconPackId == pack.id) {
                        scope.launch { RiftCustomizationStore.setIconPack(context, pack.id) }
                    }
                }
                ActionLine("Import icon pack") {
                    iconImport.launch(arrayOf("application/zip", "image/*", "*/*"))
                }
                Text("Accepts PNG, WebP, JPG, SVG, and GIF. Import a zip named with those short system names, or a single image.", style = sans(11.5f, 500, hostedSettingsSkin().textMuted()))
            }
            "custom_icon_community" -> {
                Text("These packs live on the author's own page. Open the link, download the pack there, then import it. Rift does not host or download those files.", style = sans(12f, 500, hostedSettingsSkin().textMuted()))
                RiftCustomizationStore.communityIconSources.forEach { source ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(source.name, style = sans(13.5f, 700, hostedSettingsSkin().textPrimary()))
                        Text("${source.license}. ${source.note}", style = sans(11.5f, 500, hostedSettingsSkin().textMuted()))
                        Text(
                            source.url,
                            style = sans(12f, 700, accent),
                            modifier = Modifier.focusOutline().clickable {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(source.url)))
                                }
                            }.padding(vertical = 4.dp),
                        )
                    }
                }
            }
            "custom_sound_pack" -> {
                Text("Rift is the default pack. Analog stick and D-pad play the focus move sound. RB and LB play the menu move sound. Toast sound stays on Overlays and panels. Off keeps silent navigation.", style = sans(12f, 500, hostedSettingsSkin().textMuted()))
                ChoiceLine("Off", state.soundPackId == BuiltInSoundPack.OFF.id) {
                    scope.launch { RiftCustomizationStore.setSoundPack(context, BuiltInSoundPack.OFF.id) }
                }
                ChoiceLine("Follow theme", state.soundPackId == RiftCustomizationStore.FOLLOW_THEME_SOUND) {
                    scope.launch { RiftCustomizationStore.setSoundPack(context, RiftCustomizationStore.FOLLOW_THEME_SOUND) }
                }
                BuiltInSoundPack.entries.filter { it != BuiltInSoundPack.OFF }.forEach { pack ->
                    ChoiceLine(pack.label, state.soundPackId == pack.id) {
                        scope.launch {
                            RiftCustomizationStore.setSoundPack(context, pack.id)
                            UiSounds.playSelect()
                        }
                    }
                }
                RiftCustomizationStore.importedSoundPacks(context).forEach { pack ->
                    ChoiceLine(pack.name, state.soundPackId == pack.id) {
                        scope.launch { RiftCustomizationStore.setSoundPack(context, pack.id) }
                    }
                }
                Text("Focus move sound volume", style = sans(13f, 700, hostedSettingsSkin().textPrimary()))
                Text("Analog stick and D-pad. This slider does not change menu move or the Discord call tone.", style = sans(11.5f, 500, hostedSettingsSkin().textMuted()))
                SettingsSlider(focusMoveVolume, 0f, 1f, 0.05f, width = 170.dp) { v ->
                    scope.launch { SoundVolumes.setFocusMove(context, v) }
                }
                Text("Menu move sound volume", style = sans(13f, 700, hostedSettingsSkin().textPrimary()))
                Text("RB and LB. This slider does not change focus move or the Discord call tone.", style = sans(11.5f, 500, hostedSettingsSkin().textMuted()))
                SettingsSlider(menuMoveVolume, 0f, 1f, 0.05f, width = 170.dp) { v ->
                    scope.launch { SoundVolumes.setMenuMove(context, v) }
                }
                ActionLine("Import sound pack zip") {
                    soundImport.launch(arrayOf("application/zip", "audio/*", "*/*"))
                }
                ActionLine("Upload focus sound") {
                    pendingSoundRole = "focus"
                    soundFileImport.launch(arrayOf("audio/*", "*/*"))
                }
                ActionLine("Upload menu sound") {
                    pendingSoundRole = "menu"
                    soundFileImport.launch(arrayOf("audio/*", "*/*"))
                }
                ActionLine("Upload select sound") {
                    pendingSoundRole = "select"
                    soundFileImport.launch(arrayOf("audio/*", "*/*"))
                }
                ActionLine("Upload launch sound") {
                    pendingSoundRole = "launch"
                    soundFileImport.launch(arrayOf("audio/*", "*/*"))
                }
                ActionLine("Preview focus, menu, select, launch") {
                    UiSounds.playFocus(); UiSounds.playMenuMove(); UiSounds.playSelect(); UiSounds.playLaunch()
                }
                Text("Accepts OGG, WAV, MP3, M4A, and FLAC. A zip can use focus, menu, select, and launch file names.", style = sans(11.5f, 500, hostedSettingsSkin().textMuted()))
            }
            "custom_call_sound" -> {
                val imported = remember(callSoundRevision) { CallSound.importedFile(context) }
                Text("Plays when a Discord call is incoming. The Rift Discord call sound is the default. Import your own file to replace it.", style = sans(12f, 500, hostedSettingsSkin().textMuted()))
                Text(
                    if (imported != null) "Current: ${imported.name}" else "Current: Rift Discord call",
                    style = sans(13f, 700, hostedSettingsSkin().textPrimary()),
                )
                Text("Discord call tone volume", style = sans(13f, 700, hostedSettingsSkin().textPrimary()))
                Text("This slider changes only the incoming call sound.", style = sans(11.5f, 500, hostedSettingsSkin().textMuted()))
                SettingsSlider(callVolume, 0f, 1f, 0.05f, width = 170.dp) { v ->
                    scope.launch { SoundVolumes.setCall(context, v) }
                }
                ActionLine("Import call sound") {
                    callSoundImport.launch(arrayOf("audio/*", "*/*"))
                }
                ActionLine("Preview call sound") {
                    CallSound.preview(context)
                }
                if (imported != null) {
                    ActionLine("Use Rift Discord call") {
                        CallSound.clearImported(context)
                    }
                }
                Text("Accepts OGG, WAV, MP3, M4A, and FLAC. The sound stops when the call is answered, declined, cancelled, or ends.", style = sans(11.5f, 500, hostedSettingsSkin().textMuted()))
            }
            "custom_fonts" -> {
                Text("Font system C stays the default: Space Grotesk titles and Plus Jakarta Sans body. Uploaded fonts apply on their own, without changing the theme.", style = sans(12f, 500, hostedSettingsSkin().textMuted()))
                Text("Titles: ${state.titleFontPath?.substringAfterLast('/') ?: "Font system C"}", style = sans(13f, 700, hostedSettingsSkin().textPrimary()))
                ActionLine("Upload title font") {
                    pendingTitleFont = true
                    fontImport.launch(arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/x-font-otf", "*/*"))
                }
                ActionLine("Use Font system C titles") {
                    scope.launch { RiftCustomizationStore.clearFont(context, title = true) }
                }
                Text("Body: ${state.bodyFontPath?.substringAfterLast('/') ?: "Font system C"}", style = sans(13f, 700, hostedSettingsSkin().textPrimary()))
                ActionLine("Upload body font") {
                    pendingTitleFont = false
                    fontImport.launch(arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/x-font-otf", "*/*"))
                }
                ActionLine("Use Font system C body") {
                    scope.launch { RiftCustomizationStore.clearFont(context, title = false) }
                }
                Text("Accepts TTF and OTF.", style = sans(11.5f, 500, hostedSettingsSkin().textMuted()))
            }
            "custom_colors" -> {
                Text("Each color is independent of the theme. Accent color and focus outline stay on You and theme.", style = sans(12f, 500, hostedSettingsSkin().textMuted()))
                ColorSlotEditor("Background", ColorSlot.BACKGROUND, state.backgroundArgb, 0xFF121116.toInt())
                ColorSlotEditor("Tiles", ColorSlot.TILES, state.tileArgb, 0xFF1C1B21.toInt())
                ColorSlotEditor("Text", ColorSlot.TEXT, state.textArgb, 0xFFF2F0F5.toInt())
                ColorSlotEditor("Focus", ColorSlot.FOCUS, state.focusArgb, 0xFFE05C5C.toInt())
            }
            "custom_glyphs" -> {
                Text("Follow theme keeps the pack's glyph style. Xbox, Nintendo, and PlayStation prompts stay on System.", style = sans(12f, 500, hostedSettingsSkin().textMuted()))
                GlyphOverride.entries.forEach { option ->
                    ChoiceLine(option.label, state.glyphOverride == option) {
                        scope.launch { RiftCustomizationStore.setGlyphOverride(context, option) }
                    }
                }
            }
            "custom_library_view" -> {
                Text("Grid keeps today's Games console view. List shows every game in a row. Carousel uses Cover Flow.", style = sans(12f, 500, hostedSettingsSkin().textMuted()))
            }
            "custom_animation" -> {
                Text("Rift default keeps today's motion. Reduce effects still wins and turns motion off.", style = sans(12f, 500, hostedSettingsSkin().textMuted()))
                TransitionStyle.entries.forEach { option ->
                    ChoiceLine(option.label, state.transition == option) {
                        scope.launch { RiftCustomizationStore.setTransition(context, option) }
                    }
                }
                Text("Speed ${(state.animSpeed * 100).toInt()}%", style = sans(12.5f, 700, hostedSettingsSkin().textPrimary()))
                SettingsSlider(state.animSpeed, 0.25f, 2.5f, 0.25f) { speed ->
                    scope.launch { RiftCustomizationStore.setAnimSpeed(context, speed) }
                }
            }
        }
    }
}

@Composable
fun LibraryViewChoices(
    mode: GamesViewMode,
    onMode: (GamesViewMode) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Grid keeps today's Games console view. List shows every game in a row. Carousel uses Cover Flow.", style = sans(12f, 500, hostedSettingsSkin().textMuted()))
        ChoiceLine("Grid", mode == GamesViewMode.GRID) { onMode(GamesViewMode.GRID) }
        ChoiceLine("List", mode == GamesViewMode.LIST) { onMode(GamesViewMode.LIST) }
        ChoiceLine("Carousel", mode == GamesViewMode.COVER_FLOW) { onMode(GamesViewMode.COVER_FLOW) }
    }
}

@Composable
private fun ColorSlotEditor(label: String, slot: ColorSlot, stored: Int?, fallback: Int) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        ChoiceLine("$label: ${stored?.let { "#%06X".format(it and 0xFFFFFF) } ?: "Rift default"}", open) { open = !open }
        if (open) {
            ColorWheelPicker(
                argb = stored ?: fallback,
                onColorChanged = { argb -> scope.launch { RiftCustomizationStore.setColor(context, slot, argb) } },
                onReset = { scope.launch { RiftCustomizationStore.setColor(context, slot, null) } },
            )
        }
    }
}

@Composable
private fun ChoiceLine(label: String, selected: Boolean, onClick: () -> Unit) {
    val accent = LocalAccentColor.current
    Row(
        Modifier
            .fillMaxWidth()
            .focusOutline()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = hostedSettingsSkin().bodyStyle(13f, 700, if (selected) accent else hostedSettingsSkin().textPrimary()))
        if (selected) Text("On", style = sans(12f, 700, accent))
    }
}

@Composable
private fun ActionLine(label: String, onClick: () -> Unit) {
    val accent = LocalAccentColor.current
    Text(
        label,
        style = hostedSettingsSkin().bodyStyle(13f, 700, accent),
        modifier = Modifier.fillMaxWidth().focusOutline().clickable(onClick = onClick).padding(vertical = 6.dp),
    )
}
