package com.overclocked.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.HomeWidget
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.clickable
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

enum class PlayedFilter { ALL, PLAYED, UNPLAYED }
enum class LibrarySort { RECENT, AZ, MOST_PLAYED }
enum class LibraryViewMode { GRID, LIST }

data class LibraryNav(
    val system: GameSystem? = null,
    val played: PlayedFilter = PlayedFilter.ALL,
    val fromDetail: Boolean = false,
)

fun displayGameTitle(game: GameEntry): String {
    val t = game.title
    return if (game.system == GameSystem.PC) t.replace(Regex("\\.(exe|msl)$", RegexOption.IGNORE_CASE), "") else t
}

fun originalFileName(game: GameEntry): String? {
    val uri = game.fileUri ?: return game.title.takeIf {
        game.system == GameSystem.PC && (it.endsWith(".exe", true) || it.endsWith(".msl", true))
    }
    val name = uri.substringAfterLast('/').substringAfterLast('%')
    return name.takeIf { it.contains('.') }
}

fun gameLetter(game: GameEntry): Char {
    val c = displayGameTitle(game).firstOrNull()?.uppercaseChar() ?: '#'
    return if (c in 'A'..'Z') c else '#'
}

fun playedMinutes(game: GameEntry, playtime: Map<String, PlaytimeEntry>): Int =
    playtime["game:${game.id}"]?.totalMinutes ?: 0

