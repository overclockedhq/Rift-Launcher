package com.overclocked.launcher.ui.screens

import android.media.AudioManager
import android.media.ToneGenerator
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.BuiltInThemes
import com.overclocked.launcher.data.COMMUNITY_THEMES_ENABLED
import com.overclocked.launcher.data.RiftThemePack
import com.overclocked.launcher.data.RiftThemeSlots
import com.overclocked.launcher.data.RiftThemeStore
import com.overclocked.launcher.data.ThemeBackgroundEffect
import com.overclocked.launcher.data.ThemeBladeStyle
import com.overclocked.launcher.data.ThemeColorway
import com.overclocked.launcher.data.ThemeCornerStyle
import com.overclocked.launcher.data.ThemeFocusCursor
import com.overclocked.launcher.data.ThemeFontPack
import com.overclocked.launcher.data.ThemeGlyphStyle
import com.overclocked.launcher.data.ThemeLayoutPreset
import com.overclocked.launcher.data.ThemeNavStyle
import com.overclocked.launcher.data.ThemeSoundPack
import com.overclocked.launcher.ui.components.ThemedBladeSample
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.readableOn

private enum class ThemesPane { BROWSE, BUILDER, COMMUNITY }

@Composable
fun ThemesSettingsPage() {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val active by RiftThemeStore.active.collectAsState()
    val remixes by RiftThemeStore.remixes.collectAsState()
    val layoutModes by com.overclocked.launcher.data.ThemeLayoutStore.modes.collectAsState()
    val scope = rememberCoroutineScope()
    androidx.compose.runtime.LaunchedEffect(Unit) { com.overclocked.launcher.data.ThemeLayoutStore.init(context) }
    var pane by remember { mutableStateOf(ThemesPane.BROWSE) }
    var focused by remember { mutableStateOf(active) }
    var builderBase by remember { mutableStateOf(active) }
    var testBlade by remember { mutableStateOf(false) }
    val preview = focused

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val pack = RiftThemeStore.importPack(context, uri)
        Toast.makeText(context, if (pack != null) "Imported ${pack.name}" else "Could not import that theme pack", Toast.LENGTH_SHORT).show()
        if (pack != null) focused = pack
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val ok = RiftThemeStore.exportPack(context, RiftThemeStore.active.value, uri)
        Toast.makeText(context, if (ok) "Exported theme pack" else "Could not export theme pack", Toast.LENGTH_SHORT).show()
    }

    when (pane) {
        ThemesPane.BUILDER -> ThemeBuilderPane(
            base = builderBase,
            onBack = { pane = ThemesPane.BROWSE },
            onSaved = { saved ->
                scope.launch { com.overclocked.launcher.data.ThemeLayoutStore.switchTo(context, saved) }
                focused = saved
                pane = ThemesPane.BROWSE
            },
        )
        ThemesPane.COMMUNITY -> CommunityThemesPane(onBack = { pane = ThemesPane.BROWSE })
        ThemesPane.BROWSE -> {
            val redesign = hostedSettingsSkin() == HostedSettingsSkin.None
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (redesign) LocalSettingsMetrics.current.px(40f) else 16.dp)) {
                Column(Modifier.weight(1.35f), verticalArrangement = Arrangement.spacedBy(if (redesign) LocalSettingsMetrics.current.px(12f) else 12.dp)) {
                    val skin = hostedSettingsSkin()
                    if (!redesign) {
                    Text(if (skin == HostedSettingsSkin.Cyber) "tty1 · themes" else "Themes", style = skin.titleStyle(19f))
                    Text("Pick a look for all of Rift, remix your own, or bring in a .rifttheme pack.", style = skin.bodyStyle(12f, 600, skin.textMuted()))
                    } else {
                        SettingsRedesignHeader(settingsPageTitle(SettingsPage.THEMES), settingsPageSubtitle(SettingsPage.THEMES))
                    }

                    if (!redesign) CurrentThemeCard(active)

                    if (redesign) {
                        SettingsGroupHead("Built-in themes")
                        Text("Widget-only keeps your Rift Glass layout. Cyberpunk and Y2K Aero can also turn on a full layout.", style = settingsBody(15f, 500, SettingsMuted), modifier = Modifier.padding(top = LocalSettingsMetrics.current.px(8f)))
                    } else {
                    Text("BUILT-IN THEMES", style = mono(10.5f, 800, accent), modifier = Modifier.padding(top = 6.dp))
                    Text("Widget-only keeps your Rift Glass layout. Cyberpunk and Y2K Aero can also turn on a full layout.", style = sans(12f, 500, hostedSettingsSkin().textMuted()))
                    }
                    if (redesign) {
                        Row(
                            Modifier.fillMaxWidth().padding(top = LocalSettingsMetrics.current.px(18f)),
                            horizontalArrangement = Arrangement.spacedBy(LocalSettingsMetrics.current.px(30f)),
                        ) {
                            LayoutModeRow(
                                themeId = "cyber",
                                title = "Cyberpunk layout",
                                widgetLabel = "Option A: widget-only",
                                fullLabel = "Option B: cyberdeck",
                                mode = layoutModes["cyber"] ?: com.overclocked.launcher.data.ThemeLayoutMode.WIDGET_ONLY,
                                onMode = { mode -> scope.launch { com.overclocked.launcher.data.ThemeLayoutStore.applyLayoutMode(context, "cyber", mode) } },
                                modifier = Modifier.weight(1f),
                            )
                            LayoutModeRow(
                                themeId = "aero",
                                title = "Y2K Aero layout",
                                widgetLabel = "Widget-only",
                                fullLabel = "Cross media bar",
                                mode = layoutModes["aero"] ?: com.overclocked.launcher.data.ThemeLayoutMode.WIDGET_ONLY,
                                onMode = { mode -> scope.launch { com.overclocked.launcher.data.ThemeLayoutStore.applyLayoutMode(context, "aero", mode) } },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    } else {
                    LayoutModeRow(
                        themeId = "cyber",
                        title = "Cyberpunk layout",
                        widgetLabel = "Option A: widget-only",
                        fullLabel = "Option B: cyberdeck",
                        mode = layoutModes["cyber"] ?: com.overclocked.launcher.data.ThemeLayoutMode.WIDGET_ONLY,
                        onMode = { mode -> scope.launch { com.overclocked.launcher.data.ThemeLayoutStore.applyLayoutMode(context, "cyber", mode) } },
                    )
                    LayoutModeRow(
                        themeId = "aero",
                        title = "Y2K Aero layout",
                        widgetLabel = "Widget-only",
                        fullLabel = "Cross media bar",
                        mode = layoutModes["aero"] ?: com.overclocked.launcher.data.ThemeLayoutMode.WIDGET_ONLY,
                        onMode = { mode -> scope.launch { com.overclocked.launcher.data.ThemeLayoutStore.applyLayoutMode(context, "aero", mode) } },
                    )
                    }
                    Y2kExpandedCategoriesRow()
                    BuiltInThemes.all.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (redesign) LocalSettingsMetrics.current.px(20f) else 10.dp)) {
                            row.forEach { pack ->
                                ThemePreviewCard(
                                    pack = pack,
                                    active = pack.id == active.id,
                                    modifier = Modifier.weight(1f),
                                    onFocus = { focused = pack },
                                    onApply = {
                                        scope.launch { com.overclocked.launcher.data.ThemeLayoutStore.switchTo(context, pack) }
                                        focused = pack
                                    },
                                )
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }

                    if (redesign) SettingsGroupHead("My themes")
                    else Text("MY THEMES", style = mono(10.5f, 800, accent), modifier = Modifier.padding(top = 6.dp))
                    if (remixes.isNotEmpty()) {
                        remixes.chunked(3).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (redesign) LocalSettingsMetrics.current.px(20f) else 10.dp)) {
                                row.forEach { pack ->
                                    ThemePreviewCard(
                                        pack = pack,
                                        active = pack.id == active.id,
                                        modifier = Modifier.weight(1f),
                                        onFocus = { focused = pack },
                                        onApply = {
                                            scope.launch { com.overclocked.launcher.data.ThemeLayoutStore.switchTo(context, pack) }
                                            focused = pack
                                        },
                                    )
                                }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                    if (redesign) {
                        ThemeOpenRow("New remix", "Build a remix from the current theme", "Create") {
                            builderBase = active
                            pane = ThemesPane.BUILDER
                        }
                        ThemeOpenRow("Theme library", "Built-in themes, remixes, import and export", "Import") {
                            importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                        }
                    } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        remixes.take(2).forEach { pack ->
                            ThemePreviewCard(
                                pack = pack,
                                active = pack.id == active.id,
                                modifier = Modifier.weight(1f),
                                onFocus = { focused = pack },
                                onApply = {
                                    scope.launch { com.overclocked.launcher.data.ThemeLayoutStore.switchTo(context, pack) }
                                    focused = pack
                                },
                            )
                        }
                        NewRemixCard(
                            modifier = Modifier.weight(1f),
                            onClick = {
                                builderBase = active
                                pane = ThemesPane.BUILDER
                            },
                        )
                    }
                    remixes.drop(2).chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { pack ->
                                ThemePreviewCard(
                                    pack = pack,
                                    active = pack.id == active.id,
                                    modifier = Modifier.weight(1f),
                                    onFocus = { focused = pack },
                                    onApply = {
                                        scope.launch { com.overclocked.launcher.data.ThemeLayoutStore.switchTo(context, pack) }
                                        focused = pack
                                    },
                                )
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    }

                    if (redesign) SettingsGroupHead("Create and share")
                    else Text("CREATE AND SHARE", style = mono(10.5f, 800, accent), modifier = Modifier.padding(top = 6.dp))
                    if (redesign) {
                        ThemeOpenRow("Create / Remix", "Open the theme builder", "Create") {
                            builderBase = active
                            pane = ThemesPane.BUILDER
                        }
                        ThemeOpenRow("Import .rifttheme", "Install a pack from storage", "Import") {
                            importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                        }
                        ThemeOpenRow("Export theme", "Save the current theme as a pack", "Export") {
                            exportLauncher.launch("${active.name.replace(" ", "-")}.rifttheme")
                        }
                        ThemeOpenRow("Community themes", "Browse themes shared by the community. Locked until this is turned on.", "Coming soon") {
                            pane = ThemesPane.COMMUNITY
                        }
                    } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ShareAction("Create / Remix", "Open the theme builder", Modifier.weight(1f)) {
                            builderBase = active
                            pane = ThemesPane.BUILDER
                        }
                        ShareAction("Import .rifttheme", "Install a pack from storage", Modifier.weight(1f)) {
                            importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                        }
                        ShareAction("Export theme", "Save the current theme as a pack", Modifier.weight(1f)) {
                            exportLauncher.launch("${active.name.replace(" ", "-")}.rifttheme")
                        }
                    }
                    CommunityPlaceholderCard(onOpen = { pane = ThemesPane.COMMUNITY })
                    }

                    if (redesign) SettingsGroupHead("Testing")
                    else Text("TESTING", style = mono(10.5f, 800, accent), modifier = Modifier.padding(top = 6.dp))
                    if (redesign) {
                        ThemeOpenRow("Test Blade notification", "Shows a sample Blade in the selected theme style", "Test") { testBlade = true }
                    } else {
                    ShareAction(
                        "Test Blade notification",
                        "Shows a sample Blade in the selected theme style",
                        Modifier.fillMaxWidth(),
                    ) { testBlade = true }
                    }
                    if (testBlade) {
                        ThemedBladeSample(pack = preview, modifier = Modifier.padding(top = 4.dp))
                        Text("Test only. This sample uses the focused theme's Blade style.", style = sans(12f, 500, hostedSettingsSkin().textMuted()))
                    }
                }
                if (redesign) {
                    SettingsRedesignPreview(
                        page = SettingsPage.THEMES,
                        userName = "",
                        accentName = "",
                        uiScalePercent = 100,
                        tileOpacity = 1f,
                        solidTiles = false,
                        downloadPreview = null,
                        themeName = preview.name,
                        accounts = emptyList(),
                        radioNote = "",
                        bottomClearance = 0.dp,
                    )
                } else LivePreviewPane(preview, accent, Modifier.weight(0.85f))
            }
        }
    }
}

