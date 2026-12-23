package com.overclocked.launcher.ui.components

import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.overclocked.launcher.BuildConfig
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.AppUpdate
import com.overclocked.launcher.data.LauncherRepository
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.clickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Full-screen "update available" prompt, variant B (summary + expand).
 * Download still pulls the GitHub APK in-launcher and opens the system
 * installer; Later (or B) snoozes for 24h. The launcher status bar and
 * dock stay with the host chrome and are not redrawn here.
 */
@Composable
fun UpdatePrompt(
    repository: LauncherRepository,
    tag: String,
    versionCode: Int?,
    onLater: () -> Unit,
    onInstallStarted: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = LocalAccentColor.current
    val accentHi = accent.lighten(0.18f)
    var notesBody by remember(tag) { mutableStateOf<String?>(null) }
    var publishedAt by remember(tag) { mutableStateOf<String?>(null) }
    var apkSize by remember(tag) { mutableStateOf(0L) }
    var expanded by remember(tag) { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf<Float?>(null) }
    var downloadReady by remember { mutableStateOf(false) }
    var errorKind by remember { mutableStateOf<AppUpdate.UpdateErrorKind?>(null) }
    val downloadFocus = remember { FocusRequester() }
    val notesScroll = rememberScrollState()
    var notesFocused by remember { mutableStateOf(false) }
    val notesStepPx = with(LocalDensity.current) { 140.dp.toPx() }

    LaunchedEffect(tag) {
        val prefs = repository.updatePrefs.first()
        publishedAt = prefs.cachedPublishedAt
        apkSize = prefs.cachedApkSize
        notesBody = prefs.cachedNotesBody
        if (notesBody.isNullOrBlank() || publishedAt.isNullOrBlank() || apkSize <= 0L) {
            AppUpdate.fetchReleaseNotesBody(context, repository)
            val refreshed = repository.updatePrefs.first()
            publishedAt = refreshed.cachedPublishedAt ?: publishedAt
            apkSize = if (refreshed.cachedApkSize > 0L) refreshed.cachedApkSize else apkSize
            notesBody = refreshed.cachedNotesBody ?: notesBody
        }
    }

    LaunchedEffect(Unit) {
        if (!runCatching { downloadFocus.requestFocus(); true }.getOrDefault(false)) {
            delay(120)
            runCatching { downloadFocus.requestFocus() }
        }
    }

    fun downloadAndInstall() {
        if (downloading) return
        downloading = true
        downloadProgress = 0f
        downloadReady = false
        errorKind = null
        scope.launch {
            var file: String? = withContext(Dispatchers.IO) {
                AppUpdate.cachedApkLocation(context, tag)
            }
            if (file == null) {
                when (val result = AppUpdate.downloadUpdateApk(context, repository) { downloaded, total ->
                    downloadProgress = if (total > 0) {
                        (downloaded.toFloat() / total).coerceIn(0f, 1f)
                    } else {
                        null
                    }
                }) {
                    is AppUpdate.DownloadResult.Ok -> file = result.location
                    is AppUpdate.DownloadResult.Failed -> errorKind = result.kind
                }
            } else {
                downloadProgress = 1f
            }
            if (file == null) {
                downloading = false
                downloadProgress = null
                if (errorKind == null) errorKind = AppUpdate.UpdateErrorKind.DownloadFailed
                return@launch
            }
            downloadReady = true
            downloadProgress = 1f
            when (AppUpdate.installLocation(context, file)) {
                AppUpdate.InstallResult.Started -> onInstallStarted()
                AppUpdate.InstallResult.NeedsUnknownSources -> {
                    downloading = false
                    downloadReady = false
                    downloadProgress = null
                    Toast.makeText(
                        context,
                        "Allow installing from Rift, then tap Download update again",
                        Toast.LENGTH_LONG
                    ).show()
                }
                AppUpdate.InstallResult.Failed -> {
                    downloading = false
                    downloadReady = false
                    downloadProgress = null
                    errorKind = AppUpdate.UpdateErrorKind.DownloadFailed
                }
            }
        }
    }

    val highlights = remember(notesBody) { UpdateNotes.highlights(notesBody) }
    val noteBlocks = remember(notesBody) { UpdateNotes.blocks(notesBody) }
    val latest = AppUpdate.displayTag(tag)
    val installed = BuildConfig.VERSION_NAME
    val subtitle = UpdateNotes.subtitle(publishedAt, apkSize)

    Dialog(
        onDismissRequest = onLater,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        BoxWithConstraints(
            Modifier.fillMaxSize()
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (e.key) {
                        Key.ButtonB, Key.Back, Key.Escape -> {
                            if (!downloading) onLater()
                            true
                        }
                        else -> false
                    }
                }
        ) {
            val cqw = maxWidth / 100f
            val density = LocalDensity.current
            fun cq(n: Float): Dp = cqw * n
            fun cqSp(n: Float): TextUnit = with(density) { cq(n).toSp() }

            Box(
                Modifier.fillMaxSize()
                    .background(Color(0xFF0D0B0E))
                    .background(
                        Brush.verticalGradient(
                            0f to Color(0x8C0A080A),
                            0.45f to Color(0xC70A080A),
                            1f to Color(0xEB080608),
                        )
                    )
                    .pointerInput(Unit) { detectTapGestures { } }
            )
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(start = cq(2.4f), end = cq(2.4f), top = cq(2f), bottom = cq(1.7f))
            ) {
                Text(
                    "UPDATE AVAILABLE",
                    style = mono(cqSp(1.08f).value, 700, accentHi, spacingEm = 0.22f)
                )
                Spacer(Modifier.height(cq(0.35f)))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Rift $latest",
                        style = riftTitle(cqSp(2.85f).value, 900, Color(0xFFF5F2F2), 1.05f)
                    )
                    Spacer(Modifier.width(cq(1.2f)))
                    Row(
                        Modifier
                            .border(1.dp, accent.copy(alpha = 0.34f), RoundedCornerShape(999.dp))
                            .background(accent.copy(alpha = 0.13f), RoundedCornerShape(999.dp))
                            .padding(horizontal = cq(1.15f), vertical = cq(0.5f)),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(installed, style = mono(cqSp(1.18f).value, 700, Color(0xFFFFD9D4)))
                        Text("  →  ", style = mono(cqSp(1.18f).value, 700, accentHi))
                        Text(latest, style = mono(cqSp(1.18f).value, 700, Color.White))
                    }
                }
                if (!expanded && subtitle != null) {
                    Text(
                        subtitle,
                        style = sans(cqSp(1.32f).value, 500, Color(0xFFB8B0B2)),
                        modifier = Modifier.padding(top = cq(0.45f))
                    )
                }

                if (highlights.isNotEmpty()) {
                    Spacer(Modifier.height(cq(1.4f)))
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(cq(1.6f)))
                            .background(Color(0xB8100E11))
                            .border(1.dp, accent.copy(alpha = 0.34f), RoundedCornerShape(cq(1.6f)))
                            .padding(
                                start = cq(1.9f),
                                end = cq(1.9f),
                                top = cq(1.5f),
                                bottom = if (expanded) cq(1f) else cq(0.7f)
                            )
                    ) {
                        Text(
                            "What's new",
                            style = riftTitle(cqSp(1.55f).value, 900, Color.White)
                        )
                        Spacer(Modifier.height(if (expanded) cq(0.3f) else cq(0.9f)))
                        if (expanded) {
                            highlights.chunked(2).forEach { pair ->
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(cq(2.2f))
                                ) {
                                    pair.forEach { item ->
                                        HighlightRow(
                                            item = item,
                                            accent = accent,
                                            accentHi = accentHi,
                                            iconBox = cq(2.7f),
                                            iconSize = cq(1.5f),
                                            font = cqSp(1.22f),
                                            compact = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        } else {
                            highlights.forEachIndexed { index, item ->
                                if (index > 0) {
                                    Box(
                                        Modifier.fillMaxWidth().height(1.dp)
                                            .background(Color.White.copy(alpha = 0.09f))
                                    )
                                }
                                HighlightRow(
                                    item = item,
                                    accent = accent,
                                    accentHi = accentHi,
                                    iconBox = cq(3.3f),
                                    iconSize = cq(1.8f),
                                    font = cqSp(1.32f),
                                    compact = false,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                } else if (!notesBody.isNullOrBlank()) {
                    Spacer(Modifier.height(cq(1.4f)))
                }

                if (noteBlocks.isNotEmpty()) {
                    Spacer(Modifier.height(cq(1.1f)))
                    ExpandRow(
                        expanded = expanded,
                        accent = accent,
                        heightHint = cq(1.15f),
                        font = cqSp(1.38f),
                        radius = cq(1.3f),
                        onToggle = { expanded = !expanded }
                    )
                }

                if (expanded && noteBlocks.isNotEmpty()) {
                    Spacer(Modifier.height(cq(1.1f)))
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        val atEnd = !notesScroll.canScrollForward
                        Column(
                            Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(cq(1.6f)))
                                .background(Color(0xB8100E11))
                                .border(
                                    1.dp,
                                    if (notesFocused) Color.White.copy(alpha = 0.85f)
                                    else accent.copy(alpha = 0.34f),
                                    RoundedCornerShape(cq(1.6f))
                                )
                                .onFocusChanged { notesFocused = it.isFocused }
                                .onPreviewKeyEvent { e ->
                                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                    when (e.key) {
                                        Key.DirectionDown -> {
                                            if (!notesScroll.canScrollForward) false
                                            else {
                                                scope.launch { notesScroll.scrollBy(notesStepPx) }
                                                true
                                            }
                                        }
                                        Key.DirectionUp -> {
                                            if (!notesScroll.canScrollBackward) false
                                            else {
                                                scope.launch { notesScroll.scrollBy(-notesStepPx) }
                                                true
                                            }
                                        }
                                        else -> false
                                    }
                                }
                                .focusable()
                                .verticalScroll(notesScroll)
                                .padding(start = cq(2.1f), end = cq(2.1f), top = cq(1.7f), bottom = cq(2.6f))
                        ) {
                            noteBlocks.forEachIndexed { index, block ->
                                NotesBlockView(block, accent, accentHi, ::cq, ::cqSp, first = index == 0)
                            }
                        }
                        if (!atEnd) {
                            Box(
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(cq(4.6f))
                                    .clip(RoundedCornerShape(bottomStart = cq(1.6f), bottomEnd = cq(1.6f)))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color(0xF00A080A))
                                        )
                                    )
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }

                errorKind?.let { kind ->
                    Spacer(Modifier.height(cq(0.8f)))
                    Text(
                        errorCopy(kind),
                        style = sans(cqSp(1.22f).value, 600, Color(0xFFB8B0B2))
                    )
                }

                Spacer(Modifier.height(cq(1.3f)))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(cq(1f))
                        ) {
                            PromptButton(
                                label = if (downloading) "Downloading…" else "Download update",
                                primary = true,
                                enabled = !downloading,
                                accent = accent,
                                icon = UpdateIcons.Download,
                                font = cqSp(1.42f),
                                minHeight = cq(3.9f),
                                padH = cq(2.3f),
                                padV = cq(1.05f),
                                iconSize = cq(1.6f),
                                modifier = Modifier.focusRequester(downloadFocus),
                                onClick = ::downloadAndInstall
                            )
                            PromptButton(
                                label = "Later",
                                primary = false,
                                enabled = !downloading,
                                accent = accent,
                                font = cqSp(1.42f),
                                minHeight = cq(3.9f),
                                padH = cq(2.3f),
                                padV = cq(1.05f),
                                iconSize = cq(1.6f),
                                onClick = onLater
                            )
                            PromptButton(
                                label = "View on GitHub",
                                primary = false,
                                enabled = true,
                                accent = accent,
                                icon = UpdateIcons.External,
                                iconAtEnd = true,
                                font = cqSp(1.42f),
                                minHeight = cq(3.9f),
                                padH = cq(2.3f),
                                padV = cq(1.05f),
                                iconSize = cq(1.6f),
                                onClick = { AppUpdate.openReleasePage(context, tag) }
                            )
                            if (downloading) {
                                DownloadBar(
                                    progress = downloadProgress,
                                    ready = downloadReady,
                                    accent = accent,
                                    accentHi = accentHi,
                                    trackWidth = cq(19f),
                                    trackHeight = cq(0.85f),
                                    font = cqSp(1.2f)
                                )
                            }
                        }
                        Spacer(Modifier.height(cq(0.7f)))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(cq(0.6f))
                        ) {
                            HintPad("A", ::cq, ::cqSp)
                            Text("select", style = sans(cqSp(1.12f).value, 500, Color(0xFF8D8589)))
                            HintPad("B", ::cq, ::cqSp)
                            Text("later", style = sans(cqSp(1.12f).value, 500, Color(0xFF8D8589)))
                            Text("notes scroll with", style = sans(cqSp(1.12f).value, 500, Color(0xFF8D8589)))
                            HintPad("R-stick", ::cq, ::cqSp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HighlightRow(
    item: UpdateNotes.Highlight,
    accent: Color,
    accentHi: Color,
    iconBox: Dp,
    iconSize: Dp,
    font: TextUnit,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.padding(vertical = if (compact) 0.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(iconBox)
                .clip(RoundedCornerShape(iconBox * 0.30f))
                .background(accent.copy(alpha = 0.16f))
                .border(1.dp, accent.copy(alpha = 0.34f), RoundedCornerShape(iconBox * 0.30f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = UpdateIcons.forHighlight(item.icon),
                contentDescription = null,
                tint = accentHi,
                modifier = Modifier.size(iconSize)
            )
        }
        Spacer(Modifier.width(if (compact) 10.dp else 14.dp))
        val text = buildAnnotatedString {
            withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Bold)) {
                append(item.title)
            }
            if (item.detail.isNotBlank()) {
                withStyle(SpanStyle(color = Color(0xFFE6E0E2), fontWeight = FontWeight.Medium)) {
                    append(" · ")
                    append(item.detail)
                }
            }
        }
        Text(
            text,
            style = sans(font.value, 500, Color(0xFFE6E0E2)),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ExpandRow(
    expanded: Boolean,
    accent: Color,
    heightHint: Dp,
    font: TextUnit,
    radius: Dp,
    onToggle: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(250),
        label = "notes-chevron"
    )
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(radius))
            .background(Color(0xC7141114))
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color.White else Color.White.copy(alpha = 0.20f),
                shape = RoundedCornerShape(radius)
            )
            .then(
                if (focused) Modifier.drawBehind {
                    drawRoundRect(
                        color = accent.copy(alpha = 0.75f),
                        topLeft = Offset(-6f, -6f),
                        size = Size(size.width + 12f, size.height + 12f),
                        cornerRadius = CornerRadius(radius.toPx() + 6f, radius.toPx() + 6f),
                        style = Stroke(width = 6f)
                    )
                } else Modifier
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onToggle)
            .padding(horizontal = 18.dp, vertical = heightHint),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            if (expanded) "Hide full release notes" else "Full release notes",
            style = sans(font.value, 700, Color(0xFFF5F2F2)),
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = UpdateIcons.Chevron,
            contentDescription = null,
            tint = Color(0xFFF5F2F2),
            modifier = Modifier.size(18.dp).rotate(rotation)
        )
    }
}