@Composable
fun AllGamesWidgetDetail(
    widget: HomeWidget,
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    wallpaperPath: String?,
    onOpenFullView: (LibraryNav) -> Unit,
    onWidgetOptions: () -> Unit,
    onDismiss: () -> Unit,
    previewSettled: Boolean = false,
    previewFocus: String? = null,
) {
    val openFocus = remember { FocusRequester() }
    val optionsFocus = remember { FocusRequester() }
    val tab0 = remember { FocusRequester() }
    val tab1 = remember { FocusRequester() }
    val leftIds = listOf("games", "systems", "played", "unplayed")
    val bySystem = remember(games) {
        games.groupingBy { it.system }.eachCount().entries.sortedByDescending { it.value }
    }
    val leftFocus = remember(leftIds) { leftIds.associateWith { FocusRequester() } }
    val sysFocus = remember(bySystem) { bySystem.indices.associateWith { FocusRequester() } }
    var focusedId by remember { mutableStateOf(previewFocus ?: "open") }
    var tab by remember { mutableIntStateOf(if (previewFocus?.startsWith("sys") == true || previewFocus == "options") 1 else 0) }
    val played = games.count { playedMinutes(it, playtime) > 0 }
    val unplayed = games.size - played
    val reduce = widgetReduceMotion(previewSettled)

    fun requesterFor(id: String): FocusRequester? = when {
        id == "open" -> openFocus
        id == "options" -> optionsFocus
        id == "tab0" -> tab0
        id == "tab1" -> tab1
        id in leftFocus -> leftFocus[id]
        id.startsWith("sys") -> sysFocus[id.removePrefix("sys").toIntOrNull() ?: -1]
        else -> null
    }

    fun move(dir: Key): Boolean {
        val sysIndex = focusedId.removePrefix("sys").toIntOrNull()
        val leftIndex = leftIds.indexOf(focusedId)
        val next = when (focusedId) {
            "open" -> when (dir) {
                Key.DirectionRight -> "options"
                Key.DirectionDown -> "games"
                Key.DirectionUp -> "tab0"
                else -> focusedId
            }
            "options" -> when (dir) {
                Key.DirectionLeft -> "open"
                Key.DirectionDown -> if (bySystem.isNotEmpty()) "sys0" else "options"
                Key.DirectionUp -> "tab1"
                else -> focusedId
            }
            "tab0", "tab1" -> when (dir) {
                Key.DirectionLeft -> "tab0"
                Key.DirectionRight -> "tab1"
                Key.DirectionDown -> if (focusedId == "tab1") {
                    if (bySystem.isNotEmpty()) "sys0" else "options"
                } else "open"
                else -> focusedId
            }
            else -> when {
                leftIndex >= 0 -> when (dir) {
                    Key.DirectionUp -> if (leftIndex == 0) "open" else leftIds[leftIndex - 1]
                    Key.DirectionDown -> if (leftIndex < leftIds.lastIndex) leftIds[leftIndex + 1] else focusedId
                    Key.DirectionRight -> if (bySystem.isEmpty()) focusedId
                    else "sys${(leftIndex * 1.12f).roundToInt().coerceIn(0, bySystem.lastIndex)}"
                    else -> focusedId
                }
                sysIndex != null -> when (dir) {
                    Key.DirectionUp -> if (sysIndex == 0) "options" else "sys${sysIndex - 1}"
                    Key.DirectionDown -> if (sysIndex < bySystem.lastIndex) "sys${sysIndex + 1}" else focusedId
                    Key.DirectionLeft -> leftIds[(sysIndex * 0.9f).toInt().coerceIn(0, leftIds.lastIndex)]
                    else -> focusedId
                }
                else -> focusedId
            }
        }
        if (next != focusedId) {
            focusedId = next
            tab = if (next.startsWith("sys") || next == "options" || next == "tab1") 1 else 0
            runCatching { requesterFor(next)?.requestFocus() }
        }
        return true
    }

    fun activate() {
        when {
            focusedId == "open" || focusedId == "games" -> onOpenFullView(LibraryNav())
            focusedId == "options" -> onWidgetOptions()
            focusedId == "systems" -> {
                focusedId = "sys0"
                runCatching { sysFocus[0]?.requestFocus() }
            }
            focusedId == "played" -> onOpenFullView(LibraryNav(played = PlayedFilter.PLAYED, fromDetail = true))
            focusedId == "unplayed" -> onOpenFullView(LibraryNav(played = PlayedFilter.UNPLAYED, fromDetail = true))
            focusedId.startsWith("sys") -> {
                val i = focusedId.removePrefix("sys").toIntOrNull() ?: return
                bySystem.getOrNull(i)?.key?.let { onOpenFullView(LibraryNav(system = it, fromDetail = true)) }
            }
            focusedId == "tab0" -> { focusedId = "games"; runCatching { leftFocus["games"]?.requestFocus() } }
            focusedId == "tab1" -> { focusedId = "sys0"; runCatching { sysFocus[0]?.requestFocus() } }
        }
    }

    val aHint = when {
        focusedId == "open" -> "Open full view"
        focusedId.startsWith("sys") -> "Open system"
        else -> "Select"
    }

    WidgetDetailShell(
        title = "All games",
        subtitle = "Library · Page ${widget.page + 1}",
        pageLabel = "Page ${widget.page + 1}",
        tabLeft = "Library",
        tabRight = "By system",
        selectedTab = tab,
        onTab = { i ->
            tab = i
            focusedId = if (i == 0) "games" else if (bySystem.isNotEmpty()) "sys0" else "options"
            runCatching { requesterFor(focusedId)?.requestFocus() }
        },
        preview = {
            AllGamesLivePreview(
                games = games,
                playtime = playtime,
                gameArtwork = gameArtwork,
                gameHeroArtwork = gameHeroArtwork,
                focusedId = focusedId,
                bySystem = bySystem,
                reduce = reduce,
            )
        },
        body = { stacked ->
            AllGamesDetailBody(
                games = games,
                playtime = playtime,
                played = played,
                unplayed = unplayed,
                bySystem = bySystem,
                focusedId = focusedId,
                leftFocus = leftFocus,
                sysFocus = sysFocus,
                onFocusedId = { focusedId = it; tab = if (it.startsWith("sys")) 1 else 0 },
                onActivate = { focusedId = it; activate() },
                stacked = stacked,
                reduce = reduce,
            )
        },
        hints = listOf(
            WidgetDetailHint("X", "Widget options", WidgetHintX),
            WidgetDetailHint("B", "Back", LocalAccentColor.current),
            WidgetDetailHint("D-pad", "Navigate", null),
        ),
        footerNote = "Library",
        wallpaperPath = wallpaperPath,
        onOpenFullView = { onOpenFullView(LibraryNav(fromDetail = true)) },
        onWidgetOptions = onWidgetOptions,
        onDismiss = onDismiss,
        onPreviewKey = { key ->
            when (key) {
                Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight -> move(key)
                Key.DirectionCenter, Key.Enter, Key.ButtonA -> { activate(); true }
                else -> false
            }
        },
        previewSettled = previewSettled,
        previewFocus = previewFocus,
        openFocus = openFocus,
        optionsFocus = optionsFocus,
        tabLeftFocus = tab0,
        tabRightFocus = tab1,
        focusedId = focusedId,
        onFocusedId = { focusedId = it },
        aHint = aHint,
    )
}