@Composable
private fun CurrentThemeCard(pack: RiftThemePack) {
    val accent = LocalAccentColor.current
    Row(
        Modifier.fillMaxWidth()
            .background(hostedSettingsSkin().cardColor(), hostedSettingsSkin().cardShape())
            .border(1.dp, hostedSettingsSkin().cardBorder(), hostedSettingsSkin().cardShape())
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiniThemeArt(pack, Modifier.size(width = 92.dp, height = 58.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("CURRENT THEME", style = mono(10f, 700, hostedSettingsSkin().textMuted()))
            Text(pack.name, style = hostedSettingsSkin().titleStyle(18f))
            Text(
                if (pack.builtIn) "${pack.subtitle} · Active accent follows your Coral or chosen color" else pack.subtitle,
                style = hostedSettingsSkin().bodyStyle(12.5f, 500, hostedSettingsSkin().textMuted()),
            )
        }
        Box(Modifier.background(accent.copy(alpha = 0.16f), RoundedCornerShape(999.dp)).padding(horizontal = 10.dp, vertical = 5.dp)) {
            Text("ACTIVE", style = mono(10f, 800, accent))
        }
    }
}

@Composable
private fun ThemePreviewCard(
    pack: RiftThemePack,
    active: Boolean,
    modifier: Modifier,
    onFocus: () -> Unit,
    onApply: () -> Unit,
) {
    val accent = LocalAccentColor.current
    val redesign = hostedSettingsSkin() == HostedSettingsSkin.None
    val m = LocalSettingsMetrics.current
    Column(
        modifier
            .clip(RoundedCornerShape(if (redesign) m.px(20f) else 14.dp))
            .then(if (redesign) Modifier else Modifier.background(hostedSettingsSkin().cardColor(), hostedSettingsSkin().cardShape()))
            .then(if (redesign) Modifier else Modifier.border(if (active) 2.dp else 1.dp, if (active) accent else Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp)))
            .onFocusChanged { if (it.isFocused) onFocus() }
            .focusOutline(if (redesign) m.px(20f) else 14.dp)
            .clickable(onClick = onApply)
            .padding(if (redesign) 0.dp else 8.dp),
    ) {
        if (redesign) {
            Box(
                Modifier.fillMaxWidth().height(m.px(96f)).clip(RoundedCornerShape(m.px(20f))).background(Color(pack.bg)),
            ) {
                Row(
                    Modifier.align(Alignment.BottomStart).padding(start = m.px(16f), bottom = m.px(14f)),
                    horizontalArrangement = Arrangement.spacedBy(m.px(8f)),
                ) {
                    Box(Modifier.size(width = m.px(34f), height = m.px(22f)).clip(RoundedCornerShape(m.px(6f))).background(Color(pack.accent2)))
                    Box(Modifier.size(width = m.px(34f), height = m.px(22f)).clip(RoundedCornerShape(m.px(6f))).background(Color.White.copy(alpha = 0.22f)))
                    Box(Modifier.size(width = m.px(34f), height = m.px(22f)).clip(RoundedCornerShape(m.px(6f))).background(Color.White.copy(alpha = 0.22f)))
                }
            }
        } else {
            MiniThemeArt(pack, Modifier.fillMaxWidth().height(72.dp))
        }
        Spacer(Modifier.height(if (redesign) m.px(12f) else 8.dp))
        Row(
            Modifier.then(if (redesign) Modifier.padding(horizontal = m.px(16f)) else Modifier),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(pack.name, style = if (redesign) settingsTitle(19f, 600) else sans(13f, 800, hostedSettingsSkin().textPrimary()), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(pack.subtitle, style = if (redesign) settingsBody(14f, 500, SettingsMuted) else sans(11.5f, 500, hostedSettingsSkin().textMuted()), maxLines = 1)
            }
            if (active) Text("ACTIVE", style = if (redesign) settingsMono(11f, 700, accent) else mono(9f, 800, accent))
        }
        if (!redesign) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 6.dp)) {
                listOf(pack.bg, pack.surface, pack.accent2, 0xFFE05C5C).forEach { c ->
                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color(c)))
                }
            }
        } else if (active) {
            Box(Modifier.padding(start = m.px(16f), end = m.px(16f), top = m.px(8f)).fillMaxWidth().height(m.px(3f)).clip(RoundedCornerShape(m.px(3f))).background(accent))
        } else {
            Spacer(Modifier.height(m.px(11f)))
        }
    }
}

