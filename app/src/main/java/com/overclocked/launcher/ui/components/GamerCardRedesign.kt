package com.overclocked.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.RiftBodyFont
import com.overclocked.launcher.controlcenter.RiftMonoFont
import com.overclocked.launcher.controlcenter.RiftTitleFont
import com.overclocked.launcher.data.GamerCardStats
import com.overclocked.launcher.data.GamerCardStore
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.focusOutline
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val GcEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val GcFocusEase = CubicBezierEasing(0.2f, 1.25f, 0.4f, 1f)
private val GcCloseEase = CubicBezierEasing(0.4f, 0f, 0.6f, 1f)
private val GcBg = Color(0xFF121116)
private val GcText = Color(0xFFF2F1F5)
private val GcMuted = Color(0xFF8F8D99)
private val GcLine = Color.White.copy(alpha = 0.08f)
private val GcSync = Color(0xFF79C99A)

data class GamerCardPreviewData(
    val name: String,
    val motto: String = "",
    val syncLine: String,
    val score: Int,
    val games: Int,
    val raValue: String,
    val raDetail: String,
    val retroValue: String,
    val retroUnit: String,
    val retroDetail: String,
    val recent: List<GamerCardStats.RecentGame>,
    val initial: String,
)

private fun sallySpring(t: Float): Float {
    if (t <= 0f) return 0f
    if (t >= 1f) return 1f
    fun f(x: Float) = 1f - exp(-6.2f * x) * (cos(8.4f * x) + (6.2f / 8.4f) * sin(8.4f * x))
    return f(t) + (1f - f(1f)) * t
}