@Composable
private fun BoxScope.AllGamesLivePreview(
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    focusedId: String,
    bySystem: List<Map.Entry<GameSystem, Int>>,
    reduce: Boolean,
) {
    val accent = LocalAccentColor.current
    val previewGames: List<GameEntry>
    val kicker: String
    val title: String
    val desc: String
    when {
        focusedId.startsWith("sys") -> {
            val i = focusedId.removePrefix("sys").toIntOrNull() ?: 0
            val sys = bySystem.getOrNull(i)?.key
            val set = games.filter { it.system == sys }
            previewGames = set
            kicker = "BY SYSTEM"
            title = sys?.label ?: "System"
            desc = "Press A to browse all ${set.size} ${sys?.label ?: ""} games."
        }
        focusedId == "played" -> {
            previewGames = games.filter { playedMinutes(it, playtime) > 0 }
            kicker = "LIBRARY"
            title = "Played"
            desc = "Pick up where you left off. Press A to browse."
        }
        focusedId == "unplayed" -> {
            previewGames = games.filter { playedMinutes(it, playtime) <= 0 }
            kicker = "LIBRARY"
            title = "Unplayed"
            desc = "Something new is waiting. Press A to browse."
        }
        else -> {
            previewGames = games
            kicker = "ALL GAMES"
            title = "${games.size} games"
            desc = if (games.isEmpty()) "No games yet. Link a games folder in the Game Library."
            else "Every console in one place. ${bySystem.size} systems, one library."
        }
    }
    val picked = previewGames.take(5)
    val covers = if (picked.size >= 5) listOf(picked[1], picked[2], picked[3], picked[4], picked[0]) else picked
    val slots = collageSlots(covers.size)
    Box(
        Modifier
            .offset(canvasPx(52f), canvasPx(135f))
            .size(canvasPx(556f), canvasPx(620f))
    ) {
        if (covers.isEmpty()) {
            Text(
                if (games.isEmpty()) "No games yet" else "No artwork in this set",
                style = sans(canvasSp(21f), 500, WidgetMuted),
                modifier = Modifier.align(Alignment.Center),
            )
        } else {
            var incomingId by remember { mutableStateOf(focusedId) }
            var outgoingId by remember { mutableStateOf<String?>(null) }
            var switched by remember { mutableStateOf(false) }
            val cross = remember { Animatable(1f) }
            LaunchedEffect(focusedId, reduce) {
                if (focusedId == incomingId && !switched) return@LaunchedEffect
                if (focusedId == incomingId) return@LaunchedEffect
                switched = true
                if (reduce) {
                    incomingId = focusedId
                    outgoingId = null
                    cross.snapTo(1f)
                    return@LaunchedEffect
                }
                outgoingId = incomingId
                incomingId = focusedId
                cross.snapTo(0f)
                cross.animateTo(1f, tween(380, easing = WidgetEase))
                outgoingId = null
            }
            outgoingId?.let { previous ->
                AllGamesCollageLayer(
                    games, playtime, gameArtwork, gameHeroArtwork, previous, bySystem, reduce,
                    riseOnEnter = false, layerAlpha = 1f - cross.value,
                )
            }
            AllGamesCollageLayer(
                games, playtime, gameArtwork, gameHeroArtwork, incomingId, bySystem, reduce,
                riseOnEnter = !switched,
                layerAlpha = if (outgoingId != null) cross.value else 1f,
            )
        }
    }
    val captionRise = remember { Animatable(if (reduce) 1f else 0f) }
    val captionShift = canvasPxValue(8f)
    LaunchedEffect(focusedId, reduce) {
        if (reduce) {
            captionRise.snapTo(1f)
        } else {
            captionRise.snapTo(0f)
            captionRise.animateTo(1f, tween(260, easing = WidgetEase))
        }
    }
    Column(
        Modifier
            .align(Alignment.TopStart)
            .padding(start = canvasPx(52f), end = canvasPx(52f), top = canvasPx(800f))
            .graphicsLayer {
                alpha = 0.2f + 0.8f * captionRise.value
                translationY = if (reduce) 0f else (1f - captionRise.value) * captionShift
            }
    ) {
        Text(kicker, style = mono(canvasSp(13f), 500, accent, 0.12f))
        Spacer(Modifier.height(canvasPx(17f)))
        Text(
            if (focusedId.startsWith("sys") || focusedId == "played" || focusedId == "unplayed")
                "${previewGames.size} games" else title,
            style = riftTitle(canvasSp(76f), 600, WidgetText, 1f),
            maxLines = 1,
        )
        Spacer(Modifier.height(canvasPx(14f)))
        Text(desc, style = sans(canvasSp(21f), 400, Color(0xFFC5C3CD), 1.5f))
    }
    Row(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(canvasPx(80f))
            .padding(horizontal = canvasPx(52f))
            .drawBehind { drawLine(WidgetLine, Offset(0f, 0f), Offset(size.width, 0f), 1f) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("Focus a system to preview its games", style = mono(canvasSp(13f), 500, Color(0xFFB9B6C2), 0.08f))
        Text("LIVE PREVIEW", style = mono(canvasSp(13f), 500, Color(0xFFB9B6C2), 0.12f))
    }
}

@Composable
private fun AllGamesCollageLayer(
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    focusedId: String,
    bySystem: List<Map.Entry<GameSystem, Int>>,
    reduce: Boolean,
    riseOnEnter: Boolean,
    layerAlpha: Float,
) {
    val previewGames = when {
        focusedId.startsWith("sys") -> {
            val sys = bySystem.getOrNull(focusedId.removePrefix("sys").toIntOrNull() ?: 0)?.key
            games.filter { it.system == sys }
        }
        focusedId == "played" -> games.filter { playedMinutes(it, playtime) > 0 }
        focusedId == "unplayed" -> games.filter { playedMinutes(it, playtime) <= 0 }
        else -> games
    }
    val picked = previewGames.take(5)
    val covers = if (picked.size >= 5) listOf(picked[1], picked[2], picked[3], picked[4], picked[0]) else picked
    val slots = collageSlots(covers.size)
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = layerAlpha }) {
        covers.forEachIndexed { i, game ->
            val slot = slots.getOrNull(i) ?: return@forEachIndexed
            val rise = remember(game.id, focusedId, riseOnEnter) { Animatable(if (reduce || !riseOnEnter) 1f else 0f) }
            val risePx = canvasPxValue(30f)
            LaunchedEffect(game.id, focusedId, riseOnEnter) {
                if (!reduce && riseOnEnter) {
                    delay(60L + i * 45L)
                    rise.animateTo(1f, tween(380, easing = WidgetEase))
                } else {
                    rise.snapTo(1f)
                }
            }
            Box(
                Modifier
                    .offset(canvasPx(slot.x), canvasPx(slot.y))
                    .size(canvasPx(slot.w), canvasPx(slot.h))
                    .graphicsLayer {
                        alpha = rise.value
                        translationY = if (reduce || !riseOnEnter) 0f else (1f - rise.value) * risePx
                        rotationZ = slot.r
                        val s = if (reduce || !riseOnEnter) 1f else 0.94f + 0.06f * rise.value
                        scaleX = s; scaleY = s
                    }
                    .clip(RoundedCornerShape(canvasPx(10f)))
            ) {
                LibraryCover(game, gameArtwork[game.id] ?: gameHeroArtwork[game.id], compact = false)
            }
        }
    }
}