@Composable
private fun NewRemixCard(modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .height(148.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
            .focusOutline(14.dp)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("+", style = sans(28f, 700, hostedSettingsSkin().textPrimary()))
        Text("New remix", style = sans(13f, 700, hostedSettingsSkin().textMuted()))
    }
}

@Composable
private fun ShareAction(title: String, subtitle: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(hostedSettingsSkin().cardColor(), hostedSettingsSkin().cardShape())
            .border(1.dp, hostedSettingsSkin().cardBorder(), hostedSettingsSkin().cardShape())
            .focusOutline(14.dp)
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Text(title, style = sans(13.5f, 800, hostedSettingsSkin().textPrimary()))
        Text(subtitle, style = sans(12f, 500, hostedSettingsSkin().textMuted()))
    }
}

@Composable
private fun CommunityPlaceholderCard(onOpen: () -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .alpha(0.72f)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
            .focusOutline(14.dp)
            .clickable(onClick = onOpen)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Community themes", style = sans(14f, 800, hostedSettingsSkin().textPrimary()), modifier = Modifier.weight(1f))
            Text("COMING SOON", style = mono(10f, 800, hostedSettingsSkin().textMuted()))
        }
        Text("Browse themes shared by the community. Locked until this is turned on.", style = sans(12.5f, 500, hostedSettingsSkin().textMuted()))
    }
}