@Composable
internal fun GamerCardRedesign(
    accent: Color,
    name: String,
    motto: String,
    syncLine: String,
    score: Int,
    games: Int,
    raValue: String,
    raDetail: String,
    retroValue: String,
    retroUnit: String?,
    retroDetail: String,
    recent: List<GamerCardStats.RecentGame>,
    avatarPath: String?,
    avatarRevision: Int,
    avatarUrl: String?,
    viewingRemote: Boolean,
    remoteLoading: Boolean,
    remoteError: String?,
    editing: Boolean,
    nameDraft: String,
    mottoDraft: String,
    onNameDraft: (String) -> Unit,
    onMottoDraft: (String) -> Unit,
    onToggleEdit: () -> Unit,
    onSaveEdit: () -> Unit,
    onCancelEdit: () -> Unit,
    onPickAvatar: () -> Unit,
    onResetAvatar: () -> Unit,
    canResetAvatar: Boolean,
    onRaClick: (() -> Unit)?,
    onRetroClick: (() -> Unit)?,
    unlinkedAccounts: (@Composable () -> Unit)?,
    onClose: () -> Unit,
    embedded: Boolean,
    panelFocus: FocusRequester?,
    previewSettled: Boolean = false,
    previewFocus: Int = -1,
    closing: Boolean = false,
) {
    val reduce = LocalReduceEffects.current || previewSettled
    val density = LocalDensity.current
    var focus by remember { mutableIntStateOf(previewFocus) }
    val open = remember { Animatable(if (previewSettled) 1f else 0f) }
    val closeT = remember { Animatable(0f) }
    var counted by remember { mutableFloatStateOf(if (previewSettled) 1f else 0f) }
    val shownRecent = recent.take(6)
    LaunchedEffect(previewSettled, reduce) {
        if (previewSettled || reduce) {
            open.snapTo(1f)
            counted = 1f
            return@LaunchedEffect
        }
        launch { open.animateTo(1f, tween(320, easing = LinearEasing)) }
        delay(180)
        val start = System.nanoTime()
        while (true) {
            val p = ((System.nanoTime() - start) / 1_000_000f / 850f).coerceIn(0f, 1f)
            counted = 1f - (1f - p) * (1f - p) * (1f - p)
            if (p >= 1f) break
            delay(16)
        }
        counted = 1f
    }
    LaunchedEffect(closing, reduce) {
        if (!closing) return@LaunchedEffect
        closeT.animateTo(1f, tween(if (reduce) 0 else 200, easing = GcCloseEase))
        onClose()
    }
    val spring = sallySpring(open.value)
    val close = closeT.value
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .then(if (panelFocus != null) Modifier.focusRequester(panelFocus).focusable() else Modifier)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> {
                        if (!editing) focus = if (focus < 0) shownRecent.lastIndex.coerceAtLeast(0) else (focus - 1).coerceAtLeast(0)
                        true
                    }
                    Key.DirectionRight -> {
                        if (!editing) focus = if (focus < 0) 0 else (focus + 1).coerceAtMost(shownRecent.lastIndex.coerceAtLeast(0))
                        true
                    }
                    Key.DirectionDown -> {
                        if (!editing && focus < 0 && shownRecent.isNotEmpty()) focus = 0
                        true
                    }
                    Key.DirectionUp -> {
                        if (!editing) focus = -1
                        true
                    }
                    Key.ButtonX -> {
                        if (!viewingRemote) onToggleEdit()
                        true
                    }
                    Key.ButtonB, Key.Back, Key.Escape -> {
                        if (editing) onCancelEdit() else onClose()
                        true
                    }
                    else -> false
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val fit = min(constraints.maxWidth / 1920f, constraints.maxHeight / 1080f)
        fun px(v: Float) = with(density) { (v * fit).toDp() }
        fun sp(v: Float) = with(density) { (v * fit).toSp() }
        if (!embedded) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = (open.value / 0.55f).coerceIn(0f, 1f) * (1f - close) }
                    .background(Color(0x85050408))
                    .clickable(onClick = onClose),
            )
        }
        val cardW = px(1640f)
        val cardH = px(900f)
        Box(
            Modifier
                .width(cardW)
                .height(cardH)
                .graphicsLayer {
                    val s = if (close > 0f) 1f - 0.04f * close else 0.96f + 0.04f * spring
                    scaleX = s
                    scaleY = s
                    translationY = if (close > 0f) 8f * fit * close else 12f * fit * (1f - spring)
                    alpha = if (close > 0f) 1f - close else (open.value / 0.55f).coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin.Center
                }
                .clip(RoundedCornerShape(px(28f)))
                .background(Color(0xF7121116))
                .drawBehind {
                    drawRect(
                        Brush.radialGradient(
                            listOf(accent.copy(alpha = 0.10f), Color.Transparent),
                            center = Offset(size.width * 0.12f, 0f),
                            radius = size.width * 0.55f,
                        ),
                    )
                    drawRoundRect(
                        Color.White.copy(alpha = 0.12f),
                        style = Stroke(1.dp.toPx()),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(28f * fit),
                    )
                }
                .clickable { },
        ) {
            val pad = px(60f)
            Column(Modifier.fillMaxSize().padding(horizontal = pad)) {
                Spacer(Modifier.height(px(44f)))
                GcEnter(open.value, 60, 320, 10f, fit, reduce) {
                    Row(Modifier.fillMaxWidth().height(px(136f)), verticalAlignment = Alignment.CenterVertically) {
                        GamerCardRingAvatar(
                            name = name,
                            initial = GamerCardStore.monogram(name),
                            avatarPath = avatarPath,
                            avatarRevision = avatarRevision,
                            avatarUrl = avatarUrl,
                            accent = accent,
                            size = px(136f),
                            ring = px(2.5f),
                            open = open.value,
                            reduce = reduce,
                            showEdit = !viewingRemote,
                            onEdit = onToggleEdit,
                        )
                        Spacer(Modifier.width(px(32f)))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                            Text(
                                "GAMER CARD",
                                color = accent,
                                fontFamily = RiftMonoFont,
                                fontWeight = FontWeight.Medium,
                                fontSize = sp(14f),
                                letterSpacing = sp(1.4f),
                            )
                            Text(
                                name,
                                color = GcText,
                                fontFamily = RiftTitleFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = sp(if (motto.isNotBlank()) 48f else 58f),
                                lineHeight = sp(if (motto.isNotBlank()) 52f else 64f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = px(6f), bottom = px(7f)),
                            )
                            if (motto.isNotBlank()) {
                                Text(motto, color = GcMuted, fontFamily = RiftBodyFont, fontSize = sp(19f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(px(8f)).clip(CircleShape).background(GcSync))
                                Spacer(Modifier.width(px(10f)))
                                Text(syncLine, color = GcMuted, fontFamily = RiftBodyFont, fontSize = sp(21f), lineHeight = sp(28f))
                            }
                            if (remoteLoading) Text("Loading Gamer Card", color = GcMuted, fontFamily = RiftBodyFont, fontSize = sp(16f))
                            if (!remoteError.isNullOrBlank()) Text(remoteError, color = GcMuted, fontFamily = RiftBodyFont, fontSize = sp(16f))
                        }
                    }
                }
                Spacer(Modifier.height(px(24f)))
                Box(Modifier.fillMaxWidth().height(1.dp).background(GcLine))
                Spacer(Modifier.height(px(23f)))
                if (editing && !viewingRemote) {
                    GamerCardEditor(
                        accent = accent,
                        nameDraft = nameDraft,
                        mottoDraft = mottoDraft,
                        onNameDraft = onNameDraft,
                        onMottoDraft = onMottoDraft,
                        onSave = onSaveEdit,
                        onCancel = onCancelEdit,
                        onPickAvatar = onPickAvatar,
                        onResetAvatar = onResetAvatar,
                        canResetAvatar = canResetAvatar,
                        px = { px(it) },
                        sp = { sp(it) },
                    )
                } else {
                    GcFade(open.value, 120, 280, reduce) {
                        Text("LIVE STATS", color = accent, fontFamily = RiftMonoFont, fontWeight = FontWeight.Medium, fontSize = sp(14f), letterSpacing = sp(1.4f))
                    }
                    Spacer(Modifier.height(px(18f)))
                    Row(Modifier.fillMaxWidth().height(px(112f)), verticalAlignment = Alignment.CenterVertically) {
                        val scoreShown = (score * counted).roundToInt()
                        val raNumeric = raValue.filter { it.isDigit() }.toIntOrNull()
                        val raShown = if (raNumeric != null) (raNumeric * counted).roundToInt().toString() else raValue
                        GcStat(
                            label = "RIFT SCORE",
                            value = "%,d".format(java.util.Locale.US, scoreShown),
                            detail = "$games games",
                            accentValue = true,
                            accent = accent,
                            modifier = Modifier.weight(1f),
                            open = open.value,
                            delayMs = 140,
                            reduce = reduce,
                            fit = fit,
                            sp = { sp(it) },
                            px = { px(it) },
                        )
                        Box(Modifier.width(1.dp).height(px(92f)).background(GcLine))
                        GcStat(
                            label = "RETROACHIEVEMENTS",
                            value = raShown,
                            detail = raDetail,
                            accentValue = false,
                            accent = accent,
                            modifier = Modifier.weight(1f).then(if (onRaClick != null) Modifier.clickable(onClick = onRaClick) else Modifier),
                            open = open.value,
                            delayMs = 190,
                            reduce = reduce,
                            fit = fit,
                            sp = { sp(it) },
                            px = { px(it) },
                        )
                        Box(Modifier.width(1.dp).height(px(92f)).background(GcLine))
                        val retroNumeric = retroValue.filter { it.isDigit() }.toIntOrNull()
                        val retroShown = if (retroNumeric != null && retroUnit != null) {
                            (retroNumeric * counted).roundToInt().toString()
                        } else retroValue
                        GcStat(
                            label = "RETROSHELF",
                            value = retroShown,
                            unit = retroUnit,
                            detail = retroDetail,
                            accentValue = false,
                            accent = accent,
                            modifier = Modifier.weight(1f).then(if (onRetroClick != null) Modifier.clickable(onClick = onRetroClick) else Modifier),
                            open = open.value,
                            delayMs = 240,
                            reduce = reduce,
                            fit = fit,
                            sp = { sp(it) },
                            px = { px(it) },
                        )
                    }
                    Spacer(Modifier.height(px(20f)))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(GcLine))
                    Spacer(Modifier.height(px(23f)))
                    GcFade(open.value, 220, 280, reduce) {
                        Text("RECENTLY PLAYED", color = accent, fontFamily = RiftMonoFont, fontWeight = FontWeight.Medium, fontSize = sp(14f), letterSpacing = sp(1.4f))
                    }
                    Spacer(Modifier.height(px(30f)))
                    if (shownRecent.isEmpty()) {
                        Text("No recent sessions yet.", color = GcMuted, fontFamily = RiftBodyFont, fontSize = sp(18f))
                    } else {
                        Row(Modifier.fillMaxWidth().height(px(338f)), horizontalArrangement = Arrangement.spacedBy(px(28f))) {
                            shownRecent.forEachIndexed { index, game ->
                                GcGameTile(
                                    game = game,
                                    focused = focus == index,
                                    accent = accent,
                                    open = open.value,
                                    delayMs = 260 + index * 55,
                                    reduce = reduce,
                                    fit = fit,
                                    px = { px(it) },
                                    sp = { sp(it) },
                                    onFocus = { focus = index },
                                    modifier = Modifier.width(px(230f)),
                                )
                            }
                        }
                    }
                    if (unlinkedAccounts != null) {
                        Spacer(Modifier.height(px(8f)))
                        unlinkedAccounts()
                    }
                }
                Spacer(Modifier.weight(1f))
                Box(Modifier.fillMaxWidth().height(1.dp).background(GcLine))
                GcFade(open.value, 300, 300, reduce) {
                    Row(
                        Modifier.fillMaxWidth().height(px(74f)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (editing) "B or Back cancels editing." else if (embedded) "B or Back returns to Control Center." else "B or Back closes this card.",
                            color = GcMuted,
                            fontFamily = RiftBodyFont,
                            fontSize = sp(18f),
                            modifier = Modifier.weight(1f),
                        )
                        GcHint("↔", "Browse recent games", GcText, Color.White.copy(alpha = 0.45f), { px(it) }, { sp(it) })
                        Spacer(Modifier.width(px(30f)))
                        GcHint("B", "Close", accent, accent.copy(alpha = 0.70f), { px(it) }, { sp(it) }, onClick = onClose)
                    }
                }
            }
            if (focus >= 0 && shownRecent.isNotEmpty()) {
                val underlineX = px(60f + focus * 258f + 95f)
                Box(
                    Modifier
                        .offset(x = underlineX, y = px(807f))
                        .width(px(40f))
                        .height(px(3f))
                        .clip(RoundedCornerShape(px(1f)))
                        .background(accent),
                )
            }
        }
    }
}