@Composable
private fun PromptButton(
    label: String,
    primary: Boolean,
    enabled: Boolean,
    accent: Color,
    font: TextUnit,
    minHeight: Dp,
    padH: Dp,
    padV: Dp,
    iconSize: Dp,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconAtEnd: Boolean = false,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier
            .height(minHeight)
            .clip(shape)
            .background(if (primary) accent else Color(0xC7141114), shape)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = when {
                    focused -> Color.White
                    primary -> accent
                    else -> Color.White.copy(alpha = 0.20f)
                },
                shape = shape
            )
            .then(
                if (focused) Modifier.drawBehind {
                    drawRoundRect(
                        color = accent.copy(alpha = 0.75f),
                        topLeft = Offset(-8f, -8f),
                        size = Size(size.width + 16f, size.height + 16f),
                        cornerRadius = CornerRadius(size.height, size.height),
                        style = Stroke(width = 8f)
                    )
                } else Modifier
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = padH, vertical = padV),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (icon != null && !iconAtEnd) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(iconSize))
        }
        Text(label, style = sans(font.value, 700, Color.White))
        if (icon != null && iconAtEnd) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(iconSize))
        }
    }
}

@Composable
private fun DownloadBar(
    progress: Float?,
    ready: Boolean,
    accent: Color,
    accentHi: Color,
    trackWidth: Dp,
    trackHeight: Dp,
    font: TextUnit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier
                .width(trackWidth)
                .height(trackHeight)
                .clip(RoundedCornerShape(99.dp))
                .background(Color.White.copy(alpha = 0.14f))
        ) {
            val fraction = (progress ?: 0.15f).coerceIn(0f, 1f)
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction)
                    .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.85f), accentHi)))
            )
        }
        Text(
            when {
                ready -> "Ready"
                progress != null -> "${(progress * 100).toInt()}%"
                else -> "…"
            },
            style = mono(font.value, 700, Color(0xFFFFD9D4))
        )
    }
}