private data class CollageSlot(val x: Float, val y: Float, val w: Float, val h: Float, val r: Float)

private fun collageSlots(n: Int): List<CollageSlot> = when (n) {
    1 -> listOf(CollageSlot(144f, 90f, 268f, 402f, 0f))
    2 -> listOf(CollageSlot(20f, 145f, 244f, 366f, -7f), CollageSlot(292f, 105f, 244f, 366f, 7f))
    3 -> listOf(
        CollageSlot(0f, 170f, 210f, 315f, -8f),
        CollageSlot(346f, 150f, 210f, 315f, 8f),
        CollageSlot(151f, 119f, 266f, 399f, 0f),
    )
    4 -> listOf(
        CollageSlot(25f, 10f, 240f, 300f, -3f),
        CollageSlot(290f, 10f, 240f, 300f, 3f),
        CollageSlot(25f, 326f, 240f, 300f, 3f),
        CollageSlot(290f, 326f, 240f, 300f, -3f),
    )
    else -> listOf(
        CollageSlot(0f, 75f, 196f, 294f, -8f),
        CollageSlot(365f, 48f, 190f, 285f, 8f),
        CollageSlot(82f, 340f, 174f, 261f, -5f),
        CollageSlot(330f, 343f, 174f, 261f, 5f),
        CollageSlot(153f, 119f, 266f, 399f, -1f),
    )
}