@Composable
private fun LivePreviewPane(pack: RiftThemePack, accent: Color, modifier: Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(hostedSettingsSkin().cardColor(), hostedSettingsSkin().cardShape())
            .border(1.dp, hostedSettingsSkin().cardBorder(), hostedSettingsSkin().cardShape())
            .padding(12.dp),
    ) {
        Text("LIVE PREVIEW", style = mono(10.5f, 800, accent))
        Spacer(Modifier.height(8.dp))
        MiniThemeArt(pack, Modifier.fillMaxWidth().height(150.dp), blade = true)
        Spacer(Modifier.height(10.dp))
        Text(pack.name, style = sans(16f, 800, hostedSettingsSkin().textPrimary()))
        Text(pack.subtitle, style = sans(12.5f, 500, hostedSettingsSkin().textMuted()))
        Spacer(Modifier.height(8.dp))
        PreviewFact(
            "Layout preset",
            if (com.overclocked.launcher.data.ThemeLayoutStore.layoutMode(pack) == com.overclocked.launcher.data.ThemeLayoutMode.FULL)
                pack.slots.layout.label
            else "Widget-only, Glass grid",
        )
        PreviewFact("Navigation", pack.slots.nav.label)
        PreviewFact("Focus cursor", pack.slots.focus.label)
        PreviewFact("Button glyphs", pack.slots.glyphs.label)
        PreviewFact("Blade style", pack.slots.blade.label)
        PreviewFact("UI sound pack", pack.slots.sound.label)
        Spacer(Modifier.height(8.dp))
        Text("Move focus to a theme to preview it here. Press A to apply.", style = sans(12f, 500, hostedSettingsSkin().textMuted()))
    }
}