@Composable
private fun HintPad(label: String, cq: (Float) -> Dp, cqSp: (Float) -> TextUnit) {
    Text(
        label,
        style = mono(cqSp(1.02f).value, 700, Color(0xFFDDD6D8)),
        modifier = Modifier
            .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(cq(0.5f)))
            .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(cq(0.5f)))
            .padding(horizontal = cq(0.55f), vertical = cq(0.08f))
    )
}

@Composable
private fun NotesBlockView(
    block: UpdateNotes.NotesBlock,
    accent: Color,
    accentHi: Color,
    cq: (Float) -> Dp,
    cqSp: (Float) -> TextUnit,
    first: Boolean = false,
) {
    when (block.kind) {
        UpdateNotes.NotesBlock.Kind.HEADING -> {
            if (!first) Spacer(Modifier.height(cq(1.5f)))
            Row(verticalAlignment = Alignment.Bottom) {
                if (block.tag != null) {
                    Text(
                        block.tag,
                        style = mono(cqSp(1.02f).value, 700, accentHi, spacingEm = 0.18f),
                        modifier = Modifier.padding(end = cq(0.8f), bottom = cq(0.15f))
                    )
                }
                Text(block.text, style = riftTitle(cqSp(1.62f).value, 900, Color.White))
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(top = cq(0.55f), bottom = cq(0.7f))
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.13f))
            )
        }
        UpdateNotes.NotesBlock.Kind.BULLET -> {
            Row(Modifier.padding(vertical = cq(0.28f))) {
                Text("•  ", style = sans(cqSp(1.32f).value, 700, accent))
                Text(
                    markdownAnnotated(block.text, Color(0xFFDDD6D8), Color.White, Color(0xFFFFD9D4)),
                    style = sans(cqSp(1.32f).value, 500, Color(0xFFDDD6D8), 1.35f)
                )
            }
        }
        UpdateNotes.NotesBlock.Kind.PARAGRAPH -> {
            Text(
                markdownAnnotated(block.text, Color(0xFFDDD6D8), Color.White, Color(0xFFFFD9D4)),
                style = sans(cqSp(1.32f).value, 500, Color(0xFFDDD6D8), 1.35f),
                modifier = Modifier.padding(vertical = cq(0.45f))
            )
        }
        UpdateNotes.NotesBlock.Kind.META -> {
            Text(
                UpdateNotes.stripMarkup(block.text),
                style = sans(cqSp(1.14f).value, 500, Color(0xFF8D8589)),
                modifier = Modifier.padding(vertical = cq(0.4f))
            )
        }
    }
}

