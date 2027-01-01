package com.overclocked.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.overclocked.launcher.controlcenter.CcIcons
import com.overclocked.launcher.data.ArtworkFit
import com.overclocked.launcher.data.ArtworkFitMode
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import com.overclocked.launcher.ui.theme.readableOn
import kotlinx.coroutines.delay

private val PanelEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val PanelBg = Color(0xFF121116)
private val PanelText = Color(0xFFF2F1F5)
private val PanelMuted = Color(0xFF8F8D99)
private val PanelLine = Color.White.copy(alpha = 0.08f)

private data class PanelAction(
    val id: String,
    val title: String,
    val desc: String,
    val icon: ImageVector,
    val value: String? = null,
    val danger: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * Sally console-view game Options. 1920 canvas, scaled with [canvasPx].
 * Play is the only filled action. The panel is opaque and traps focus.
 */
@Composable
fun ConsoleGameOptionsPanel(
    game: GameEntry,
    emulatorLabel: String,
    boxArt: ImageBitmap?,
    heroArt: ImageBitmap?,
    artworkFit: ArtworkFit,
    playtime: PlaytimeEntry?,
    onPlay: () -> Unit,
    onDetails: (() -> Unit)?,
    onPin: () -> Unit,
    onHide: () -> Unit,
    onReportCompat: (() -> Unit)?,
    onRemovePc: (() -> Unit)?,
    onChangeEmulator: () -> Unit,
    onEmulatorInfo: () -> Unit,
    onOpenFile: (() -> Unit)?,
    onChangeArtwork: (() -> Unit)?,
    onScrapeArtwork: (() -> Unit)?,
    onBrowseArtwork: (() -> Unit)?,
    onArtworkFit: (() -> Unit)?,
    onSaveFit: (ArtworkFit) -> Unit,
    onDismiss: () -> Unit,
    previewSettled: Boolean = false,
    previewFocus: String = "play",
) {
    val inspection = LocalInspectionMode.current
    val settled = previewSettled || inspection
    val body: @Composable () -> Unit = {
        ConsoleGameOptionsBody(
            game, emulatorLabel, boxArt, heroArt, artworkFit, playtime,
            onPlay, onDetails, onPin, onHide, onReportCompat, onRemovePc,
            onChangeEmulator, onEmulatorInfo, onOpenFile, onChangeArtwork,
            onScrapeArtwork, onBrowseArtwork, onArtworkFit, onSaveFit, onDismiss,
            settled, previewFocus,
        )
    }
    if (settled) body()
    else Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false, dismissOnClickOutside = false),
    ) { body() }
}