@Composable
private fun GcEnter(open: Float, delayMs: Int, duration: Int, rise: Float, fit: Float, reduce: Boolean, content: @Composable () -> Unit) {
    val t = if (reduce) 1f else ((open * 320f - delayMs) / duration).coerceIn(0f, 1f)
    Box(Modifier.graphicsLayer { alpha = t; translationY = (1f - t) * rise * fit }) { content() }
}

@Composable
private fun GcFade(open: Float, delayMs: Int, duration: Int, reduce: Boolean, content: @Composable () -> Unit) {
    val t = if (reduce) 1f else ((open * 320f - delayMs) / duration).coerceIn(0f, 1f)
    Box(Modifier.graphicsLayer { alpha = t }) { content() }
}

@Composable
private fun GcStat(
    label: String,
    value: String,
    detail: String,
    accentValue: Boolean,
    accent: Color,
    modifier: Modifier,
    open: Float,
    delayMs: Int,
    reduce: Boolean,
    fit: Float,
    sp: (Float) -> androidx.compose.ui.unit.TextUnit,
    px: (Float) -> androidx.compose.ui.unit.Dp,
    unit: String? = null,
) {
    val t = if (reduce) 1f else ((open * 320f - delayMs) / 340f).coerceIn(0f, 1f)
    Column(
        modifier.padding(horizontal = px(48f)).graphicsLayer { alpha = t; translationY = (1f - t) * 12f * fit },
        verticalArrangement = Arrangement.Center,
    ) {
        Text(label, color = GcMuted, fontFamily = RiftMonoFont, fontWeight = FontWeight.Medium, fontSize = sp(14f), letterSpacing = sp(1.4f))
        Spacer(Modifier.height(px(6f)))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                value,
                color = if (accentValue) accent else GcText,
                fontFamily = RiftTitleFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = sp(64f),
                lineHeight = sp(70f),
            )
            if (unit != null) {
                Text(unit, color = GcText, fontFamily = RiftTitleFont, fontWeight = FontWeight.SemiBold, fontSize = sp(34f), modifier = Modifier.padding(start = px(4f), bottom = px(8f)))
            }
            Spacer(Modifier.width(px(18f)))
            Text(detail, color = GcMuted, fontFamily = RiftBodyFont, fontSize = sp(20f), modifier = Modifier.padding(bottom = px(10f)), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun GcGameTile(
    game: GamerCardStats.RecentGame,
    focused: Boolean,
    accent: Color,
    open: Float,
    delayMs: Int,
    reduce: Boolean,
    fit: Float,
    px: (Float) -> androidx.compose.ui.unit.Dp,
    sp: (Float) -> androidx.compose.ui.unit.TextUnit,
    onFocus: () -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val cover = rememberArtworkBitmap(context, game.coverPath, maxDim = 384)
    val enter = if (reduce) 1f else ((open * 320f - delayMs) / 380f).coerceIn(0f, 1f)
    var lifted by remember { mutableStateOf(false) }
    lifted = focused
    Column(
        modifier
            .graphicsLayer {
                alpha = enter
                translationY = (1f - enter) * 24f * fit + if (focused && !reduce) -10f * fit else 0f
                val s = if (focused && !reduce) 1.06f else 1f
                scaleX = s
                scaleY = s
            }
            .onFocusChanged { if (it.isFocused) onFocus() }
            .focusOutline(cornerRadius = px(10f), focused = focused)
            .clickable(onClick = onFocus)
            .focusable(),
    ) {
        Box(
            Modifier
                .size(px(230f))
                .clip(RoundedCornerShape(px(10f)))
                .background(Color(0xFF1C1B21))
                .then(if (focused) Modifier.border(px(3f), accent, RoundedCornerShape(px(10f))) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            if (cover != null) {
                Image(cover, game.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Text(GamerCardStore.monogram(game.title), color = accent, fontFamily = RiftTitleFont, fontWeight = FontWeight.SemiBold, fontSize = sp(42f))
            }
        }
        Text(
            game.title,
            color = GcText,
            fontFamily = RiftTitleFont,
            fontWeight = FontWeight.Medium,
            fontSize = sp(20f),
            lineHeight = sp(26f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            softWrap = true,
            modifier = Modifier.padding(top = px(18f)).height(px(58f)),
        )
        Text(
            GamerCardStats.formatPlaytime(game.totalMinutes),
            color = if (focused) accent else GcMuted,
            fontFamily = RiftMonoFont,
            fontWeight = FontWeight.Medium,
            fontSize = sp(16f),
            modifier = Modifier.padding(top = px(6f)),
        )
    }
}

@Composable
private fun GamerCardRingAvatar(
    name: String,
    initial: String,
    avatarPath: String?,
    avatarRevision: Int,
    avatarUrl: String?,
    accent: Color,
    size: androidx.compose.ui.unit.Dp,
    ring: androidx.compose.ui.unit.Dp,
    open: Float,
    reduce: Boolean,
    showEdit: Boolean,
    onEdit: () -> Unit,
) {
    val context = LocalContext.current
    remember(avatarPath, avatarRevision) {
        if (avatarPath != null) ArtworkCache.evict(avatarPath)
        avatarRevision
    }
    val localBitmap = rememberArtworkBitmap(context, avatarPath, maxDim = 256)
    var remoteBitmap by remember(avatarUrl) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(avatarUrl, avatarPath) {
        remoteBitmap = if (avatarPath == null && !avatarUrl.isNullOrBlank()) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    com.overclocked.launcher.data.RemoteImageCache.bitmap(context, avatarUrl, 256)
                        ?.asImageBitmap()
                }.getOrNull()
            }
        } else null
    }
    val bitmap = localBitmap ?: remoteBitmap
    val ringT = if (reduce) 1f else ((open * 320f - 120f) / 700f).coerceIn(0f, 1f)
    val editT = if (reduce) 1f else ((open * 320f - 620f) / 260f).coerceIn(0f, 1f)
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = ring.toPx()
            drawCircle(Color.White.copy(alpha = 0.10f), style = Stroke(2.dp.toPx()))
            drawArc(
                color = accent,
                startAngle = -90f,
                sweepAngle = 360f * ringT,
                useCenter = false,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        Box(
            Modifier
                .size(size * (116f / 136f))
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF573239), Color(0xFF2B202B)))),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(bitmap, name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Text(initial, color = accent, fontFamily = RiftTitleFont, fontWeight = FontWeight.SemiBold, fontSize = with(LocalDensity.current) { (size.toPx() * 52f / 136f).toSp() })
            }
        }
        if (showEdit) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(size * (36f / 136f))
                    .graphicsLayer { alpha = editT; scaleX = 0.6f + 0.4f * editT; scaleY = 0.6f + 0.4f * editT }
                    .clip(CircleShape)
                    .background(accent)
                    .border(size * (3f / 136f), GcBg, CircleShape)
                    .clickable(onClick = onEdit),
                contentAlignment = Alignment.Center,
            ) {
                Text("E", color = Color(0xFF181217), fontFamily = RiftTitleFont, fontWeight = FontWeight.Bold, fontSize = with(LocalDensity.current) { (size.toPx() * 16f / 136f).toSp() })
            }
        }
    }
}