private fun markdownAnnotated(
    raw: String,
    body: Color,
    bold: Color,
    code: Color,
): AnnotatedString {
    val text = UpdateNotes.sanitize(
        raw.replace(Regex("""\[([^\]]+)]\([^)]*\)"""), "$1")
            .replace(Regex("""!\[[^\]]*]\([^)]*\)"""), "")
    )
    return buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            when {
                text.startsWith("**", i) -> {
                    val end = text.indexOf("**", i + 2)
                    if (end < 0) {
                        withStyle(SpanStyle(color = body)) { append(text.substring(i)) }
                        break
                    }
                    withStyle(SpanStyle(color = bold, fontWeight = FontWeight.Bold)) {
                        append(text.substring(i + 2, end))
                    }
                    i = end + 2
                }
                text[i] == '`' -> {
                    val end = text.indexOf('`', i + 1)
                    if (end < 0) {
                        withStyle(SpanStyle(color = body)) { append(text.substring(i)) }
                        break
                    }
                    withStyle(SpanStyle(color = code, fontWeight = FontWeight.Medium)) {
                        append(text.substring(i + 1, end))
                    }
                    i = end + 1
                }
                else -> {
                    val nextBold = text.indexOf("**", i).let { if (it < 0) text.length else it }
                    val nextCode = text.indexOf('`', i).let { if (it < 0) text.length else it }
                    val next = minOf(nextBold, nextCode)
                    withStyle(SpanStyle(color = body)) { append(text.substring(i, next)) }
                    i = next
                }
            }
        }
    }
}