@Composable
private fun PreviewFact(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, style = sans(12f, 500, hostedSettingsSkin().textMuted()), modifier = Modifier.weight(1f))
        Text(value, style = sans(12f, 700, hostedSettingsSkin().textPrimary()), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun MiniThemeArt(pack: RiftThemePack, modifier: Modifier, blade: Boolean = false) {
    val accent = LocalAccentColor.current
    Box(
        modifier.clip(RoundedCornerShape(10.dp)).background(Color(pack.bg)).border(1.dp, Color(pack.line), RoundedCornerShape(10.dp)),
    ) {
        Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(3) { i ->
                Box(
                    Modifier.weight(1f).height(if (blade) 78.dp else 42.dp)
                        .background(
                            Brush.linearGradient(listOf(Color(pack.surfaceHi), Color(pack.surface))),
                            RoundedCornerShape(pack.radiusDp.dp),
                        )
                        .border(if (i == 0) 2.dp else 1.dp, if (i == 0) accent else Color(pack.line), RoundedCornerShape(pack.radiusDp.dp)),
                )
            }
        }
        if (blade) {
            Box(Modifier.align(Alignment.BottomCenter).padding(8.dp).fillMaxWidth()) {
                ThemedBladeSample(pack, kicker = "ACHIEVEMENT UNLOCKED", title = "The Only Thing I Know For Real", body = pack.slots.blade.label)
            }
        }
    }
}

