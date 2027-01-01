package com.overclocked.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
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
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.combinedClickable
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun GamesLibraryScreen(
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    emulatorLabelFor: (GameEntry) -> String,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    initialNav: LibraryNav = LibraryNav(),
    initialView: LibraryViewMode = LibraryViewMode.GRID,
    onViewChanged: (LibraryViewMode) -> Unit = {},
    onClose: () -> Unit,
    onLaunchGame: (GameEntry) -> Unit,
    onOpenOptions: (GameEntry) -> Unit,
    previewSettled: Boolean = false,
    previewMorph: Float? = null,
    previewMorphFromList: Boolean = false,
    previewExit: Float? = null,
    previewSortOpen: Boolean = false,
    previewSortT: Float? = null,
) {
    val inspection = LocalInspectionMode.current
    val settled = previewSettled || inspection
    val body: @Composable () -> Unit = {
        GamesLibraryBody(
            games, playtime, emulatorLabelFor, gameArtwork, gameHeroArtwork,
            initialNav, initialView, onViewChanged, onClose, onLaunchGame, onOpenOptions, settled,
            previewMorph, previewMorphFromList, previewExit, previewSortOpen, previewSortT,
        )
    }
    if (settled) body() else Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false, dismissOnClickOutside = false),
    ) { body() }
}