@Composable
private fun AllGamesDetailBody(
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    played: Int,
    unplayed: Int,
    bySystem: List<Map.Entry<GameSystem, Int>>,
    focusedId: String,
    leftFocus: Map<String, FocusRequester>,
    sysFocus: Map<Int, FocusRequester>,
    onFocusedId: (String) -> Unit,
    onActivate: (String) -> Unit,
    stacked: Boolean,
    reduce: Boolean,
) {
    val accent = LocalAccentColor.current
    val maxCount = (bySystem.maxOfOrNull { it.value } ?: 1).coerceAtLeast(1)
    val shownSystems = if (bySystem.size > 10) bySystem.take(9) else bySystem
    val rowH = when {
        bySystem.size <= 7 -> 79f
        else -> 56f
    }
    val progress = if (games.isEmpty()) 0f else played.toFloat() / games.size.toFloat()
    val grow = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduce) {
            delay(240)
            grow.animateTo(1f, tween(520, easing = WidgetEase))
        }
    }
    val leftCol: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().height(canvasPx(48f)), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("LIBRARY", style = mono(canvasSp(13f), 500, WidgetMuted, 0.12f))
                Text("OVERVIEW", style = mono(canvasSp(13f), 500, WidgetMuted, 0.12f))
            }
            DetailStatRow("games", "Games", "Across every console", games.size, focusedId, leftFocus["games"]!!, onFocusedId) { onActivate("games") }
            DetailStatRow("systems", "Systems", "Consoles and PC", bySystem.size, focusedId, leftFocus["systems"]!!, onFocusedId) { onActivate("systems") }
            DetailStatRow("played", "Played", "Browse games you have started", played, focusedId, leftFocus["played"]!!, onFocusedId) { onActivate("played") }
            DetailStatRow("unplayed", "Unplayed", "Find something new to play", unplayed, focusedId, leftFocus["unplayed"]!!, onFocusedId) { onActivate("unplayed") }
            Column(Modifier.padding(start = canvasPx(18f), end = canvasPx(18f), top = canvasPx(32f))) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                    Text("Played from your library", style = sans(canvasSp(17f), 500, WidgetText))
                    Text("${(progress * 100).roundToInt()}%", style = riftTitle(canvasSp(32f), 600, accent))
                }
                Spacer(Modifier.height(canvasPx(18f)))
                Box(Modifier.fillMaxWidth().height(canvasPx(4f)).background(Color.White.copy(alpha = 0.12f))) {
                    Box(
                        Modifier
                            .fillMaxWidth(progress * grow.value)
                            .height(canvasPx(4f))
                            .background(accent)
                    )
                }
                Spacer(Modifier.height(canvasPx(13f)))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("$played played", style = sans(canvasSp(15f), 400, WidgetMuted))
                    Text("$unplayed unplayed", style = sans(canvasSp(15f), 400, WidgetMuted))
                }
            }
            Text(
                "Select Played or Unplayed to browse those games.",
                style = sans(canvasSp(16f), 400, WidgetMuted, 1.6f),
                modifier = Modifier.padding(start = canvasPx(18f), top = canvasPx(29f)),
            )
        }
    }
    val rightCol: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().height(canvasPx(48f)), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("BY SYSTEM", style = mono(canvasSp(13f), 500, WidgetMuted, 0.12f))
                Text("${bySystem.size} SYSTEMS", style = mono(canvasSp(13f), 500, WidgetMuted, 0.12f))
            }
            if (bySystem.isEmpty()) {
                Text("Nothing to show yet.", style = sans(canvasSp(16f), 500, WidgetMuted))
            }
            shownSystems.forEachIndexed { i, entry ->
                val id = "sys$i"
                val bar = remember(entry.key) { Animatable(if (reduce) 1f else 0f) }
                LaunchedEffect(entry.key) {
                    if (!reduce) {
                        delay(160L + i * 45L)
                        bar.animateTo(1f, tween(480, easing = WidgetEase))
                    }
                }
                WidgetFocusWash(focusedId == id, Modifier.fillMaxWidth().height(canvasPx(rowH))) {
                    Row(
                        Modifier
                            .fillMaxSize()
                            .padding(start = canvasPx(20f), end = canvasPx(8f))
                            .widgetRowFocus(sysFocus[i]!!, { onFocusedId(id) }) { onActivate(id) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(entry.key.label, style = sans(canvasSp(20f), 600, WidgetText), modifier = Modifier.width(canvasPx(142f)), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.width(canvasPx(20f)))
                        Box(Modifier.weight(1f).height(canvasPx(4f)).background(Color.White.copy(alpha = 0.09f))) {
                            Box(
                                Modifier
                                    .fillMaxWidth((entry.value.toFloat() / maxCount) * bar.value)
                                    .height(canvasPx(4f))
                                    .background(accent.copy(alpha = 0.8f))
                            )
                        }
                        Spacer(Modifier.width(canvasPx(20f)))
                        Text("${entry.value}", style = riftTitle(canvasSp(25f), 600, accent), modifier = Modifier.width(canvasPx(38f)), textAlign = TextAlign.End)
                        Text("›", style = sans(canvasSp(22f), 500, if (focusedId == id) accent else WidgetMuted))
                    }
                }
            }
            if (bySystem.size > 10) {
                Text(
                    "More systems",
                    style = sans(canvasSp(18f), 600, accent),
                    modifier = Modifier.padding(canvasPx(18f)).clickable { onActivate("games") },
                )
            }
            Row(Modifier.fillMaxWidth().padding(start = canvasPx(18f), top = canvasPx(17f)), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Select a system to see its games", style = sans(canvasSp(15f), 400, WidgetMuted))
                Text("${games.size} games total", style = sans(canvasSp(15f), 400, WidgetMuted))
            }
        }
    }
    if (stacked) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(canvasPx(24f))) {
            leftCol(); rightCol()
        }
    } else {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.width(canvasPx(430f)).fillMaxHeight()) { leftCol() }
            Box(Modifier.width(canvasPx(65f)).fillMaxHeight(), contentAlignment = Alignment.Center) {
                Box(Modifier.width(canvasPx(1f)).fillMaxHeight().background(WidgetLine))
            }
            Box(Modifier.weight(1f).fillMaxHeight()) { rightCol() }
        }
    }
}