@Composable
private fun ThemeBuilderPane(base: RiftThemePack, onBack: () -> Unit, onSaved: (RiftThemePack) -> Unit) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    var slots by remember { mutableStateOf(base.slots) }
    var selected by remember { mutableStateOf(0) }
    val draft = RiftThemeStore.remixFrom(base, slots)
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) RiftThemeStore.exportPack(context, draft, uri)
    }
    val rows = listOf(
        "Layout preset" to ThemeLayoutPreset.entries.map { it.label },
        "Navigation style" to ThemeNavStyle.entries.map { it.label },
        "Colors and accent" to ThemeColorway.entries.map { it.label },
        "Typography and font" to ThemeFontPack.entries.map { it.label },
        "Corners and borders" to ThemeCornerStyle.entries.map { it.label },
        "Focus cursor" to ThemeFocusCursor.entries.map { it.label },
        "Button glyphs" to ThemeGlyphStyle.entries.map { it.label },
        "Blade notification style" to ThemeBladeStyle.entries.map { it.label },
        "Background effect" to ThemeBackgroundEffect.entries.map { it.label },
        "UI sound pack" to ThemeSoundPack.entries.map { it.label },
    )
    fun cycle(step: Int) {
        slots = when (selected) {
            0 -> slots.copy(layout = cycleEnum(ThemeLayoutPreset.entries, slots.layout, step))
            1 -> slots.copy(nav = cycleEnum(ThemeNavStyle.entries, slots.nav, step))
            2 -> slots.copy(colors = cycleEnum(ThemeColorway.entries, slots.colors, step))
            3 -> slots.copy(font = cycleEnum(ThemeFontPack.entries, slots.font, step))
            4 -> slots.copy(corners = cycleEnum(ThemeCornerStyle.entries, slots.corners, step))
            5 -> slots.copy(focus = cycleEnum(ThemeFocusCursor.entries, slots.focus, step))
            6 -> slots.copy(glyphs = cycleEnum(ThemeGlyphStyle.entries, slots.glyphs, step))
            7 -> slots.copy(blade = cycleEnum(ThemeBladeStyle.entries, slots.blade, step))
            8 -> slots.copy(background = cycleEnum(ThemeBackgroundEffect.entries, slots.background, step))
            else -> slots.copy(sound = cycleEnum(ThemeSoundPack.entries, slots.sound, step))
        }
    }
    fun currentLabel(): String = when (selected) {
        0 -> slots.layout.label
        1 -> slots.nav.label
        2 -> slots.colors.label
        3 -> slots.font.label
        4 -> slots.corners.label
        5 -> slots.focus.label
        6 -> slots.glyphs.label
        7 -> slots.blade.label
        8 -> slots.background.label
        else -> slots.sound.label
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1.3f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Themes › Theme builder", style = sans(12f, 600, hostedSettingsSkin().textMuted()))
            Text("Remix: ${base.name}", style = sans(20f, 800, hostedSettingsSkin().textPrimary()))
            Text("Based on ${base.name} · unsaved changes", style = sans(12.5f, 500, hostedSettingsSkin().textMuted()))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BuilderBtn("Save", accent) { onSaved(RiftThemeStore.saveRemix(context, draft.copy(name = base.name + " Remix"), asNew = false)) }
                BuilderBtn("Save as new", hostedSettingsSkin().cardColor()) { onSaved(RiftThemeStore.saveRemix(context, draft.copy(name = base.name + " Remix"), asNew = true)) }
                BuilderBtn("Export", hostedSettingsSkin().cardColor()) { exportLauncher.launch("${draft.name.replace(" ", "-")}.rifttheme") }
                BuilderBtn("Back", hostedSettingsSkin().cardColor(), onBack)
            }
            Text("THEME SLOTS", style = mono(10.5f, 800, accent))
            Text("LEFT / RIGHT TO CHANGE", style = mono(10f, 700, hostedSettingsSkin().textMuted()))
            rows.forEachIndexed { index, (label, _) ->
                val on = selected == index
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (on) accent.copy(alpha = 0.16f) else hostedSettingsSkin().cardColor(), hostedSettingsSkin().cardShape())
                        .border(if (on) 1.5.dp else 1.dp, if (on) accent else Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                        .onFocusChanged { if (it.isFocused) selected = index }
                        .focusOutline(12.dp)
                        .clickable { selected = index }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, style = sans(13.5f, 700, hostedSettingsSkin().textPrimary()), modifier = Modifier.weight(1f))
                    Text("<", style = sans(16f, 800, accent), modifier = Modifier.clickable { selected = index; cycle(-1) }.padding(horizontal = 8.dp))
                    Text(
                        when (index) {
                            0 -> slots.layout.label
                            1 -> slots.nav.label
                            2 -> slots.colors.label
                            3 -> slots.font.label
                            4 -> slots.corners.label
                            5 -> slots.focus.label
                            6 -> slots.glyphs.label
                            7 -> slots.blade.label
                            8 -> slots.background.label
                            else -> slots.sound.label
                        },
                        style = sans(12.5f, 600, hostedSettingsSkin().textMuted()),
                    )
                    Text(">", style = sans(16f, 800, accent), modifier = Modifier.clickable { selected = index; cycle(1) }.padding(horizontal = 8.dp))
                }
            }
            BuilderBtn("Preview sound", hostedSettingsSkin().cardColor()) {
                runCatching {
                    val tone = when (slots.sound) {
                        ThemeSoundPack.GLASS_TAP -> ToneGenerator.TONE_PROP_BEEP
                        ThemeSoundPack.CYBER_TICK -> ToneGenerator.TONE_CDMA_PIP
                        ThemeSoundPack.CHIPTUNE -> ToneGenerator.TONE_DTMF_1
                        ThemeSoundPack.GLOSS_CHIME -> ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD
                        ThemeSoundPack.DETENT -> ToneGenerator.TONE_PROP_ACK
                        ThemeSoundPack.PAPER_SNAP -> ToneGenerator.TONE_PROP_NACK
                    }
                    ToneGenerator(AudioManager.STREAM_MUSIC, 70).startTone(tone, 140)
                }
            }
        }
        LivePreviewPane(draft, accent, Modifier.weight(0.8f))
    }
}