@Composable
private fun ConsoleGameOptionsBody(
    game: GameEntry,
    emulatorLabel: String,
    boxArt: ImageBitmap?,
    heroArt: ImageBitmap?,
    artworkFit: ArtworkFit,
    playtime: PlaytimeEntry?,
    onPlay: () -> Unit,
    onDetails: (() -> Unit)?,
    onPin: () -> Unit,
    onHide: () -> Unit,
    onReportCompat: (() -> Unit)?,
    onRemovePc: (() -> Unit)?,
    onChangeEmulator: () -> Unit,
    onEmulatorInfo: () -> Unit,
    onOpenFile: (() -> Unit)?,
    onChangeArtwork: (() -> Unit)?,
    onScrapeArtwork: (() -> Unit)?,
    onBrowseArtwork: (() -> Unit)?,
    onArtworkFit: (() -> Unit)?,
    onSaveFit: (ArtworkFit) -> Unit,
    onDismiss: () -> Unit,
    settled: Boolean,
    previewFocus: String,
) {
    val accent = LocalAccentColor.current
    val reduce = LocalReduceEffects.current || settled
    val pc = game.system == com.overclocked.launcher.data.GameSystem.PC
    val changeLabel = if (pc) "Change front-end" else "Change emulator"
    var focusId by remember { mutableStateOf(previewFocus) }
    var previewMode by remember { mutableStateOf<ArtworkFitMode?>(null) }
    var savedNote by remember { mutableStateOf<String?>(null) }
    val enter = remember { Animatable(if (settled || reduce) 1f else 0f) }
    val coverEnter = remember { Animatable(if (settled || reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!settled && !reduce) {
            enter.animateTo(1f, tween(380, easing = PanelEase))
        }
    }
    LaunchedEffect(Unit) {
        if (!settled && !reduce) {
            delay(100)
            coverEnter.animateTo(1f, tween(520, easing = PanelEase))
        }
    }
    LaunchedEffect(savedNote) {
        if (savedNote != null) {
            delay(1800)
            savedNote = null
        }
    }

    val left = buildList {
        if (onDetails != null) add(PanelAction("details", "Details", "About, milestones and more", CcIcons.Info, onClick = onDetails))
        add(PanelAction("pin", "Pin", "Add this game to Home", CcIcons.Plus, onClick = onPin))
        add(PanelAction("hide", "Hide", "Hide this game from the library", CcIcons.EyeOff, onClick = onHide))
        if (onReportCompat != null) add(PanelAction("report", "Report how it ran", "Open a compatibility report", CcIcons.Flag, onClick = onReportCompat))
        if (onRemovePc != null) add(PanelAction("remove", "Remove from Steam / PC", "Remove this manual PC game", CcIcons.Flag, danger = true, onClick = onRemovePc))
    }
    val right = buildList {
        add(PanelAction("emulator", changeLabel, "Choose an emulator for this game", CcIcons.Play, value = emulatorLabel, onClick = onChangeEmulator))
        add(PanelAction("emu-info", "Emulator info", "Open Android app info for the emulator", CcIcons.Info, onClick = onEmulatorInfo))
        if (onOpenFile != null) add(PanelAction("file", "Open file location", "Open the game file in another app", CcIcons.Info, onClick = onOpenFile))
        if (onChangeArtwork != null) add(PanelAction("change-art", "Change artwork", "Choose an image from your device", CcIcons.ImageIcon, onClick = onChangeArtwork))
        if (onScrapeArtwork != null) add(PanelAction("scrape", "Scrape artwork", "Download artwork automatically", CcIcons.Refresh, onClick = onScrapeArtwork))
        if (onBrowseArtwork != null) add(PanelAction("browse", "Browse artwork", "Pick an image from SteamGridDB", CcIcons.ImageIcon, onClick = onBrowseArtwork))
        if (onArtworkFit != null) add(PanelAction("zoom", "Zoom and reset", "Open the artwork fit editor", CcIcons.Refresh, value = "${(artworkFit.zoom * 100).toInt()}%", onClick = onArtworkFit))
    }
    val order = listOf("play") + left.map { it.id } + right.map { it.id } +
        if (onArtworkFit != null) listOf("fill", "fit") else emptyList()

    fun move(delta: Int) {
        val ids = if (focusId in left.map { it.id } || focusId == "play") listOf("play") + left.map { it.id }
        else right.map { it.id } + if (onArtworkFit != null) listOf("fill", "fit", "zoom") else emptyList()
        val i = ids.indexOf(focusId).coerceAtLeast(0)
        focusId = ids[(i + delta).coerceIn(0, ids.lastIndex)]
    }
    fun cross() {
        val leftIds = listOf("play") + left.map { it.id }
        focusId = if (focusId in leftIds) right.firstOrNull()?.id ?: focusId else "play"
    }

    val art = boxArt ?: heroArt
    val fitPreview = previewMode != null || focusId == "fill" || focusId == "fit"
    val shownMode = previewMode ?: artworkFit.mode
    val lastPlayed = playtime?.lastPlayedEpochMs?.takeIf { it > 0L }?.let { agoLabel(it) } ?: "Never played"
    val played = formatPlaytime(playtime?.totalMinutes ?: 0)
    val caption = when (focusId) {
        "change-art" -> "Choose an image from your device"
        "scrape" -> "Download artwork automatically"
        "browse" -> "Pick an image from SteamGridDB"
        "fill", "fit" -> if (shownMode == ArtworkFitMode.FIT) "Fit" else "Fill"
        else -> "Box art"
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xB308070B))
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.DirectionDown -> { move(1); true }
                    Key.DirectionUp -> { move(-1); true }
                    Key.DirectionRight -> {
                        if (focusId == "fill") focusId = "fit" else if (focusId != "fit") cross()
                        true
                    }
                    Key.DirectionLeft -> {
                        if (focusId == "fit") focusId = "fill" else cross()
                        true
                    }
                    Key.ButtonL2, Key.ButtonR2 -> {
                        focusId = when (focusId) {
                            "play", "details", "pin", "hide", "report", "remove" ->
                                if (e.key == Key.ButtonR2) "emulator" else "change-art"
                            "emulator", "emu-info", "file" ->
                                if (e.key == Key.ButtonR2) "change-art" else "details"
                            else -> if (e.key == Key.ButtonR2) "details" else "emulator"
                        }
                        true
                    }
                    Key.ButtonA, Key.Enter, Key.DirectionCenter -> {
                        when (focusId) {
                            "play" -> onPlay()
                            "fill" -> {
                                onSaveFit(artworkFit.copy(mode = ArtworkFitMode.FILL))
                                previewMode = null
                                savedNote = "Fill saved"
                            }
                            "fit" -> {
                                onSaveFit(artworkFit.copy(mode = ArtworkFitMode.FIT))
                                previewMode = null
                                savedNote = "Fit saved"
                            }
                            else -> (left + right).firstOrNull { it.id == focusId }?.onClick?.invoke()
                        }
                        true
                    }
                    Key.ButtonB, Key.Escape, Key.Back -> {
                        if (previewMode != null && previewMode != artworkFit.mode) previewMode = null
                        else onDismiss()
                        true
                    }
                    else -> false
                }
            }
            .clickable(onClick = onDismiss),
    ) {
        Row(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .width(canvasPx(680f))
                    .fillMaxHeight()
                    .background(PanelBg)
                    .graphicsLayer { alpha = enter.value },
            ) {
                if (art != null) {
                    Image(art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = 0.45f)
                }
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(listOf(Color(0x8C121116), Color(0x1F121116), Color(0xF5121116))),
                    ),
                )
                Row(
                    Modifier.fillMaxWidth().padding(start = canvasPx(48f), end = canvasPx(48f), top = canvasPx(44f)),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(game.system.label.uppercase(), style = kitMono(13f), color = PanelMuted)
                    Text(emulatorLabel.uppercase(), style = kitMono(13f), color = PanelMuted)
                }
                val coverW = if (fitPreview) 548f else 456f
                val coverH = if (fitPreview) 600f else 738f
                val coverX = if (fitPreview) 66f else 112f
                val coverY = if (fitPreview) 170f else 100f
                Box(
                    Modifier
                        .offset(canvasPx(coverX), canvasPx(coverY))
                        .size(canvasPx(coverW), canvasPx(coverH))
                        .graphicsLayer {
                            val t = coverEnter.value
                            alpha = t
                            translationX = (1f - t) * 90f
                            translationY = (1f - t) * 24f
                            rotationZ = (1f - t) * 3.5f
                            scaleX = 0.94f + 0.06f * t
                            scaleY = 0.94f + 0.06f * t
                        }
                        .clip(RoundedCornerShape(canvasPx(8f)))
                        .background(Color(0xFF17151E))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(canvasPx(8f))),
                ) {
                    if (art != null && fitPreview) {
                        ArtworkImage(
                            bitmap = art,
                            fit = ArtworkFit(shownMode, artworkFit.zoom),
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else if (art != null) {
                        Image(art, game.title, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    } else {
                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(CcIcons.ImageIcon, null, tint = accent, modifier = Modifier.size(canvasPx(76f)))
                            Text(game.title, style = kitTitle(28f), color = PanelMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Text(
                    caption,
                    style = kitSans(17f, 400, Color(0xFFC5C3CD)),
                    modifier = Modifier.align(Alignment.TopCenter).offset(y = canvasPx(884f)),
                )
                Row(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(start = canvasPx(48f), end = canvasPx(48f), bottom = canvasPx(40f))
                        .drawBehind { drawLine(Color.White.copy(alpha = 0.12f), Offset.Zero, Offset(size.width, 0f)) }
                        .padding(top = canvasPx(23f)),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("LAST PLAYED", style = kitMono(13f), color = PanelMuted)
                        Text(lastPlayed, style = kitTitle(29f, 600, accent))
                    }
                    Column(Modifier.weight(1f).padding(start = canvasPx(30f))) {
                        Text("PLAYTIME", style = kitMono(13f), color = PanelMuted)
                        Text(played, style = kitTitle(29f, 600, accent))
                    }
                }
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(PanelBg)
                    .graphicsLayer { translationX = (1f - enter.value) * 80f }
                    .clickable(enabled = false) {},
            ) {
                Row(
                    Modifier.fillMaxWidth().height(canvasPx(150f)).padding(horizontal = canvasPx(52f)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(game.title, style = kitTitle(if (game.title.length > 22) 38f else 56f, 600, PanelText), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("${game.system.label} · $emulatorLabel", style = kitSans(21f, 400, PanelMuted))
                    }
                    Text("GAME OPTIONS", style = kitMono(13f), color = PanelMuted)
                    Spacer(Modifier.width(canvasPx(28f)))
                    Text("×", style = kitSans(26f, 400, PanelMuted), modifier = Modifier.clickable(onClick = onDismiss).padding(canvasPx(8f)))
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(canvasPx(64f))
                        .padding(horizontal = canvasPx(52f))
                        .drawBehind {
                            drawLine(PanelLine, Offset(0f, 0f), Offset(size.width, 0f))
                            drawLine(PanelLine, Offset(0f, size.height), Offset(size.width, size.height))
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(canvasPx(38f)),
                ) {
                    val section = when (focusId) {
                        "emulator", "emu-info", "file" -> "Emulator"
                        "change-art", "scrape", "browse", "fill", "fit", "zoom" -> "Artwork"
                        else -> "Game"
                    }
                    listOf("Game", if (pc) "Front-end" else "Emulator", "Artwork").forEach { tab ->
                        val on = tab == section || (tab == "Front-end" && section == "Emulator") || (tab == "Emulator" && section == "Emulator")
                        Column {
                            Text(tab, style = kitTitle(21f, 500, if (on) PanelText else PanelMuted))
                            Box(Modifier.padding(top = canvasPx(8f)).height(canvasPx(3f)).width(if (on) canvasPx(36f) else 0.dp).background(accent))
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text("LT / RT   SWITCH SECTION", style = kitMono(12f), color = PanelMuted)
                }
                Row(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(start = canvasPx(52f), end = canvasPx(52f), top = canvasPx(28f)),
                ) {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        PlayButton(emulatorLabel, focusId == "play", onPlay)
                        Spacer(Modifier.height(canvasPx(28f)))
                        Text("GAME", style = kitMono(13f), color = PanelMuted)
                        left.forEach { action ->
                            PanelRow(action, focusId == action.id, tall = onRemovePc == null) { focusId = action.id; action.onClick() }
                        }
                    }
                    Box(Modifier.width(canvasPx(64f)).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Box(Modifier.width(1.dp).fillMaxHeight(0.92f).background(PanelLine))
                    }
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        Text(if (pc) "FRONT-END" else "EMULATOR", style = kitMono(13f), color = PanelMuted)
                        right.filter { it.id in setOf("emulator", "emu-info", "file") }.forEach { action ->
                            PanelRow(action, focusId == action.id, tall = false) { focusId = action.id; action.onClick() }
                        }
                        if (onChangeArtwork != null || onScrapeArtwork != null || onBrowseArtwork != null || onArtworkFit != null) {
                            Spacer(Modifier.height(canvasPx(18f)))
                            Text("ARTWORK", style = kitMono(13f), color = PanelMuted)
                            right.filter { it.id != "zoom" && it.id !in setOf("emulator", "emu-info", "file") }.forEach { action ->
                                PanelRow(action, focusId == action.id, tall = false) { focusId = action.id; action.onClick() }
                            }
                            if (onArtworkFit != null) {
                                FitRow(
                                    saved = artworkFit.mode,
                                    focusId = focusId,
                                    onFocus = {
                                        focusId = it
                                        previewMode = if (it == "fit") ArtworkFitMode.FIT else ArtworkFitMode.FILL
                                    },
                                    onPick = { mode ->
                                        onSaveFit(artworkFit.copy(mode = mode))
                                        previewMode = null
                                        savedNote = if (mode == ArtworkFitMode.FIT) "Fit saved" else "Fill saved"
                                    },
                                )
                                right.firstOrNull { it.id == "zoom" }?.let { action ->
                                    PanelRow(action, focusId == action.id, tall = false) { focusId = action.id; action.onClick() }
                                }
                            }
                        }
                    }
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(canvasPx(80f))
                        .padding(horizontal = canvasPx(52f))
                        .drawBehind { drawLine(PanelLine, Offset.Zero, Offset(size.width, 0f)) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(canvasPx(30f)),
                ) {
                    PanelHint("A", "Play")
                    PanelHint("B", "Close")
                    PanelHint("D-pad", "Navigate")
                    Spacer(Modifier.weight(1f))
                    if (savedNote != null) Text(savedNote ?: "", style = kitMono(12f), color = accent)
                }
            }
        }
    }
}

@Composable
private fun PlayButton(emulator: String, focused: Boolean, onClick: () -> Unit) {
    val accent = LocalAccentColor.current
    val requester = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { requester.requestFocus() } }
    Row(
        Modifier
            .fillMaxWidth()
            .height(canvasPx(76f))
            .clip(RoundedCornerShape(canvasPx(6f)))
            .background(accent)
            .then(if (focused) Modifier.border(2.dp, PanelText, RoundedCornerShape(canvasPx(6f))) else Modifier)
            .focusRequester(requester)
            .onFocusChanged { }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = canvasPx(24f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(CcIcons.Play, null, tint = accent.readableOn(), modifier = Modifier.size(canvasPx(23f)))
        Spacer(Modifier.width(canvasPx(16f)))
        Text("Play", style = kitTitle(26f, 600, accent.readableOn()))
        Spacer(Modifier.weight(1f))
        Text(emulator.uppercase(), style = kitMono(16f), color = accent.readableOn().copy(alpha = 0.78f))
    }
}

@Composable
private fun PanelRow(action: PanelAction, focused: Boolean, tall: Boolean, onClick: () -> Unit) {
    val accent = LocalAccentColor.current
    Row(
        Modifier
            .fillMaxWidth()
            .height(canvasPx(if (tall) 128f else 76f))
            .background(
                if (focused) Brush.horizontalGradient(listOf(accent.copy(alpha = 0.18f), accent.copy(alpha = 0.03f)))
                else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)),
            )
            .drawBehind {
                if (focused) drawRect(accent, size = androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height))
                drawLine(PanelLine, Offset(0f, size.height), Offset(size.width, size.height))
            }
            .clickable(onClick = onClick)
            .padding(horizontal = canvasPx(18f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(action.icon, null, tint = accent, modifier = Modifier.size(canvasPx(25f)))
        Spacer(Modifier.width(canvasPx(16f)))
        Column(Modifier.weight(1f)) {
            Text(action.title, style = kitTitle(if (tall) 23f else 21f, 500, if (action.danger) accent else PanelText), maxLines = 1)
            Text(action.desc, style = kitSans(if (tall) 16f else 15f, 400, PanelMuted), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (action.value != null) Text(action.value, style = kitSans(18f, 500, accent), maxLines = 1)
        Text("›", style = kitSans(22f, 400, if (focused) PanelText else Color(0xFF696771)), modifier = Modifier.offset(x = if (focused) canvasPx(4f) else 0.dp))
    }
}

@Composable
private fun FitRow(
    saved: ArtworkFitMode,
    focusId: String,
    onFocus: (String) -> Unit,
    onPick: (ArtworkFitMode) -> Unit,
) {
    val accent = LocalAccentColor.current
    Row(
        Modifier.fillMaxWidth().height(canvasPx(84f)).padding(horizontal = canvasPx(18f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(CcIcons.ImageIcon, null, tint = accent, modifier = Modifier.size(canvasPx(25f)))
        Spacer(Modifier.width(canvasPx(16f)))
        Column(Modifier.weight(1f)) {
            Text("Artwork fit", style = kitTitle(21f, 500, PanelText))
            Text("Crops to fill the tile", style = kitSans(15f, 400, PanelMuted))
        }
        listOf("fill" to ArtworkFitMode.FILL, "fit" to ArtworkFitMode.FIT).forEach { (id, mode) ->
            val selected = saved == mode
            val focused = focusId == id
            Text(
                if (mode == ArtworkFitMode.FILL) "Fill" else "Fit",
                style = kitTitle(21f, 500, if (selected) accent else if (focused) PanelText else PanelMuted),
                maxLines = 1,
                modifier = Modifier
                    .clickable { onFocus(id); onPick(mode) }
                    .padding(horizontal = canvasPx(10f), vertical = canvasPx(8f))
                    .drawBehind {
                        if (selected) drawRect(accent, topLeft = Offset(0f, size.height - 3.dp.toPx()), size = androidx.compose.ui.geometry.Size(size.width, 3.dp.toPx()))
                        if (focused) drawRect(PanelText, size = androidx.compose.ui.geometry.Size(size.width, 2.dp.toPx()))
                    },
            )
        }
    }
}

@Composable
private fun PanelHint(key: String, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(canvasPx(10f))) {
        Text(key, style = kitMono(13f), color = if (key == "A") Color(0xFF75C99A) else if (key == "B") LocalAccentColor.current else PanelMuted)
        Text(label.uppercase(), style = kitMono(13f), color = PanelMuted)
    }
}

private fun agoLabel(epochMs: Long): String {
    val days = (System.currentTimeMillis() - epochMs) / 86_400_000L
    return when {
        days <= 0L -> "Today"
        days == 1L -> "Yesterday"
        else -> "$days days ago"
    }
}