@OptIn(ExperimentalFoundationApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun GamesLibraryBody(
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    emulatorLabelFor: (GameEntry) -> String,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    initialNav: LibraryNav,
    initialView: LibraryViewMode,
    onViewChanged: (LibraryViewMode) -> Unit,
    onClose: () -> Unit,
    onLaunchGame: (GameEntry) -> Unit,
    onOpenOptions: (GameEntry) -> Unit,
    settled: Boolean,
    previewMorph: Float? = null,
    previewMorphFromList: Boolean = false,
    previewExit: Float? = null,
    previewSortOpen: Boolean = false,
    previewSortT: Float? = null,
) {
    val accent = LocalAccentColor.current
    val previewMotion = previewMorph != null || previewExit != null || previewSortT != null
    val reduce = widgetReduceMotion(settled) && !previewMotion
    var view by remember { mutableStateOf(initialView) }
    var sort by remember { mutableStateOf(LibrarySort.AZ) }
    var system by remember { mutableStateOf(initialNav.system) }
    var played by remember { mutableStateOf(initialNav.played) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var zone by remember { mutableStateOf("games") }
    var control by remember { mutableIntStateOf(0) }
    var sortOpen by remember { mutableStateOf(previewSortOpen) }
    var sortMounted by remember { mutableStateOf(previewSortOpen) }
    var startIndex by remember { mutableIntStateOf(0) }
    val morph = remember { Animatable(previewMorph ?: 1f) }
    var morphFromList by remember { mutableStateOf(if (previewMorph != null) previewMorphFromList else initialView == LibraryViewMode.LIST) }
    val root = remember { FocusRequester() }
    val enter = remember { Animatable(if ((reduce || previewMorph != null || previewSortT != null) && previewExit == null) 1f else 0f) }
    val leave = remember { Animatable(previewExit ?: 1f) }
    var leaving by remember { mutableStateOf(previewExit != null) }
    val sortAnim = remember { Animatable(previewSortT ?: if (previewSortOpen) 1f else 0f) }
    var morphArmed by remember { mutableStateOf(false) }
    fun requestClose() {
        if (leaving) return
        leaving = true
    }
    LaunchedEffect(view) {
        if (!morphArmed) {
            morphArmed = true
            morph.snapTo(previewMorph ?: 1f)
            return@LaunchedEffect
        }
        if (reduce) morph.snapTo(1f) else {
            morph.snapTo(0f)
            morph.animateTo(1f, tween(460, easing = WidgetEase))
        }
    }
    val enterShift = canvasPxValue(36f)
    val exitShift = canvasPxValue(28f)
    val sortShift = canvasPxValue(24f)
    val underlineH = canvasPxValue(3f)
    val rise20 = canvasPxValue(20f)
    val rise1 = canvasPxValue(1f)
    val bar3 = canvasPxValue(3f)
    LaunchedEffect(Unit) {
        if (previewExit == null && !reduce) enter.animateTo(1f, tween(360, easing = WidgetEase))
        else if (previewExit == null) enter.snapTo(1f)
        runCatching { root.requestFocus() }
    }
    LaunchedEffect(leaving) {
        if (!leaving || previewExit != null) return@LaunchedEffect
        if (reduce) {
            leave.animateTo(0f, tween(100, easing = WidgetEase))
        } else {
            leave.animateTo(0f, tween(220, easing = WidgetEase))
        }
        onClose()
    }
    LaunchedEffect(sortOpen, reduce) {
        if (previewSortT != null) {
            sortMounted = true
            sortAnim.snapTo(previewSortT)
            return@LaunchedEffect
        }
        if (sortOpen) {
            sortMounted = true
            sortAnim.animateTo(1f, tween(if (reduce) 100 else 240, easing = WidgetEase))
        } else if (sortMounted) {
            sortAnim.animateTo(0f, tween(if (reduce) 100 else 240, easing = WidgetEase))
            sortMounted = false
        }
    }
    val morphText = run {
        val t = morph.value
        when {
            previewMorph == null && t >= 0.999f -> 1f
            previewMorph == null && reduce -> 1f
            else -> {
                val ms = t * 460f
                if (ms <= 130f) 0f else WidgetEase.transform(((ms - 130f) / 300f).coerceIn(0f, 1f))
            }
        }
    }

    val systems = remember(games) {
        games.groupingBy { it.system }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
    }
    val filtered = remember(games, playtime, system, played, sort) {
        games.filter { g ->
            (system == null || g.system == system) && when (played) {
                PlayedFilter.ALL -> true
                PlayedFilter.PLAYED -> playedMinutes(g, playtime) > 0
                PlayedFilter.UNPLAYED -> playedMinutes(g, playtime) <= 0
            }
        }.sortedWith { a, b ->
            when (sort) {
                LibrarySort.RECENT -> {
                    val ar = playtime["game:${a.id}"]?.lastPlayedEpochMs ?: 0L
                    val br = playtime["game:${b.id}"]?.lastPlayedEpochMs ?: 0L
                    val aPlayed = playedMinutes(a, playtime) > 0
                    val bPlayed = playedMinutes(b, playtime) > 0
                    when {
                        aPlayed && bPlayed && ar != br -> br.compareTo(ar)
                        aPlayed != bPlayed -> if (aPlayed) -1 else 1
                        else -> displayGameTitle(a).lowercase().compareTo(displayGameTitle(b).lowercase())
                    }
                }
                LibrarySort.MOST_PLAYED -> {
                    val d = playedMinutes(b, playtime) - playedMinutes(a, playtime)
                    if (d != 0) d else displayGameTitle(a).lowercase().compareTo(displayGameTitle(b).lowercase())
                }
                LibrarySort.AZ -> displayGameTitle(a).lowercase().compareTo(displayGameTitle(b).lowercase())
            }
        }
    }
    if (selectedId == null || filtered.none { it.id == selectedId }) {
        selectedId = filtered.firstOrNull()?.id
    }
    val selectedIndex = filtered.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
    val selected = filtered.getOrNull(selectedIndex)
    val visibleCount = if (view == LibraryViewMode.GRID) 12 else 7
    fun ensureVisible() {
        if (filtered.isEmpty()) { startIndex = 0; return }
        if (view == LibraryViewMode.GRID) {
            val row = selectedIndex / 6
            var first = startIndex / 6
            if (row < first) first = row
            if (row > first + 1) first = row - 1
            val max = ((filtered.size + 5) / 6 - 2).coerceAtLeast(0)
            startIndex = first.coerceIn(0, max) * 6
        } else {
            if (selectedIndex < startIndex) startIndex = selectedIndex
            if (selectedIndex >= startIndex + visibleCount) startIndex = selectedIndex - visibleCount + 1
            startIndex = startIndex.coerceIn(0, (filtered.size - visibleCount).coerceAtLeast(0))
        }
    }
    ensureVisible()
    val visible = filtered.drop(startIndex).take(visibleCount)
    val letters = ('A'..'Z').toList()
    val available = filtered.map { gameLetter(it) }.toSet()

    fun cycleFilter(step: Int) {
        val vals = listOf<GameSystem?>(null) + systems
        val i = vals.indexOf(system).let { if (it < 0) 0 else it }
        system = vals[(i + step + vals.size) % vals.size]
        selectedId = games.filter { system == null || it.system == system }.let { list ->
            list.sortedBy { displayGameTitle(it).lowercase() }.firstOrNull()?.id
        }
        startIndex = 0
        zone = "games"
    }

    fun jump(letter: Char) {
        if (sort != LibrarySort.AZ) sort = LibrarySort.AZ
        val list = games.filter { g ->
            (system == null || g.system == system) && when (played) {
                PlayedFilter.ALL -> true
                PlayedFilter.PLAYED -> playedMinutes(g, playtime) > 0
                PlayedFilter.UNPLAYED -> playedMinutes(g, playtime) <= 0
            }
        }.sortedBy { displayGameTitle(it).lowercase() }
        val i = list.indexOfFirst { gameLetter(it) >= letter }.let { if (it < 0) list.lastIndex else it }
        if (i >= 0) {
            selectedId = list[i].id
            startIndex = if (view == LibraryViewMode.GRID) (i / 6) * 6 else i.coerceAtMost((list.size - 7).coerceAtLeast(0))
        }
        zone = "games"
    }

    fun handle(key: Key): Boolean {
        if (sortOpen) {
            when (key) {
                Key.ButtonB, Key.Back, Key.Escape, Key.ButtonY -> { sortOpen = false; return true }
                Key.DirectionUp -> { control = (control - 1).coerceAtLeast(0); return true }
                Key.DirectionDown -> { control = (control + 1).coerceAtMost(6); return true }
                Key.DirectionLeft -> { if (control in 3..5) control -= 3; return true }
                Key.DirectionRight -> { if (control in 0..2) control += 3; return true }
                Key.DirectionCenter, Key.Enter, Key.ButtonA -> {
                    when (control) {
                        0 -> sort = LibrarySort.RECENT
                        1 -> sort = LibrarySort.AZ
                        2 -> sort = LibrarySort.MOST_PLAYED
                        3 -> played = PlayedFilter.ALL
                        4 -> played = PlayedFilter.PLAYED
                        5 -> played = PlayedFilter.UNPLAYED
                        6 -> { played = PlayedFilter.ALL; system = null }
                    }
                    return true
                }
            }
            return true
        }
        when (key) {
            Key.ButtonL2 -> { cycleFilter(-1); return true }
            Key.ButtonR2 -> { cycleFilter(1); return true }
            Key.ButtonY -> { sortOpen = true; control = sort.ordinal; return true }
            Key.ButtonX -> { selected?.let(onOpenOptions); return true }
            Key.ButtonThumbRight -> {
                morphFromList = view == LibraryViewMode.LIST
                view = if (view == LibraryViewMode.GRID) LibraryViewMode.LIST else LibraryViewMode.GRID
                onViewChanged(view)
                return true
            }
            Key.ButtonB, Key.Back, Key.Escape -> {
                if (zone != "games") { zone = "games"; return true }
                requestClose(); return true
            }
            Key.DirectionCenter, Key.Enter, Key.ButtonA -> {
                when (zone) {
                    "games", "play" -> selected?.let(onLaunchGame)
                    "index" -> jump(letters.getOrElse(control) { 'A' })
                    "filters" -> {
                        val vals = listOf<GameSystem?>(null) + systems
                        system = vals.getOrNull(control)
                        selectedId = filtered.firstOrNull()?.id
                        startIndex = 0
                    }
                    "sort" -> sort = LibrarySort.entries[control.coerceIn(0, 2)]
                    "view" -> {
                        view = if (control == 0) LibraryViewMode.GRID else LibraryViewMode.LIST
                        onViewChanged(view)
                    }
                }
                return true
            }
        }
        if (zone == "games") {
            if (filtered.isEmpty()) {
                if (key == Key.DirectionUp) { zone = "filters"; control = 0 }
                return true
            }
            var next = selectedIndex
            when (key) {
                Key.DirectionLeft -> if (view == LibraryViewMode.GRID && selectedIndex % 6 != 0) next = selectedIndex - 1
                Key.DirectionRight -> {
                    if (view == LibraryViewMode.LIST || selectedIndex % 6 == 5 || selectedIndex == filtered.lastIndex) {
                        zone = "index"
                        control = ((selected?.let { gameLetter(it) } ?: 'A') - 'A').coerceIn(0, 25)
                        return true
                    }
                    next = selectedIndex + 1
                }
                Key.DirectionUp -> {
                    if (view == LibraryViewMode.GRID) {
                        if (selectedIndex < 6) { zone = "filters"; control = (listOf(null) + systems).indexOf(system).coerceAtLeast(0); return true }
                        next = selectedIndex - 6
                    } else {
                        if (selectedIndex == 0) { zone = "filters"; return true }
                        next = selectedIndex - 1
                    }
                }
                Key.DirectionDown -> {
                    if (view == LibraryViewMode.GRID) {
                        val lastRow = (filtered.size - 1) / 6
                        if (selectedIndex / 6 < lastRow) next = (selectedIndex + 6).coerceAtMost(filtered.lastIndex)
                        else { zone = "play"; return true }
                    } else next = (selectedIndex + 1).coerceAtMost(filtered.lastIndex)
                }
                else -> return false
            }
            selectedId = filtered.getOrNull(next)?.id
            return true
        }
        if (zone == "index") {
            when (key) {
                Key.DirectionLeft, Key.DirectionRight -> { zone = "games"; return true }
                Key.DirectionUp, Key.DirectionDown -> {
                    val step = if (key == Key.DirectionUp) -1 else 1
                    var k = control + step
                    while (k in 0..25) {
                        if (letters[k] in available) { control = k; break }
                        k += step
                    }
                    return true
                }
            }
        }
        if (zone == "filters") {
            val n = 1 + systems.size
            when (key) {
                Key.DirectionLeft -> { control = (control - 1).coerceAtLeast(0); return true }
                Key.DirectionRight -> { control = (control + 1).coerceAtMost(n - 1); return true }
                Key.DirectionDown -> { zone = "games"; return true }
                Key.DirectionUp -> { zone = "sort"; control = sort.ordinal; return true }
            }
        }
        if (zone == "sort" || zone == "view") {
            when (key) {
                Key.DirectionDown -> { zone = "filters"; return true }
                Key.DirectionLeft -> {
                    if (zone == "view" && control == 0) { zone = "sort"; control = 2 }
                    else control = (control - 1).coerceAtLeast(0)
                    return true
                }
                Key.DirectionRight -> {
                    if (zone == "sort" && control == 2) { zone = "view"; control = 0 }
                    else control = (control + 1).coerceAtMost(if (zone == "sort") 2 else 1)
                    return true
                }
            }
        }
        if (zone == "play" && key == Key.DirectionUp) { zone = "games"; return true }
        return key == Key.DirectionUp || key == Key.DirectionDown || key == Key.DirectionLeft || key == Key.DirectionRight
    }

    val summary = buildString {
        append(filtered.size)
        append(if (filtered.size == 1) " game · " else " games · ")
        append(system?.label ?: "every console")
        if (played != PlayedFilter.ALL) append(" · ${played.name.lowercase()}")
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(WidgetBg)
            .graphicsLayer {
                val shown = if (leaving) leave.value else enter.value
                alpha = shown
                translationX = when {
                    reduce -> 0f
                    leaving -> (1f - leave.value) * exitShift
                    else -> (1f - enter.value) * enterShift
                }
            }
            .focusRequester(root)
            .focusProperties { exit = { FocusRequester.Cancel } }
            .focusable()
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) false else handle(e.key)
            },
    ) {
        selected?.let { g ->
            val path = gameArtwork[g.id] ?: gameHeroArtwork[g.id]
            val bmp = rememberArtworkBitmap(LocalContext.current, path, 64)
            if (bmp != null) {
                Image(
                    bmp, null,
                    Modifier.fillMaxSize().graphicsLayer { alpha = 0.15f; scaleX = 1.15f; scaleY = 1.15f },
                    contentScale = ContentScale.Crop,
                )
            }
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x40121116), Color(0xCC121116), WidgetBg))))

        Row(
            Modifier
                .fillMaxWidth()
                .height(canvasPx(90f))
                .padding(horizontal = canvasPx(72f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("All games", style = riftTitle(canvasSp(48f), 600, WidgetText))
            Spacer(Modifier.width(canvasPx(28f)))
            Box(Modifier.width(canvasPx(1f)).height(canvasPx(42f)).background(WidgetLine))
            Spacer(Modifier.width(canvasPx(28f)))
            Text(summary, style = sans(canvasSp(19f), 500, WidgetMuted))
            Spacer(Modifier.weight(1f))
            Text("SORT", style = mono(canvasSp(12f), 500, WidgetMuted, 0.12f))
            Spacer(Modifier.width(canvasPx(16f)))
            listOf("Recent" to LibrarySort.RECENT, "A-Z" to LibrarySort.AZ, "Most played" to LibrarySort.MOST_PLAYED).forEachIndexed { i, (label, value) ->
                val on = sort == value
                val foc = zone == "sort" && control == i
                Text(
                    label,
                    style = sans(canvasSp(18f), 600, if (on || foc) WidgetText else WidgetMuted),
                    modifier = Modifier
                        .padding(horizontal = canvasPx(10f))
                        .drawBehind { if (on) drawLine(accent, Offset(0f, size.height), Offset(size.width, size.height), underlineH) }
                        .clickable { sort = value },
                )
            }
            Spacer(Modifier.width(canvasPx(24f)))
            Box(Modifier.width(canvasPx(1f)).height(canvasPx(30f)).background(WidgetLine))
            Spacer(Modifier.width(canvasPx(24f)))
            listOf("Grid" to LibraryViewMode.GRID, "List" to LibraryViewMode.LIST).forEachIndexed { i, (label, value) ->
                val on = view == value
                Text(
                    label,
                    style = sans(canvasSp(18f), 600, if (on) WidgetText else WidgetMuted),
                    modifier = Modifier
                        .padding(horizontal = canvasPx(10f))
                        .drawBehind { if (on) drawLine(accent, Offset(0f, size.height), Offset(size.width, size.height), underlineH) }
                        .clickable {
                            morphFromList = view == LibraryViewMode.LIST
                            view = value
                            onViewChanged(view)
                        },
                )
            }
        }

        Row(
            Modifier
                .padding(top = canvasPx(90f))
                .fillMaxWidth()
                .height(canvasPx(54f))
                .padding(horizontal = canvasPx(72f))
                .drawBehind {
                    drawLine(WidgetLine, Offset(0f, 0f), Offset(size.width, 0f), 1f)
                    drawLine(WidgetLine, Offset(0f, size.height), Offset(size.width, size.height), 1f)
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("LT", style = mono(canvasSp(12f), 500, WidgetMuted))
            Spacer(Modifier.width(canvasPx(20f)))
            val tabs = listOf(null to games.count { g ->
                when (played) {
                    PlayedFilter.ALL -> true
                    PlayedFilter.PLAYED -> playedMinutes(g, playtime) > 0
                    PlayedFilter.UNPLAYED -> playedMinutes(g, playtime) <= 0
                }
            }) + systems.map { sys ->
                sys to games.count { g ->
                    g.system == sys && when (played) {
                        PlayedFilter.ALL -> true
                        PlayedFilter.PLAYED -> playedMinutes(g, playtime) > 0
                        PlayedFilter.UNPLAYED -> playedMinutes(g, playtime) <= 0
                    }
                }
            }
            tabs.forEachIndexed { i, (sys, count) ->
                val on = system == sys
                val foc = zone == "filters" && control == i
                Row(
                    Modifier.padding(end = canvasPx(28f)).clickable {
                        system = sys; startIndex = 0; selectedId = null
                    },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (sys == null) "All" else sys.label, style = sans(canvasSp(19f), 600, if (on || foc) WidgetText else WidgetMuted))
                    Spacer(Modifier.width(canvasPx(8f)))
                    Text("$count", style = sans(canvasSp(15f), 500, if (on) accent else WidgetMuted))
                }
            }
            Spacer(Modifier.weight(1f))
            Text("RT", style = mono(canvasSp(12f), 500, WidgetMuted))
        }

        Box(
            Modifier
                .padding(start = canvasPx(72f), top = canvasPx(160f), end = canvasPx(120f))
                .width(canvasPx(1688f))
                .height(canvasPx(742f))
        ) {
            if (filtered.isEmpty()) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (games.isEmpty()) "No games yet. Link a games folder in the Game Library and they will show up here."
                        else "No games here yet. Choose another system or clear the filter.",
                        style = sans(canvasSp(22f), 500, WidgetMuted),
                        textAlign = TextAlign.Center,
                    )
                }
            } else if (view == LibraryViewMode.GRID) {
                visible.forEachIndexed { j, game ->
                    val col = j % 6
                    val row = j / 6
                    val focused = game.id == selectedId && zone == "games"
                    val appear = remember(game.id, view, startIndex) { Animatable(if (reduce) 1f else 0f) }
                    LaunchedEffect(game.id, view) {
                        if (morph.value < 0.999f) {
                            appear.snapTo(1f)
                            return@LaunchedEffect
                        }
                        if (!reduce) {
                            delay(40L + j * 28L)
                            appear.animateTo(1f, tween(340, easing = WidgetEase))
                        }
                    }
                    Column(
                        Modifier
                            .offset(canvasPx(col * (1688f / 6f)), canvasPx(row * 356f))
                            .width(canvasPx(250f))
                            .height(canvasPx(356f))
                            .graphicsLayer {
                                alpha = appear.value
                                translationY = if (reduce) 0f else (1f - appear.value) * rise20
                            }
                            .combinedClickable(
                                onClick = { selectedId = game.id; zone = "games"; onLaunchGame(game) },
                                onLongClick = { selectedId = game.id; onOpenOptions(game) },
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier
                                .padding(top = canvasPx(5f))
                                .size(canvasPx(176f), canvasPx(264f))
                                .graphicsLayer {
                                    alpha = if (morph.value < 0.999f) 0f else 1f
                                    if (focused) {
                                        translationY = -rise1
                                        scaleX = 1.035f; scaleY = 1.035f
                                    }
                                }
                                .clip(RoundedCornerShape(canvasPx(7f)))
                        ) {
                            LibraryCover(game, gameArtwork[game.id] ?: gameHeroArtwork[game.id], compact = false)
                        }
                        Text(
                            displayGameTitle(game),
                            style = sans(canvasSp(20f), 600, if (focused) WidgetText else Color(0xFFD7D5DF), 1.2f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .width(canvasPx(250f))
                                .padding(top = canvasPx(8f))
                                .graphicsLayer { alpha = morphText }
                                .then(if (focused && !reduce) Modifier.basicMarquee() else Modifier),
                        )
                        HqCompatBadge(game)
                        Text(
                            game.system.label.uppercase(),
                            style = mono(canvasSp(12f), 500, if (focused) accent else WidgetMuted, 0.10f),
                            modifier = Modifier.graphicsLayer { alpha = morphText },
                        )
                        if (focused) {
                            Box(Modifier.padding(top = canvasPx(4f)).width(canvasPx(80f)).height(canvasPx(3f)).background(accent))
                        }
                    }
                }
            } else {
                Row(Modifier.fillMaxWidth().height(canvasPx(34f)).padding(start = canvasPx(96f)).graphicsLayer { alpha = morphText }) {
                    Text("GAME", style = mono(canvasSp(12f), 500, WidgetMuted), modifier = Modifier.width(canvasPx(808f)))
                    Text("SYSTEM", style = mono(canvasSp(12f), 500, WidgetMuted), modifier = Modifier.width(canvasPx(220f)))
                    Text("PLAYTIME", style = mono(canvasSp(12f), 500, WidgetMuted), modifier = Modifier.width(canvasPx(150f)))
                    Text("LAST PLAYED", style = mono(canvasSp(12f), 500, WidgetMuted), modifier = Modifier.width(canvasPx(205f)))
                    Text("STATUS", style = mono(canvasSp(12f), 500, WidgetMuted))
                }
                visible.forEachIndexed { j, game ->
                    val focused = game.id == selectedId && zone == "games"
                    val minutes = playedMinutes(game, playtime)
                    val last = playtime["game:${game.id}"]?.lastPlayedEpochMs ?: 0L
                    val lastLabel = when {
                        minutes <= 0 -> "Never"
                        else -> {
                            val days = ((System.currentTimeMillis() - last) / 86_400_000L).toInt()
                            when {
                                days <= 0 -> "Today"
                                days == 1 -> "Yesterday"
                                else -> "$days days ago"
                            }
                        }
                    }
                    Row(
                        Modifier
                            .offset(y = canvasPx(38f + j * 100f))
                            .fillMaxWidth()
                            .height(canvasPx(100f))
                            .then(
                                if (focused) Modifier.background(
                                    Brush.horizontalGradient(listOf(accent.copy(alpha = 0.17f), accent.copy(alpha = 0.03f)))
                                ) else Modifier
                            )
                            .drawBehind {
                                drawLine(WidgetLine, Offset(0f, size.height), Offset(size.width, size.height), 1f)
                                if (focused) drawRect(accent, size = androidx.compose.ui.geometry.Size(bar3, size.height))
                            }
                            .combinedClickable(
                                onClick = { selectedId = game.id; zone = "games"; onLaunchGame(game) },
                                onLongClick = { selectedId = game.id; onOpenOptions(game) },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .padding(start = canvasPx(16f))
                                .size(canvasPx(53f), canvasPx(80f))
                                .graphicsLayer { alpha = if (morph.value < 0.999f) 0f else 1f }
                                .clip(RoundedCornerShape(canvasPx(4f)))
                        ) {
                            LibraryCover(game, gameArtwork[game.id] ?: gameHeroArtwork[game.id], compact = true)
                        }
                        Column(Modifier.padding(start = canvasPx(27f)).width(canvasPx(790f)).graphicsLayer { alpha = morphText }) {
                            Text(displayGameTitle(game), style = sans(canvasSp(22f), 600, WidgetText), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            originalFileName(game)?.let {
                                Text(it, style = sans(canvasSp(13f), 400, WidgetMuted), maxLines = 1)
                            }
                        }
                        Text(game.system.label, style = sans(canvasSp(18f), 500, Color(0xFFC4C1CE)), modifier = Modifier.width(canvasPx(220f)).graphicsLayer { alpha = morphText })
                        Text(if (minutes > 0) formatPlaytime(minutes) else "—", style = sans(canvasSp(18f), 500, WidgetText), modifier = Modifier.width(canvasPx(150f)).graphicsLayer { alpha = morphText })
                        Text(lastLabel, style = sans(canvasSp(18f), 500, WidgetMuted), modifier = Modifier.width(canvasPx(205f)).graphicsLayer { alpha = morphText })
                        Text(if (minutes > 0) "Played" else "Unplayed", style = sans(canvasSp(17f), 500, if (minutes > 0) accent else WidgetMuted), modifier = Modifier.graphicsLayer { alpha = morphText })
                    }
                }
            }
            if (morph.value < 0.999f) {
                val cell = 1688f / 6f
                visible.forEachIndexed { j, game ->
                    val stagger = (j.coerceAtMost(11) * 12f) / 460f
                    val local = ((morph.value - stagger) / (1f - stagger).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                    val gridX = (j % 6) * cell + 37f
                    val gridY = (j / 6) * 356f + 5f
                    val listX = 16f
                    val listY = 38f + j * 100f + 10f
                    val fromList = morphFromList
                    val toList = view == LibraryViewMode.LIST
                    val x = lerp(if (fromList) listX else gridX, if (toList) listX else gridX, local)
                    val y = lerp(if (fromList) listY else gridY, if (toList) listY else gridY, local)
                    val w = lerp(if (fromList) 53f else 176f, if (toList) 53f else 176f, local)
                    val h = lerp(if (fromList) 80f else 264f, if (toList) 80f else 264f, local)
                    Box(
                        Modifier
                            .offset(canvasPx(x), canvasPx(y))
                            .size(canvasPx(w), canvasPx(h))
                            .clip(RoundedCornerShape(canvasPx(7f))),
                    ) {
                        LibraryCover(game, gameArtwork[game.id] ?: gameHeroArtwork[game.id], compact = w < 90f)
                    }
                }
            }
        }

        Column(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = canvasPx(162f), end = canvasPx(40f))
                .width(canvasPx(70f))
                .height(canvasPx(732f)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            letters.forEachIndexed { i, letter ->
                val avail = letter in available
                val current = selected?.let { gameLetter(it) } == letter
                val foc = zone == "index" && control == i
                Text(
                    letter.toString(),
                    style = mono(canvasSp(14f), if (current) 700 else 500, when {
                        foc -> WidgetText
                        current -> accent
                        avail -> Color(0xFFBDB9C5)
                        else -> Color(0xFF625D68)
                    }),
                    modifier = Modifier
                        .clickable(enabled = avail) { jump(letter) }
                        .then(if (foc) Modifier.background(accent.copy(alpha = 0.20f)) else Modifier),
                )
            }
        }

        Row(
            Modifier
                .align(Alignment.BottomStart)
                .padding(bottom = canvasPx(64f))
                .fillMaxWidth()
                .height(canvasPx(108f))
                .padding(horizontal = canvasPx(72f))
                .drawBehind { drawLine(WidgetLine, Offset(0f, 0f), Offset(size.width, 0f), 1f) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selected != null) {
                Box(Modifier.size(canvasPx(54f), canvasPx(81f)).clip(RoundedCornerShape(canvasPx(5f)))) {
                    LibraryCover(selected, gameArtwork[selected.id] ?: gameHeroArtwork[selected.id], compact = false)
                }
                Spacer(Modifier.width(canvasPx(24f)))
                Column(Modifier.weight(1f)) {
                    val file = originalFileName(selected)
                    val hasArt = (gameArtwork[selected.id] ?: gameHeroArtwork[selected.id]) != null
                    Text(
                        buildString {
                            append(selected.system.label.uppercase())
                            append("  ·  ")
                            if (!hasArt && file != null) append("NO COVER ART · $file · X OPTIONS TO ADD ARTWORK")
                            else append(emulatorLabelFor(selected).uppercase())
                        },
                        style = mono(canvasSp(11f), 500, accent, 0.08f),
                        maxLines = 1,
                    )
                    Text(displayGameTitle(selected), style = riftTitle(canvasSp(30f), 600, WidgetText), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column(Modifier.padding(horizontal = canvasPx(32f))) {
                    Text("PLAYTIME", style = mono(canvasSp(11f), 500, WidgetMuted, 0.10f))
                    val m = playedMinutes(selected, playtime)
                    Text(if (m > 0) formatPlaytime(m) else "—", style = riftTitle(canvasSp(24f), 600, accent))
                }
                Column(Modifier.padding(end = canvasPx(16f))) {
                    Text("LAST PLAYED", style = mono(canvasSp(11f), 500, WidgetMuted, 0.10f))
                    val m = playedMinutes(selected, playtime)
                    val last = playtime["game:${selected.id}"]?.lastPlayedEpochMs ?: 0L
                    val label = if (m <= 0) "Never" else {
                        val days = ((System.currentTimeMillis() - last) / 86_400_000L).toInt()
                        when { days <= 0 -> "Today"; days == 1 -> "Yesterday"; else -> "$days days ago" }
                    }
                    Text(label, style = riftTitle(canvasSp(24f), 600, accent))
                }
                WidgetPrimaryButton(
                    label = "Play",
                    focusRequester = remember { FocusRequester() },
                    focused = zone == "play",
                    onFocused = { zone = "play" },
                    onClick = { onLaunchGame(selected) },
                    widthPx = 168f,
                    heightPx = 58f,
                    enabled = true,
                )
            }
        }

        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(canvasPx(64f))
                .background(WidgetBg)
                .drawBehind { drawLine(WidgetLine, Offset(0f, 0f), Offset(size.width, 0f), 1f) }
                .padding(horizontal = canvasPx(72f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(
                "A" to (if (zone == "index") "Jump" else "Play") to WidgetHintA,
                "X" to "Options" to WidgetHintX,
                "Y" to "Sort / filter" to WidgetHintY,
                "B" to "Back" to accent,
                "D-pad" to "Navigate" to null,
                "R3" to (if (view == LibraryViewMode.GRID) "List view" else "Grid view") to null,
            ).forEach { (pair, color) ->
                Text(pair.first, style = mono(canvasSp(13f), 700, color ?: WidgetMuted))
                Spacer(Modifier.width(canvasPx(8f)))
                Text(pair.second.uppercase(), style = mono(canvasSp(13f), 500, Color(0xFFC6C3CE), 0.04f))
                Spacer(Modifier.width(canvasPx(22f)))
            }
            Spacer(Modifier.weight(1f))
            Text(
                if (filtered.isEmpty()) "0 / 0" else "${selectedIndex + 1} / ${filtered.size}",
                style = mono(canvasSp(12f), 500, WidgetMuted),
            )
        }

        if (sortMounted) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = sortAnim.value }
                    .background(Color(0xBF0A090D))
                    .clickable { sortOpen = false },
            )
            Column(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = canvasPx(170f), end = canvasPx(72f))
                    .width(canvasPx(660f))
                    .graphicsLayer {
                        alpha = sortAnim.value
                        translationX = if (reduce) 0f else (1f - sortAnim.value) * sortShift
                    }
                    .background(WidgetBg)
                    .padding(canvasPx(32f)),
            ) {
                Text("Sort and filter", style = riftTitle(canvasSp(32f), 600, WidgetText))
                Spacer(Modifier.height(canvasPx(24f)))
                Row(horizontalArrangement = Arrangement.spacedBy(canvasPx(32f))) {
                    Column(Modifier.weight(1f)) {
                        Text("SORT", style = mono(canvasSp(12f), 500, WidgetMuted, 0.12f))
                        listOf("Recent", "A-Z", "Most played").forEachIndexed { i, label ->
                            SortOpt(label, control == i, sort.ordinal == i) { control = i; sort = LibrarySort.entries[i] }
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text("SHOW", style = mono(canvasSp(12f), 500, WidgetMuted, 0.12f))
                        listOf("All games", "Played", "Unplayed").forEachIndexed { i, label ->
                            SortOpt(label, control == i + 3, played.ordinal == i) { control = i + 3; played = PlayedFilter.entries[i] }
                        }
                    }
                }
                SortOpt("Reset filters", control == 6, false) {
                    played = PlayedFilter.ALL; system = null
                }
            }
        }
    }
}

@Composable
private fun SortOpt(label: String, focused: Boolean, selected: Boolean, onClick: () -> Unit) {
    val accent = LocalAccentColor.current
    Row(
        Modifier
            .fillMaxWidth()
            .height(canvasPx(53f))
            .then(
                if (focused) Modifier.background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.20f), Color.Transparent)))
                else Modifier
            )
            .drawBehind { drawLine(WidgetLine, Offset(0f, size.height), Offset(size.width, size.height), 1f) }
            .clickable(onClick = onClick)
            .padding(horizontal = canvasPx(16f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = sans(canvasSp(20f), 600, if (selected) accent else WidgetText))
        if (selected) Text("✓", style = sans(canvasSp(18f), 700, accent))
    }
}