@Composable
private fun BuilderBtn(label: String, fill: Color, onClick: () -> Unit) {
    val accent = LocalAccentColor.current
    Box(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (fill == accent) accent else hostedSettingsSkin().elevated(), hostedSettingsSkin().controlShape())
            .focusOutline(10.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(label, style = sans(13f, 800, if (fill == accent) accent.readableOn() else hostedSettingsSkin().textPrimary()))
    }
}

@Composable
private fun CommunityThemesPane(onBack: () -> Unit) {
    val accent = LocalAccentColor.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Themes › Community themes", style = sans(12f, 600, hostedSettingsSkin().textMuted()))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Community themes", style = sans(20f, 800, hostedSettingsSkin().textPrimary()), modifier = Modifier.weight(1f))
            Text("COMING SOON", style = mono(11f, 800, accent))
        }
        Text(
            if (COMMUNITY_THEMES_ENABLED) "Community browsing is on."
            else "Preview of the community browser once it is turned on. Not available yet.",
            style = sans(13f, 500, hostedSettingsSkin().textMuted()),
        )
        Box(
            Modifier.fillMaxWidth()
                .background(hostedSettingsSkin().cardColor(), hostedSettingsSkin().cardShape())
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                .padding(12.dp),
        ) { Text("Search community themes", style = sans(13f, 500, hostedSettingsSkin().textMuted())) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Featured", "Newest", "Popular").forEach { label ->
                Box(Modifier.background(if (label == "Featured") accent else hostedSettingsSkin().cardColor(), hostedSettingsSkin().controlShape()).padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Text(label, style = sans(12.5f, 700, if (label == "Featured") accent.readableOn() else hostedSettingsSkin().textMuted()))
                }
            }
        }
        listOf("Neon Alley", "Bubble Tide", "Arcade Night", "Paper Cut", "Olive Drab", "Violet Wire").chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { name ->
                    Column(
                        Modifier.weight(1f).alpha(0.7f)
                            .background(hostedSettingsSkin().cardColor(), hostedSettingsSkin().cardShape())
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                            .padding(10.dp),
                    ) {
                        Box(Modifier.fillMaxWidth().height(64.dp).background(hostedSettingsSkin().elevated(), hostedSettingsSkin().cardShape()))
                        Text(name, style = sans(13f, 800, hostedSettingsSkin().textPrimary()), modifier = Modifier.padding(top = 8.dp))
                        Text("Install", style = sans(12f, 600, hostedSettingsSkin().textMuted()))
                    }
                }
            }
        }
        BuilderBtn("Back", hostedSettingsSkin().cardColor(), onBack)
    }
}