@Composable
private fun DetailStatRow(
    id: String,
    label: String,
    sub: String,
    value: Int,
    focusedId: String,
    requester: FocusRequester,
    onFocusedId: (String) -> Unit,
    onClick: () -> Unit,
) {
    val accent = LocalAccentColor.current
    WidgetFocusWash(focusedId == id, Modifier.fillMaxWidth().height(canvasPx(88f))) {
        Row(
            Modifier
                .fillMaxSize()
                .drawBehind { drawLine(WidgetLine, Offset(0f, size.height), Offset(size.width, size.height), 1f) }
                .padding(horizontal = canvasPx(18f))
                .widgetRowFocus(requester, { onFocusedId(id) }, onClick),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, style = sans(canvasSp(22f), 600, WidgetText))
                Text(sub, style = sans(canvasSp(15f), 400, WidgetMuted))
            }
            Text("$value", style = riftTitle(canvasSp(30f), 600, accent))
        }
    }
}

@Composable
fun LibraryCover(game: GameEntry, path: String?, compact: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val loaded = rememberArtworkBitmap(context, path, if (compact) 120 else 360)
    val fileBmp = remember(path) {
        path?.takeIf { !it.startsWith("content://") && java.io.File(it).isFile }?.let { file ->
            runCatching { android.graphics.BitmapFactory.decodeFile(file)?.asImageBitmap() }.getOrNull()
        }
    }
    val bmp = loaded ?: fileBmp
    Box(modifier.fillMaxSize()) {
        if (bmp != null) {
            Image(bmp, contentDescription = game.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            RiftTitleCard(game, compact)
        }
    }
}

@Composable
fun RiftTitleCard(game: GameEntry, compact: Boolean, modifier: Modifier = Modifier) {
    val accent = LocalAccentColor.current
    val title = displayGameTitle(game)
    Box(
        modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.30f).compositeOverDark(), Color(0xFF211B24), Color(0xFF17151C))
                )
            )
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val p = Path().apply {
                moveTo(size.width * 0.71f, -4f)
                lineTo(size.width * 0.62f, size.height * 0.20f)
                lineTo(size.width * 0.76f, size.height * 0.29f)
                lineTo(size.width * 0.53f, size.height * 0.44f)
                lineTo(size.width * 0.63f, size.height * 0.53f)
                lineTo(size.width * 0.39f, size.height * 0.68f)
                lineTo(size.width * 0.46f, size.height * 0.77f)
                lineTo(size.width * 0.24f, size.height * 1.02f)
                moveTo(size.width * 0.62f, size.height * 0.20f)
                lineTo(size.width * 0.38f, size.height * 0.24f)
                lineTo(size.width * 0.24f, size.height * 0.37f)
                moveTo(size.width * 0.63f, size.height * 0.53f)
                lineTo(size.width * 0.87f, size.height * 0.56f)
                lineTo(size.width * 1.02f, size.height * 0.67f)
                moveTo(size.width * 0.39f, size.height * 0.68f)
                lineTo(size.width * 0.17f, size.height * 0.66f)
                lineTo(0f, size.height * 0.72f)
            }
            drawPath(p, accent.copy(alpha = 0.65f), style = Stroke(width = 1.5f))
        }
        if (compact) {
            Text(
                title.take(2).uppercase(),
                style = riftTitle(canvasSp(22f), 600, WidgetText),
                modifier = Modifier.align(Alignment.Center),
            )
        } else {
            Text(game.system.label.uppercase(), style = mono(canvasSp(10.5f), 500, Color(0xFFD5CBD2), 0.12f), modifier = Modifier.align(Alignment.TopStart).padding(canvasPx(12f)))
            Text(title.take(1).uppercase(), style = riftTitle(canvasSp(76f), 600, Color.White.copy(alpha = 0.12f)), modifier = Modifier.align(Alignment.TopStart).padding(start = canvasPx(12f), top = canvasPx(48f)))
            Text(title, style = riftTitle(canvasSp(22f), 600, WidgetText, 1.02f), modifier = Modifier.align(Alignment.BottomStart).padding(canvasPx(12f)), maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun Color.compositeOverDark(): Color {
    val a = alpha
    return Color(
        red = red * a + 0x1c / 255f * (1 - a),
        green = green * a + 0x18 / 255f * (1 - a),
        blue = blue * a + 0x20 / 255f * (1 - a),
        alpha = 1f,
    )
}
