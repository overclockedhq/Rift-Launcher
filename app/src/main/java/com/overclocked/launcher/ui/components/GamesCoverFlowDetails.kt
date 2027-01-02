package com.overclocked.launcher.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameMetadata
import com.overclocked.launcher.data.HqCompat
import com.overclocked.launcher.data.Playlist
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import com.overclocked.launcher.ui.theme.clickable
import kotlin.math.roundToInt
import kotlin.math.sin

internal val CoverFlowGlideEase = CubicBezierEasing(0.22f, 0.75f, 0.2f, 1f)

internal data class CoverFlowDetailsModel(
    val game: GameEntry,
    val metadata: GameMetadata?,
    val artworkPath: String?,
    val emulatorLabel: String,
    val favorite: Boolean,
    val beaten: Boolean,
    val playlists: List<Playlist>,
    val startRect: FloatArray?,
    val progress: Float,
    val closing: Boolean,
    val settled: Boolean,
    val progressProvider: () -> Float = { progress },
)

/** Collapse doubled apostrophes and decode apostrophe entities once. */
internal fun gamesPlainText(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    var text = raw
        .replace("&apos;", "'")
        .replace("&#39;", "'")
        .replace("&#039;", "'")
        .replace("&rsquo;", "’")
        .replace("&#8217;", "’")
    while ("''" in text) text = text.replace("''", "'")
    while ("’ ’" in text) text = text.replace("’ ’", "’")
    while ("’’" in text) text = text.replace("’’", "’")
    return text
}

private fun interval(elapsed: Float, start: Float, end: Float, ease: CubicBezierEasing): Float {
    if (elapsed <= start) return 0f
    if (elapsed >= end) return 1f
    return ease.transform(((elapsed - start) / (end - start)).coerceIn(0f, 1f))
}

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