@Composable
private fun LayoutModeRow(
    themeId: String,
    title: String,
    widgetLabel: String,
    fullLabel: String,
    mode: com.overclocked.launcher.data.ThemeLayoutMode,
    onMode: (com.overclocked.launcher.data.ThemeLayoutMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccentColor.current
    val redesign = hostedSettingsSkin() == HostedSettingsSkin.None
    if (redesign) {
        Column(modifier.fillMaxWidth()) {
            Text(title, style = settingsTitle(20f, 600))
            SettingsOpenSegmented(
                options = listOf(widgetLabel, fullLabel),
                selected = if (mode == com.overclocked.launcher.data.ThemeLayoutMode.FULL) fullLabel else widgetLabel,
                onSelect = { label ->
                    onMode(if (label == fullLabel) com.overclocked.launcher.data.ThemeLayoutMode.FULL else com.overclocked.launcher.data.ThemeLayoutMode.WIDGET_ONLY)
                },
            )
        }
        return
    }
    Column(
        modifier.fillMaxWidth()
            .background(hostedSettingsSkin().cardColor(), hostedSettingsSkin().cardShape())
            .border(1.dp, hostedSettingsSkin().cardBorder(), hostedSettingsSkin().cardShape())
            .padding(12.dp),
    ) {
        Text(title, style = sans(13.5f, 800, hostedSettingsSkin().textPrimary()))
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LayoutChip(widgetLabel, mode == com.overclocked.launcher.data.ThemeLayoutMode.WIDGET_ONLY, accent) {
                onMode(com.overclocked.launcher.data.ThemeLayoutMode.WIDGET_ONLY)
            }
            LayoutChip(fullLabel, mode == com.overclocked.launcher.data.ThemeLayoutMode.FULL, accent) {
                onMode(com.overclocked.launcher.data.ThemeLayoutMode.FULL)
            }
        }
    }
}

@Composable
private fun Y2kExpandedCategoriesRow() {
    val context = LocalContext.current
    val skin = hostedSettingsSkin()
    val prefs = remember { context.getSharedPreferences(Y2K_PREFS, android.content.Context.MODE_PRIVATE) }
    var expanded by remember { mutableStateOf(prefs.getBoolean(Y2K_EXPANDED_CATEGORIES, true)) }
    fun setExpanded(next: Boolean) {
        expanded = next
        prefs.edit().putBoolean(Y2K_EXPANDED_CATEGORIES, next).apply()
    }
    if (skin == HostedSettingsSkin.None) {
        val m = LocalSettingsMetrics.current
        Row(
            Modifier.fillMaxWidth()
                .focusOutline()
                .clickable { setExpanded(!expanded) }
                .padding(horizontal = m.px(14f), vertical = m.px(16f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Expanded categories", style = settingsTitle(21f, 600))
                Text("Shows category names on the Y2K cross media bar. On by default.", style = settingsBody(15f, 500, SettingsMuted), modifier = Modifier.padding(top = m.px(5f)))
            }
            SettingsToggle(expanded, ::setExpanded)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(SettingsLine))
        return
    }
    val shape = skin.cardShape()
    Row(
        Modifier.fillMaxWidth()
            .clip(shape)
            .background(skin.cardColor(), shape)
            .border(1.dp, skin.cardBorder(), shape)
            .focusOutline()
            .clickable { setExpanded(!expanded) }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Expanded categories", style = skin.bodyStyle(13.5f, 800, skin.textPrimary()))
            Text("Shows category names on the Y2K cross media bar. On by default.", style = skin.bodyStyle(12f, 500, skin.textMuted()))
        }
        Text(if (expanded) "On" else "Off", style = skin.bodyStyle(12.5f, 800, LocalAccentColor.current))
    }
}

@Composable
private fun ThemeOpenRow(title: String, subtitle: String, action: String, onClick: () -> Unit) {
    val m = LocalSettingsMetrics.current
    val accent = LocalAccentColor.current
    Row(
        Modifier.fillMaxWidth()
            .focusOutline()
            .clickable(onClick = onClick)
            .padding(horizontal = m.px(14f), vertical = m.px(16f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = settingsTitle(21f, 600))
            Text(subtitle, style = settingsBody(15f, 500, SettingsMuted), modifier = Modifier.padding(top = m.px(5f)))
        }
        Text(action, style = settingsBody(17f, 600, accent))
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(SettingsLine))
}

@Composable
private fun LayoutChip(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) accent else hostedSettingsSkin().elevated(), hostedSettingsSkin().controlShape())
            .focusOutline(999.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(label, style = sans(12f, 800, if (selected) accent.readableOn() else hostedSettingsSkin().textPrimary()))
    }
}

private fun <T> cycleEnum(values: List<T>, current: T, step: Int): T {
    val i = values.indexOf(current).coerceAtLeast(0)
    return values[(i + step + values.size) % values.size]
}