private fun errorCopy(kind: AppUpdate.UpdateErrorKind): String = when (kind) {
    is AppUpdate.UpdateErrorKind.RateLimited ->
        "GitHub's hourly limit is used up. Downloads resume at " +
            java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault())
                .format(java.util.Date(kind.resetAtMs)) + "."
    AppUpdate.UpdateErrorKind.Truncated ->
        "The download came down incomplete. Tap Download update to retry."
    AppUpdate.UpdateErrorKind.Offline ->
        "Couldn't reach GitHub. Check your connection and try again."
    else -> "Couldn't download the update. Try again in a bit."
}

private fun Color.lighten(amount: Float): Color = Color(
    red = red + (1f - red) * amount,
    green = green + (1f - green) * amount,
    blue = blue + (1f - blue) * amount,
    alpha = alpha,
)

private object UpdateIcons {
    private fun strokeIcon(name: String, vararg paths: String, width: Float = 2.1f): ImageVector {
        val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        paths.forEach {
            b.addPath(
                pathData = addPathNodes(it),
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return b.build()
    }

    val Bolt = strokeIcon("bolt", "M13 3 5 13.5h5L9.5 21 19 10h-5.5z")
    val Scroll = strokeIcon("scroll", "M12 4v16m0-16L7.5 8.5M12 4l4.5 4.5M12 20l-4.5-4.5M12 20l4.5-4.5")
    val Bars = strokeIcon("bars", "M4 19V10M9.3 19V5M14.6 19v-8M20 19V8")
    val Music = strokeIcon(
        "music",
        "M5 18V6.5",
        "M5 18a2.6 2.6 0 1 0 0-.01",
        "M19 15.5V4",
        "M19 15.5a2.6 2.6 0 1 0 0-.01",
        "M5 6.5 19 4v3.5L5 10",
    )
    val Spark = strokeIcon("spark", "M12 3v4M12 17v4M3 12h4M17 12h4M6.2 6.2l2.8 2.8M15 15l2.8 2.8M17.8 6.2 15 9M9 15l-2.8 2.8")
    val Wrench = strokeIcon("wrench", "M14.7 6.3a4 4 0 0 0-5.6 5.6L4 17l3 3 5.1-5.1a4 4 0 0 0 5.6-5.6L15 12l-3-3 2.7-2.7z")
    val Download = strokeIcon("download", "M12 3v12m0 0 5-5m-5 5-5-5M4 21h16", width = 2.4f)
    val External = strokeIcon("external", "M7 17 17 7M9 7h8v8", width = 2.2f)
    val Chevron = strokeIcon("chevron", "m5 9 7 7 7-7", width = 2.4f)

    fun forHighlight(icon: UpdateNotes.HighlightIcon): ImageVector = when (icon) {
        UpdateNotes.HighlightIcon.BOLT -> Bolt
        UpdateNotes.HighlightIcon.SCROLL -> Scroll
        UpdateNotes.HighlightIcon.BARS -> Bars
        UpdateNotes.HighlightIcon.MUSIC -> Music
        UpdateNotes.HighlightIcon.SPARK -> Spark
        UpdateNotes.HighlightIcon.WRENCH -> Wrench
    }
}