@Composable
private fun GcHint(
    key: String,
    label: String,
    keyColor: Color,
    border: Color,
    px: (Float) -> androidx.compose.ui.unit.Dp,
    sp: (Float) -> androidx.compose.ui.unit.TextUnit,
    onClick: (() -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
    ) {
        Box(
            Modifier.size(px(30f)).border(px(1.5f), border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(key, color = keyColor, fontFamily = RiftBodyFont, fontSize = sp(if (key == "B") 14f else 16f), textAlign = TextAlign.Center)
        }
        Spacer(Modifier.width(px(11f)))
        Text(label, color = GcText, fontFamily = RiftBodyFont, fontWeight = FontWeight.Medium, fontSize = sp(18f))
    }
}

@Composable
private fun GamerCardEditor(
    accent: Color,
    nameDraft: String,
    mottoDraft: String,
    onNameDraft: (String) -> Unit,
    onMottoDraft: (String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    onPickAvatar: () -> Unit,
    onResetAvatar: () -> Unit,
    canResetAvatar: Boolean,
    px: (Float) -> androidx.compose.ui.unit.Dp,
    sp: (Float) -> androidx.compose.ui.unit.TextUnit,
) {
    Column(Modifier.fillMaxWidth().height(px(280f)).verticalScroll(rememberScrollState())) {
        Text("GAMERTAG", color = GcMuted, fontFamily = RiftMonoFont, fontSize = sp(14f), letterSpacing = sp(1.4f))
        androidx.compose.foundation.text.BasicTextField(
            value = nameDraft,
            onValueChange = { onNameDraft(it.take(24)) },
            textStyle = androidx.compose.ui.text.TextStyle(color = GcText, fontFamily = RiftTitleFont, fontSize = sp(24f), fontWeight = FontWeight.Medium),
            modifier = Modifier.fillMaxWidth().padding(top = px(10f)).drawBehind {
                drawLine(Color.White.copy(alpha = 0.25f), Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            }.padding(bottom = px(8f)),
        )
        Spacer(Modifier.height(px(18f)))
        Text("MOTTO", color = GcMuted, fontFamily = RiftMonoFont, fontSize = sp(14f), letterSpacing = sp(1.4f))
        androidx.compose.foundation.text.BasicTextField(
            value = mottoDraft,
            onValueChange = { onMottoDraft(it.replace('\n', ' ').take(80)) },
            textStyle = androidx.compose.ui.text.TextStyle(color = GcText, fontFamily = RiftTitleFont, fontSize = sp(24f), fontWeight = FontWeight.Medium),
            modifier = Modifier.fillMaxWidth().padding(top = px(10f)).drawBehind {
                drawLine(Color.White.copy(alpha = 0.25f), Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            }.padding(bottom = px(8f)),
        )
        Spacer(Modifier.height(px(18f)))
        Row(horizontalArrangement = Arrangement.spacedBy(px(18f))) {
            Text("Save", color = Color(0xFF181217), fontFamily = RiftTitleFont, fontWeight = FontWeight.SemiBold, fontSize = sp(20f), modifier = Modifier.background(accent, RoundedCornerShape(px(6f))).clickable(onClick = onSave).padding(horizontal = px(28f), vertical = px(12f)))
            Text("Cancel", color = GcMuted, fontFamily = RiftBodyFont, fontSize = sp(20f), modifier = Modifier.clickable(onClick = onCancel).padding(vertical = px(12f)))
            Text("Change photo", color = accent, fontFamily = RiftBodyFont, fontSize = sp(18f), modifier = Modifier.clickable(onClick = onPickAvatar).padding(vertical = px(12f)))
            if (canResetAvatar) Text("Reset avatar", color = GcMuted, fontFamily = RiftBodyFont, fontSize = sp(18f), modifier = Modifier.clickable(onClick = onResetAvatar).padding(vertical = px(12f)))
        }
    }
}