@Composable
internal fun GamesCoverFlowDetails(
    model: CoverFlowDetailsModel,
    onLaunch: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleBeaten: () -> Unit,
    onAddToPlaylist: (String) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onOpenOptions: () -> Unit,
    onBack: () -> Unit,
    onWatch: () -> Unit = {},
    onReport: () -> Unit = {},
    onSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val reduce = LocalReduceEffects.current || model.settled
    val accent = LocalAccentColor.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val scale = canvasScale()
    val art = rememberArtworkBitmap(context, model.artworkPath, maxDim = 1600)
    val summary = rememberHqSummary(model.game)
    val title = gamesPlainText(model.game.title)
    val description = gamesPlainText(model.metadata?.description)
    fun px(v: Float) = v * scale
    val slotL = px(100f)
    val slotT = px(158f)
    val slotW = px(579.3f)
    val slotH = px(824f)
    val start = model.startRect
    val startL = start?.getOrNull(0) ?: px(746f)
    val startT = start?.getOrNull(1) ?: px(285f)
    val startW = start?.getOrNull(2) ?: px(429.1f)
    val startScale = (startW / slotW).coerceAtLeast(0.2f)
    val tx0 = startL - slotL
    val ty0 = startT - slotT

    fun elapsedNow(): Float {
        val progress = model.progressProvider()
        if (reduce) return if (model.closing) 0f else 620f
        return if (model.closing) (1f - progress) * 480f else progress * 620f
    }
    fun glideNow(): Float {
        val elapsed = elapsedNow()
        if (reduce) return if (model.closing) 0f else 1f
        return if (model.closing) {
            1f - CoverFlowGlideEase.transform((elapsed / 480f).coerceIn(0f, 1f))
        } else {
            CoverFlowGlideEase.transform((elapsed / 560f).coerceIn(0f, 1f))
        }
    }
    fun liftNow(): Pair<Float, Float> {
        val elapsed = elapsedNow()
        if (reduce) return 0f to 0f
        if (model.closing) {
            val u = (elapsed / 480f).coerceIn(0f, 1f)
            return (px(-12f) * sin(Math.PI * u).toFloat()) to (-0.8f * sin(Math.PI * u).toFloat())
        }
        return if (elapsed <= 124f) {
            val u = GamesTabEase.transform((elapsed / 124f).coerceIn(0f, 1f))
            (px(-18f) * u) to (-1.6f * u)
        } else {
            val u = GamesTabEase.transform(((elapsed - 124f) / (620f - 124f)).coerceIn(0f, 1f))
            (px(-18f) * (1f - u)) to (-1.6f * (1f - u))
        }
    }
    fun shadowNow(): Float {
        val elapsed = elapsedNow()
        if (reduce) return if (model.closing) 0f else 1f
        return if (model.closing) 1f - interval(elapsed, 0f, 400f, GamesTabEase) else interval(elapsed, 0f, 480f, GamesTabEase)
    }
    fun hazeNow(): Float {
        val elapsed = elapsedNow()
        if (reduce) return if (model.closing) 0f else 1f
        return if (model.closing) 1f - interval(elapsed, 20f, 460f, GamesTabEase) else interval(elapsed, 0f, 480f, GamesTabEase)
    }
    fun tintNow(): Float {
        val elapsed = elapsedNow()
        if (reduce) return if (model.closing) 0f else 1f
        return if (model.closing) 1f - interval(elapsed, 0f, 380f, GamesTabEase) else interval(elapsed, 60f, 540f, GamesTabEase)
    }
    fun layer(openStart: Float, openEnd: Float, closeStart: Float, closeEnd: Float): Float {
        val elapsed = elapsedNow()
        if (reduce) return if (model.closing) 0f else 1f
        return if (model.closing) {
            1f - interval(elapsed, closeStart, closeEnd, GamesTabEase)
        } else {
            interval(elapsed, openStart, openEnd, GamesTabEase)
        }
    }

    var tab by remember { mutableIntStateOf(0) }
    var focus by remember { mutableStateOf("launch") }
    val launchFocus = remember { FocusRequester() }
    LaunchedEffect(model.settled, model.closing) {
        if (model.closing) return@LaunchedEffect
        if (!model.settled) {
            androidx.compose.runtime.snapshotFlow { model.progressProvider() }.first { it > 0.98f }
        }
        runCatching { launchFocus.requestFocus() }
    }
    var videoProgress by remember { mutableFloatStateOf(0f) }
    val tabs = listOf("About", "Compatibility", "Media")
    val hasVideo = !model.metadata?.videoUrl.isNullOrBlank() || model.settled

    Box(
        modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.ButtonB, Key.Back, Key.Escape -> { onBack(); true }
                    Key.ButtonY -> { onOpenOptions(); true }
                    Key.ButtonL1, Key.ButtonR1 -> {
                        tab = (tab + if (event.key == Key.ButtonR1) 1 else tabs.lastIndex) % tabs.size
                        true
                    }
                    Key.DirectionRight -> {
                        focus = when (focus) {
                            "launch" -> "favorite"
                            "favorite" -> "beaten"
                            "beaten" -> "playlist"
                            "tab0" -> { tab = 1; "tab1" }
                            "tab1" -> { tab = 2; "tab2" }
                            else -> focus
                        }
                        true
                    }
                    Key.DirectionLeft -> {
                        focus = when (focus) {
                            "playlist" -> "beaten"
                            "beaten" -> "favorite"
                            "favorite" -> "launch"
                            "tab2" -> { tab = 1; "tab1" }
                            "tab1" -> { tab = 0; "tab0" }
                            else -> focus
                        }
                        true
                    }
                    Key.DirectionDown -> {
                        focus = if (focus.startsWith("tab")) "content" else "tab$tab"
                        true
                    }
                    Key.DirectionUp -> {
                        focus = if (focus == "content") "tab$tab" else "launch"
                        true
                    }
                    Key.DirectionCenter, Key.Enter, Key.ButtonA -> {
                        when (focus) {
                            "launch" -> onLaunch()
                            "favorite" -> onToggleFavorite()
                            "beaten" -> onToggleBeaten()
                            "playlist" -> {
                                val first = model.playlists.firstOrNull()
                                if (first != null) onAddToPlaylist(first.id) else onCreatePlaylist("Cover Flow")
                            }
                            "content" -> if (tab != 1) onWatch()
                        }
                        true
                    }
                    else -> false
                }
            }
            .focusable(),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = hazeNow() }
                .background(Color(0x9E121116)),
        )
        Box(
            Modifier
                .offset { IntOffset(0, px(120f).roundToInt()) }
                .width(with(density) { px(760f).toDp() })
                .height(with(density) { px(886f).toDp() })
                .graphicsLayer { alpha = tintNow() }
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0x40467DAD), Color(0x1A2D4E74), Color.Transparent),
                        center = Offset(px(304f), px(399f)),
                        radius = px(520f),
                    ),
                ),
        )
        Box(
            Modifier
                .offset { IntOffset(slotL.roundToInt(), (slotT + px(18f)).roundToInt()) }
                .width(with(density) { slotW.toDp() })
                .height(with(density) { slotH.toDp() })
                .graphicsLayer { alpha = shadowNow() }
                .background(
                    Brush.radialGradient(
                        listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent),
                    ),
                ),
        )
        Box(
            Modifier
                .offset { IntOffset(slotL.roundToInt(), slotT.roundToInt()) }
                .width(with(density) { slotW.toDp() })
                .height(with(density) { slotH.toDp() })
                .graphicsLayer {
                    val glide = glideNow()
                    val lift = liftNow()
                    transformOrigin = TransformOrigin(0f, 0f)
                    translationX = lerp(tx0, 0f, glide)
                    translationY = lerp(ty0, 0f, glide) + lift.first
                    val s = lerp(startScale, 1f, glide)
                    scaleX = s
                    scaleY = s
                    rotationZ = lift.second
                },
        ) {
            if (art != null) {
                Image(art, title, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            } else {
                Box(Modifier.fillMaxSize().background(Color(0xFF1C1A22)), contentAlignment = Alignment.Center) {
                    Text(title, style = redesignTitle(36f, 600, GamesTabMuted))
                }
            }
        }

        Column(
            Modifier
                .offset { IntOffset(px(728f).roundToInt(), px(137f).roundToInt()) }
                .width(with(density) { px(1136f).toDp() }),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val head = layer(120f, 400f, 60f, 180f)
                        alpha = head
                        translationX = px(24f) * (1f - head)
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${model.game.system.label.uppercase()}  ·  ${model.emulatorLabel.uppercase()}",
                    style = redesignMono(21f, 500, accent).copy(
                        letterSpacing = androidx.compose.ui.unit.TextUnit(canvasSp(21f * 0.12f), androidx.compose.ui.unit.TextUnitType.Sp),
                    ),
                    maxLines = 1,
                )
                Spacer(Modifier.weight(1f))
                CoverFlowHqSummary(summary)
            }
            Text(
                title,
                style = redesignTitle(if (title.length > 22) 56f else 82f, 700, GamesTabText).copy(
                    letterSpacing = androidx.compose.ui.unit.TextUnit(canvasSp(-0.035f * 82f), androidx.compose.ui.unit.TextUnitType.Sp),
                    lineHeight = androidx.compose.ui.unit.TextUnit(canvasSp(84f), androidx.compose.ui.unit.TextUnitType.Sp),
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.graphicsLayer {
                    val head = layer(120f, 400f, 60f, 180f)
                    alpha = head
                    translationX = px(24f) * (1f - head)
                },
            )
            CoverFlowMetaLine(model.metadata, Modifier.graphicsLayer {
                val meta = layer(170f, 450f, 40f, 160f)
                alpha = meta
                translationX = px(24f) * (1f - meta)
            })
            Spacer(Modifier.height(canvasPx(22f)))
            CoverFlowActions(
                favorite = model.favorite,
                beaten = model.beaten,
                focus = focus,
                launchFocus = launchFocus,
                accent = accent,
                onFocus = { focus = it },
                onLaunch = onLaunch,
                onFavorite = onToggleFavorite,
                onBeaten = onToggleBeaten,
                onPlaylist = {
                    val first = model.playlists.firstOrNull()
                    if (first != null) onAddToPlaylist(first.id) else onCreatePlaylist("Cover Flow")
                },
                modifier = Modifier.graphicsLayer {
                    val actions = layer(220f, 500f, 20f, 140f)
                    alpha = actions
                    translationX = px(24f) * (1f - actions)
                },
            )
            Box(Modifier.fillMaxWidth().height(canvasPx(1f)).background(GamesTabLine))
            Spacer(Modifier.height(canvasPx(12f)))
            Column(
                Modifier.graphicsLayer {
                    val body = layer(280f, 580f, 0f, 120f)
                    alpha = body
                    translationY = px(18f) * (1f - body)
                },
            ) {
                CoverFlowSectionTabs(tabs, tab, accent) { tab = it; focus = "tab$it" }
                Spacer(Modifier.height(canvasPx(16f)))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(canvasPx(512f))
                        .clip(RoundedCornerShape(0)),
                ) {
                    when (tab) {
                        1 -> CoverFlowCompat(summary, accent, onReport, onSettings)
                        2 -> CoverFlowMedia(
                            model = model,
                            artPath = model.artworkPath,
                            hasVideo = hasVideo,
                            tall = true,
                            progress = videoProgress,
                            onProgress = { videoProgress = it },
                            onWatch = onWatch,
                        )
                        else -> CoverFlowAbout(
                            model = model,
                            description = description,
                            hasVideo = hasVideo,
                            progress = videoProgress,
                            onProgress = { videoProgress = it },
                            onWatch = onWatch,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CoverFlowHqSummary(summary: HqCompat.Summary?) {
    val positive = summary != null && (summary.rating == HqCompat.Rating.PERFECT || summary.rating == HqCompat.Rating.PLAYABLE)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(canvasPx(10f))) {
        Box(
            Modifier
                .size(canvasPx(10f))
                .background(if (positive) GamesTabOk else GamesTabMuted, RoundedCornerShape(canvasPx(5f))),
        )
        Text(
            if (summary == null) "No reports yet" else summary.rating.label,
            style = redesignBody(26f, 500, GamesTabText),
            maxLines = 1,
        )
        Text("Overclocked HQ", style = redesignBody(26f, 500, GamesTabMuted), maxLines = 1)
    }
}

@Composable
private fun CoverFlowMetaLine(metadata: GameMetadata?, modifier: Modifier = Modifier) {
    val year = metadata?.releaseYear?.toString() ?: metadata?.releaseDate?.take(4)
    val rest = listOfNotNull(
        metadata?.publisher,
        metadata?.displayGenres?.takeIf { it.isNotEmpty() }?.joinToString(", "),
        metadata?.players,
    ).joinToString("  ·  ")
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (!year.isNullOrBlank()) {
            Text(year, style = redesignBody(27f, 600, LocalAccentColor.current))
            if (rest.isNotBlank()) Text("  ·  ", style = redesignBody(27f, 500, Color(0xFFD0CED7)))
        }
        if (rest.isNotBlank()) {
            Text(rest, style = redesignBody(27f, 500, Color(0xFFD0CED7)), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun CoverFlowActions(
    favorite: Boolean,
    beaten: Boolean,
    focus: String,
    launchFocus: FocusRequester,
    accent: Color,
    onFocus: (String) -> Unit,
    onLaunch: () -> Unit,
    onFavorite: () -> Unit,
    onBeaten: () -> Unit,
    onPlaylist: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.height(canvasPx(80f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(canvasPx(18f)),
    ) {
        val launchOn = focus == "launch"
        val liftPx = with(androidx.compose.ui.platform.LocalDensity.current) { canvasPx(2f).toPx() }
        Row(
            Modifier
                .width(canvasPx(210f))
                .height(canvasPx(64f))
                .graphicsLayer { translationY = if (launchOn) -liftPx else 0f }
                .then(if (launchOn) Modifier.border(canvasPx(3f), GamesTabText, RoundedCornerShape(canvasPx(8f))) else Modifier)
                .padding(canvasPx(if (launchOn) 6f else 0f))
                .clip(RoundedCornerShape(canvasPx(8f)))
                .background(accent)
                .focusRequester(launchFocus)
                .onFocusChanged { if (it.isFocused) onFocus("launch") }
                .focusable()
                .clickable(onClick = onLaunch),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Filled.PlayArrow, null, tint = Color(0xFF161016), modifier = Modifier.size(canvasPx(28f)))
            Spacer(Modifier.width(canvasPx(8f)))
            Text("Launch", style = redesignTitle(29f, 700, Color(0xFF161016)))
        }
        Spacer(Modifier.width(canvasPx(12f)))
        CoverFlowTextAction("favorite", "Favorite", favorite, focus == "favorite", accent, onFocus, onFavorite)
        CoverFlowTextAction("beaten", "Beaten", beaten, focus == "beaten", accent, onFocus, onBeaten)
        CoverFlowTextAction("playlist", "Playlist", false, focus == "playlist", accent, onFocus, onPlaylist)
    }
}

@Composable
private fun CoverFlowTextAction(
    id: String,
    label: String,
    selected: Boolean,
    focused: Boolean,
    accent: Color,
    onFocus: (String) -> Unit,
    onClick: () -> Unit,
) {
    val color = if (selected) accent else GamesTabText
    val liftPx = with(androidx.compose.ui.platform.LocalDensity.current) { canvasPx(3f).toPx() }
    val underlinePx = liftPx
    Row(
        Modifier
            .height(canvasPx(64f))
            .graphicsLayer { translationY = if (focused) -liftPx else 0f }
            .background(
                if (focused) Brush.horizontalGradient(listOf(accent.copy(alpha = 0.22f), Color.Transparent))
                else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)),
            )
            .drawBehind {
                if (focused) drawLine(accent, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = underlinePx)
            }
            .padding(horizontal = canvasPx(18f))
            .onFocusChanged { if (it.isFocused) onFocus(id) }
            .focusable()
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(canvasPx(12f)),
    ) {
        if (id == "favorite") {
            Icon(Icons.Filled.Star, null, tint = color, modifier = Modifier.size(canvasPx(28f)))
        }
        Text(label, style = redesignTitle(28f, 500, color))
    }
}

@Composable
private fun CoverFlowSectionTabs(tabs: List<String>, selected: Int, accent: Color, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(canvasPx(56f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEachIndexed { index, label ->
            val on = index == selected
            Column(
                Modifier
                    .padding(end = canvasPx(44f))
                    .clickable { onSelect(index) },
            ) {
                Text(label, style = redesignTitle(29f, if (on) 600 else 500, if (on) GamesTabText else GamesTabMuted))
                Spacer(Modifier.height(canvasPx(8f)))
                Box(
                    Modifier
                        .width(canvasPx(if (on) 72f else 0f))
                        .height(canvasPx(3f))
                        .background(if (on) accent else Color.Transparent),
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Text("LT / RT    SWITCH SECTION", style = redesignMono(20f, 500, GamesTabMuted))
    }
}

@Composable
private fun CoverFlowAbout(
    model: CoverFlowDetailsModel,
    description: String,
    hasVideo: Boolean,
    progress: Float,
    onProgress: (Float) -> Unit,
    onWatch: () -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        if (hasVideo) {
            CoverFlowVideoBox(model, tall = false, progress = progress, onProgress = onProgress, onWatch = onWatch)
            Spacer(Modifier.height(canvasPx(18f)))
            Box(Modifier.fillMaxWidth().height(canvasPx(1f)).background(GamesTabLine))
            Spacer(Modifier.height(canvasPx(18f)))
        }
        if (description.isBlank()) {
            Text("No description yet for this game.", style = redesignBody(27f, 500, GamesTabMuted))
        } else {
            val split = description.indexOf(". ").let { if (it in 1..80) it + 1 else description.length.coerceAtMost(48) }
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(description.take(split)) }
                    append(description.drop(split))
                },
                style = redesignBody(27f, 400, GamesTabText).copy(
                    lineHeight = androidx.compose.ui.unit.TextUnit(canvasSp(36f), androidx.compose.ui.unit.TextUnitType.Sp),
                ),
            )
        }
    }
}

@Composable
private fun CoverFlowMedia(
    model: CoverFlowDetailsModel,
    artPath: String?,
    hasVideo: Boolean,
    tall: Boolean,
    progress: Float,
    onProgress: (Float) -> Unit,
    onWatch: () -> Unit,
) {
    if (!hasVideo) {
        Text(
            "No video yet. Add a ScreenScraper or EmuMovies login in Settings, Artwork and SteamGridDB, Metadata sources to fetch gameplay video.",
            style = redesignBody(26f, 500, GamesTabMuted),
        )
        return
    }
    Column {
        CoverFlowVideoBox(model, tall = tall, progress = progress, onProgress = onProgress, onWatch = onWatch)
        Spacer(Modifier.height(canvasPx(16f)))
        Text("Gameplay video", style = redesignBody(26f, 500, GamesTabMuted))
    }
    @Suppress("UNUSED_VARIABLE")
    val unused = artPath
}

@Composable
private fun CoverFlowVideoBox(
    model: CoverFlowDetailsModel,
    tall: Boolean,
    progress: Float,
    onProgress: (Float) -> Unit,
    onWatch: () -> Unit,
) {
    val context = LocalContext.current
    val posterPath = model.metadata?.screenshots?.firstOrNull() ?: model.artworkPath
    val poster = rememberArtworkBitmap(context, posterPath, maxDim = 1280)
        ?: rememberArtworkBitmap(context, model.artworkPath, maxDim = 1280)
    val url = model.metadata?.videoUrl
    Box(
        Modifier
            .fillMaxWidth()
            .height(canvasPx(if (tall) 420f else 214f))
            .clip(RoundedCornerShape(canvasPx(6f)))
            .background(Color(0xFF17151E))
            .background(Color(0xFF17151E))
            .clickable(onClick = onWatch),
    ) {
        if (poster != null) {
            Image(poster, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        if (!url.isNullOrBlank() && !url.contains("youtube.com") && !url.contains("youtu.be")) {
            GamePreviewVideo(url = url, gameId = model.game.id, modifier = Modifier.fillMaxSize(), onProgress = onProgress)
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xD1121116)))),
        )
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = canvasPx(24f), end = canvasPx(24f), bottom = canvasPx(16f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("▶  GAMEPLAY VIDEO", style = redesignMono(21f, 500, GamesTabText))
            Spacer(Modifier.weight(1f))
            Text("Watch", style = redesignBody(26f, 500, GamesTabText))
        }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(canvasPx(3f))
                .background(Color.White.copy(alpha = 0.20f)),
        )
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(canvasPx(3f))
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    scaleX = progress.coerceIn(0f, 1f)
                }
                .background(LocalAccentColor.current),
        )
    }
}

@Composable
private fun CoverFlowCompat(
    summary: HqCompat.Summary?,
    accent: Color,
    onReport: () -> Unit,
    onSettings: () -> Unit,
) {
    val rows = listOf(
        "Compatibility" to (summary?.rating?.label ?: "No reports yet"),
        "Community reports" to (summary?.let { "${it.reportCount}" } ?: "0"),
        "Emulator" to (summary?.emulator?.ifBlank { "—" } ?: "—"),
        "Source" to "Overclocked HQ",
        "Report how it ran" to "Open",
        "Settings" to "Recommended",
    )
    Column {
        rows.forEachIndexed { index, (label, value) ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(canvasPx(64f))
                    .drawBehind { drawLine(GamesTabLine, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1f) }
                    .clickable {
                        if (index == 4) onReport()
                        if (index == 5) onSettings()
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, style = redesignBody(26f, 500, GamesTabText))
                Spacer(Modifier.weight(1f))
                Text(value, style = redesignBody(26f, 600, accent))
            }
        }
    }
}
