package com.overclocked.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.overclocked.launcher.data.BackgroundTarget
import com.overclocked.launcher.data.BuiltInBackground
import com.overclocked.launcher.data.ControllerType
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.HomeBackground
import com.overclocked.launcher.data.HomePlacement
import com.overclocked.launcher.data.HomeWidget
import com.overclocked.launcher.data.InstalledApp
import com.overclocked.launcher.data.StockWallpapers
import com.overclocked.launcher.data.TileSize
import com.overclocked.launcher.data.gridRows
import com.overclocked.launcher.data.spanCols
import com.overclocked.launcher.data.tileSizeForCells
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.focusOutline
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val PickerEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val PickerSpring = CubicBezierEasing(0.2f, 0.9f, 0.3f, 1.12f)

private data class PickerKitEntry(
    val id: String,
    val name: String,
    val desc: String,
    val mini: String,
    val cat: String,
    val cols: Int,
    val rows: Int,
    val onHome: Boolean,
    val needsGame: Boolean = false,
    val needsApp: Boolean = false,
    val needsPhoto: Boolean = false,
    val needsGames: Boolean = false,
)

/**
 * Sally widgets-redesign picker. Categories, live home preview,
 * corner resize, wallpaper strip, and the add-widget drop.
 */
@Composable
@OptIn(ExperimentalComposeUiApi::class)
fun WidgetPickerRedesign(
    games: List<GameEntry>,
    apps: List<InstalledApp>,
    widgets: List<HomeWidget>,
    jumpBackInGame: GameEntry?,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    homeBackground: HomeBackground,
    controllerType: ControllerType,
    onBuiltInBackgroundSelected: (BuiltInBackground) -> Unit,
    onStockBackgroundSelected: (String, BackgroundTarget) -> Unit,
    onAddClock: (TileSize, HomePlacement) -> Unit,
    onPickPhoto: (TileSize, HomePlacement) -> Unit,
    onAddGame: (GameEntry, TileSize, HomePlacement) -> Unit,
    onAddHero: (GameEntry, TileSize, HomePlacement) -> Unit,
    onAddJumpBackIn: (TileSize, HomePlacement) -> Unit,
    onAddFavorites: (TileSize, HomePlacement) -> Unit,
    onAddApp: (InstalledApp, TileSize, HomePlacement) -> Unit,
    onAddPlaytime: (TileSize, HomePlacement) -> Unit,
    onAddGames: (TileSize, HomePlacement) -> Unit,
    onAddStorageStat: (TileSize, HomePlacement) -> Unit,
    onAddDriveModes: (TileSize, HomePlacement) -> Unit,
    onAddAchievementPoints: (TileSize, HomePlacement, String) -> Unit,
    onAddAchievementGame: (GameEntry, TileSize, HomePlacement, Boolean) -> Unit,
    onAddStorage: (TileSize, HomePlacement) -> Unit,
    onAddUpdates: (TileSize, HomePlacement) -> Unit,
    onAddBatteryForecast: (TileSize, HomePlacement) -> Unit,
    onAddTodaySession: (TileSize, HomePlacement) -> Unit,
    onAddThermals: (TileSize, HomePlacement) -> Unit,
    onAddQuickToggles: (TileSize, HomePlacement) -> Unit,
    onAddRecentCaptures: (TileSize, HomePlacement) -> Unit,
    onAddRaNextUnlock: (TileSize, HomePlacement, String) -> Unit,
    onAddUpNext: (List<String>, TileSize, HomePlacement) -> Unit,
    onAddPickForMe: (TileSize, HomePlacement) -> Unit,
    onAddFreeThisWeek: (TileSize, HomePlacement) -> Unit,
    onDismiss: () -> Unit,
    previewScreen: String = "picker",
    previewAnimate: Boolean = true,
    embedded: Boolean = false,
    previewSelectedId: String? = null,
) {
    val reduce = LocalReduceEffects.current || !previewAnimate
    val accent = LocalAccentColor.current
    val cats = listOf("All", "Games", "Device", "Achievements", "Media")
    val placed = widgets.map { it.type.name }.toSet()
    val catalog = listOf(
        PickerKitEntry("clock", "Clock", "Time and date, big enough to read across the room.", "Time and date", "Device", 4, 2, widgets.any { it.type.name == "CLOCK" }),
        PickerKitEntry("jump", "Jump Back In", "Your last game, one press from resuming where you left off.", "Resume your last game", "Games", 6, 2, widgets.any { it.type.name == "JUMP_BACK_IN" }),
        PickerKitEntry("favorites", "Favorites", "Your favorite games and apps on one shelf.", "Favorite games and apps", "Games", 6, 2, widgets.any { it.type.name == "FAVORITES" }),
        PickerKitEntry("playtime", "Most Played", "Your most-played games and apps, ranked, with this week at a glance.", "Your playtime, ranked", "Games", 6, 2, widgets.any { it.type.name == "PLAYTIME" }),
        PickerKitEntry("cluster-tune", "Cluster Tune", "Performance profiles for the cluster. Switch modes without opening settings.", "Performance profiles", "Device", 4, 2, widgets.any { it.type.name == "DRIVE_MODES" }),
        PickerKitEntry("hero", "Hero", "Feature a game with big art.", "Feature a game with big art", "Games", 6, 2, false, needsGame = true),
        PickerKitEntry("game", "Game", "Pin a game from your library, cover and all.", "Pin a game", "Games", 2, 2, false, needsGame = true),
        PickerKitEntry("app", "App", "Pin an installed app to your home screen.", "Pin an installed app", "Device", 3, 2, false, needsApp = true),
        PickerKitEntry("photo", "Photo", "A picture from your storage, framed on your home screen.", "A picture from your storage", "Media", 4, 2, false, needsPhoto = true),
        PickerKitEntry("games", "All games", "Your library rolling by: covers, heroes and the count.", "Browse your library", "Games", 4, 2, widgets.any { it.type.name == "STAT" && it.target == "games" }),
        PickerKitEntry("storage-stat", "Storage stat", "Free space at a glance, with the same warning before it fills.", "Free space at a glance", "Device", 2, 1, widgets.any { it.type.name == "STAT" && it.target == "storage" }),
        PickerKitEntry("storage", "Storage", "Internal and SD card space, with a warning before a card fills up.", "Internal storage and SD card", "Device", 6, 2, widgets.any { it.type.name == "STORAGE" }),
        PickerKitEntry("battery-forecast", "Battery forecast", "How long this charge lasts at your current draw.", "Remaining battery time", "Device", 3, 2, widgets.any { it.type.name == "BATTERY_FORECAST" }),
        PickerKitEntry("today", "Today", "Today's playtime against a daily goal you set with X.", "Daily playtime and goal", "Device", 3, 2, widgets.any { it.type.name == "TODAY_SESSION" }),
        PickerKitEntry("updates", "Updates", "Rift and emulator updates at a glance. Tap to check.", "Rift and emulator updates", "Device", 4, 2, widgets.any { it.type.name == "UPDATES" }),
        PickerKitEntry("thermals", "Thermals", "CPU, GPU and battery temps with throttling status and session peak.", "Temperatures and throttling", "Device", 4, 2, widgets.any { it.type.name == "THERMALS" }),
        PickerKitEntry("quick-toggles", "Quick toggles", "Performance profile, fan, radios and brightness, toggled in place.", "Performance, fan and radios", "Device", 6, 2, widgets.any { it.type.name == "QUICK_TOGGLES" }),
        PickerKitEntry("captures", "Recent captures", "Your latest screenshots and clips, one tap to open or share.", "Screenshots and clips", "Media", 6, 2, widgets.any { it.type.name == "RECENT_CAPTURES" }),
        PickerKitEntry("ach-points", "Achievement points", "RetroAchievements or Rift points, this week and lifetime.", "RetroAchievements and Rift points", "Achievements", 4, 2, widgets.count { it.type.name == "ACHIEVEMENT_POINTS" } >= 2),
        PickerKitEntry("ach-game", "Achievements", "Progress for one game.", "Progress for one game", "Achievements", 4, 2, false, needsGame = true),
        PickerKitEntry("ra-next", "Next unlock", "Your closest unlocks. RetroAchievements or Rift milestones.", "Your closest unlocks", "Achievements", 6, 2, widgets.count { it.type.name == "RA_NEXT_UNLOCK" } >= 2),
        PickerKitEntry("up-next", "Up next", "Your backlog queue. Pin up to 10 games to play next.", "Games to play next", "Games", 6, 2, widgets.any { it.type.name == "UP_NEXT" }, needsGames = true),
        PickerKitEntry("pick-for-me", "Pick for me", "Can't decide? One weighted-random pick from your library.", "Find something to play", "Games", 3, 2, widgets.any { it.type.name == "PICK_FOR_ME" }),
        PickerKitEntry("free-week", "Free this week", "Free-to-keep PC games from Overclocked Weekly x FreeGG.", "Free PC games", "Games", 6, 2, widgets.any { it.type.name == "FREE_THIS_WEEK" }),
    )
    var cat by remember { mutableIntStateOf(0) }
    var sel by remember { mutableStateOf(previewSelectedId ?: catalog.first().id) }
    var cols by remember { mutableIntStateOf(4) }
    var rows by remember { mutableIntStateOf(2) }
    var ghostCol by remember { mutableIntStateOf(0) }
    var ghostRow by remember { mutableIntStateOf(4) }
    var mode by remember { mutableStateOf(if (previewScreen == "resize") "resize" else "list") }
    var screen by remember { mutableStateOf(if (previewScreen == "wallpaper") "wallpaper" else if (previewScreen == "dropped") "home" else "picker") }
    var chooser by remember { mutableStateOf(false) }
    var chosenGame by remember { mutableStateOf(games.firstOrNull()) }
    var chosenApp by remember { mutableStateOf(apps.firstOrNull()) }
    var wallFocus by remember { mutableIntStateOf(0) }
    var wallType by remember { mutableIntStateOf(0) }
    val enter = remember { Animatable(if (reduce || previewScreen != "picker") 1f else 0f) }
    val wallRise = remember { Animatable(if (screen == "wallpaper") 1f else 0f) }
    val drop = remember { Animatable(if (previewScreen == "dropped") 1f else 0f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        if (!reduce) enter.animateTo(1f, tween(460, easing = PickerEase))
    }
    LaunchedEffect(screen) {
        if (screen == "wallpaper") wallRise.animateTo(1f, tween(if (reduce) 1 else 450, easing = PickerEase))
        else wallRise.animateTo(0f, tween(if (reduce) 1 else 450, easing = PickerEase))
    }
    val filtered = catalog.filter { cat == 0 || it.cat == cats[cat] }
    val entry = catalog.firstOrNull { it.id == sel } ?: filtered.firstOrNull() ?: catalog.first()
    val listState = rememberLazyListState()
    fun select(id: String) {
        val e = catalog.first { it.id == id }
        sel = id
        cols = e.cols
        rows = e.rows
        ghostCol = 0
        ghostRow = 4
        mode = "list"
    }
    LaunchedEffect(cat, filtered.map { it.id }) {
        if (filtered.none { it.id == sel }) filtered.firstOrNull()?.let { select(it.id) }
    }
    LaunchedEffect(sel, cat) {
        val index = filtered.indexOfFirst { it.id == sel }
        if (index >= 0) listState.animateScrollToItem(index)
    }
    fun placement() = HomePlacement(col = ghostCol, row = ghostRow, page = 0)
    fun size() = tileSizeForCells(cols, rows)
    fun commit() {
        if (entry.onHome) return
        val s = size()
        val p = placement()
        when (entry.id) {
            "clock" -> onAddClock(s, p)
            "jump" -> onAddJumpBackIn(s, p)
            "favorites" -> onAddFavorites(s, p)
            "playtime" -> onAddPlaytime(s, p)
            "cluster-tune" -> onAddDriveModes(s, p)
            "hero" -> chosenGame?.let { onAddHero(it, s, p) }
            "game" -> chosenGame?.let { onAddGame(it, s, p) }
            "app" -> chosenApp?.let { onAddApp(it, s, p) }
            "photo" -> onPickPhoto(s, p)
            "games" -> onAddGames(s, p)
            "storage-stat" -> onAddStorageStat(s, p)
            "storage" -> onAddStorage(s, p)
            "battery-forecast" -> onAddBatteryForecast(s, p)
            "today" -> onAddTodaySession(s, p)
            "updates" -> onAddUpdates(s, p)
            "thermals" -> onAddThermals(s, p)
            "quick-toggles" -> onAddQuickToggles(s, p)
            "captures" -> onAddRecentCaptures(s, p)
            "ach-points" -> onAddAchievementPoints(s, p, "")
            "ach-game" -> chosenGame?.let { onAddAchievementGame(it, s, p, false) }
            "ra-next" -> onAddRaNextUnlock(s, p, "")
            "up-next" -> onAddUpNext(games.take(4).map { it.id }, s, p)
            "pick-for-me" -> onAddPickForMe(s, p)
            "free-week" -> onAddFreeThisWeek(s, p)
        }
        onDismiss()
    }
    fun addWithDrop() {
        if (entry.onHome) return
        if (reduce) {
            commit(); return
        }
        screen = "adding"
        scope.launch {
            drop.snapTo(0f)
            drop.animateTo(1f, tween(900, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)))
            delay(80)
            commit()
        }
    }

    val body: @Composable () -> Unit = {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(HomeKit.Bg)
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (e.key) {
                        Key.ButtonB, Key.Escape -> {
                            when {
                                screen == "wallpaper" -> screen = "picker"
                                chooser -> chooser = false
                                mode == "resize" || mode == "move" -> mode = "list"
                                else -> onDismiss()
                            }
                            true
                        }
                        Key.ButtonL1 -> { cat = (cat + cats.size - 1) % cats.size; true }
                        Key.ButtonR1 -> { cat = (cat + 1) % cats.size; true }
                        Key.ButtonX -> { mode = if (mode == "resize") "list" else "resize"; true }
                        Key.ButtonY -> { screen = if (screen == "wallpaper") "picker" else "wallpaper"; true }
                        Key.DirectionUp -> {
                            if (mode == "resize") rows = (rows - 1).coerceAtLeast(1)
                            else if (mode == "move") ghostRow = (ghostRow - 1).coerceAtLeast(0)
                            else {
                                val i = filtered.indexOfFirst { it.id == sel }.coerceAtLeast(0)
                                if (i > 0) select(filtered[i - 1].id)
                            }
                            true
                        }
                        Key.DirectionDown -> {
                            if (mode == "resize") rows = (rows + 1).coerceAtMost(6 - ghostRow)
                            else if (mode == "move") ghostRow = (ghostRow + 1).coerceAtMost(6 - rows)
                            else {
                                val i = filtered.indexOfFirst { it.id == sel }.coerceAtLeast(0)
                                if (i < filtered.lastIndex) select(filtered[i + 1].id)
                            }
                            true
                        }
                        Key.DirectionLeft -> {
                            if (mode == "resize") cols = (cols - 1).coerceAtLeast(2)
                            else if (mode == "move") ghostCol = (ghostCol - 1).coerceAtLeast(0)
                            true
                        }
                        Key.DirectionRight -> {
                            if (mode == "resize") cols = (cols + 1).coerceAtMost(12 - ghostCol)
                            else if (mode == "move") ghostCol = (ghostCol + 1).coerceAtMost(12 - cols)
                            else mode = "move"
                            true
                        }
                        Key.ButtonA, Key.Enter -> {
                            when {
                                screen == "wallpaper" -> screen = "picker"
                                mode == "resize" -> mode = "list"
                                chooser -> chooser = false
                                entry.needsGame || entry.needsApp || entry.needsGames -> chooser = true
                                else -> addWithDrop()
                            }
                            true
                        }
                        else -> false
                    }
                }
        ) {
            val rise = (1f - enter.value) * 18f
            if (screen == "home" || screen == "adding" || previewScreen == "dropped") {
                HomeDropPreview(
                    games, jumpBackInGame, gameArtwork, gameHeroArtwork, widgets,
                    drop.value, entry, cols, rows, ghostCol, ghostRow,
                )
            }
            if (screen != "home" && previewScreen != "dropped") {
                Column(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = if (screen == "adding") 1f - drop.value else 1f }
                        .padding(horizontal = canvasPx(72f)),
                ) {
                    Spacer(Modifier.height(canvasPx(35f)))
                    Row(
                        Modifier.fillMaxWidth().height(canvasPx(76f)).graphicsLayer { translationY = rise; alpha = enter.value },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(if (chooser) "Pick a game" else "Add a widget", style = kitTitle(58f, 600))
                        Spacer(Modifier.width(canvasPx(26f)))
                        Text(if (chooser) "Choose what this widget shows." else "Every widget previews itself.", style = kitSans(21f, 400, HomeKit.Muted))
                    }
                    Row(
                        Modifier.fillMaxWidth().height(canvasPx(65f)).graphicsLayer { translationY = rise; alpha = enter.value },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(canvasPx(38f)),
                    ) {
                        cats.forEachIndexed { i, name ->
                            Column(Modifier.clickable { cat = i }.padding(bottom = canvasPx(8f))) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(name, style = kitTitle(26f, 500, if (cat == i) HomeKit.Text else HomeKit.Muted))
                                    if (i == 0) {
                                        Spacer(Modifier.width(canvasPx(9f)))
                                        Text("${catalog.size}", style = kitMono(16f, 400, HomeKit.Muted, 0f))
                                    }
                                }
                                Box(Modifier.padding(top = canvasPx(8f)).height(canvasPx(3f)).width(canvasPx(if (cat == i) 36f else 0f)).background(accent))
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Text("Wallpaper", style = kitTitle(26f, 500, HomeKit.Muted), modifier = Modifier.clickable { screen = "wallpaper" })
                    }
                    Row(Modifier.weight(1f).fillMaxWidth()) {
                        Column(Modifier.width(canvasPx(540f)).fillMaxHeight()) {
                            Row(Modifier.fillMaxWidth().padding(vertical = canvasPx(8f)), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(if (cat == 0) "ALL WIDGETS" else cats[cat].uppercase(), style = kitMono(16f))
                                Text("%02d / %02d".format(filtered.indexOfFirst { it.id == sel } + 1, filtered.size), style = kitMono(16f))
                            }
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .pointerInteropFilter { event ->
                                        if (event.action == android.view.MotionEvent.ACTION_MOVE ||
                                            event.action == android.view.MotionEvent.ACTION_SCROLL ||
                                            event.source and android.view.InputDevice.SOURCE_JOYSTICK != 0
                                        ) {
                                            val dy = event.getAxisValue(android.view.MotionEvent.AXIS_VSCROLL)
                                                .takeIf { it != 0f }
                                                ?: event.getAxisValue(android.view.MotionEvent.AXIS_Y)
                                            if (kotlin.math.abs(dy) > 0.35f) {
                                                scope.launch { listState.scrollBy(dy * 48f) }
                                            }
                                        }
                                        false
                                    },
                            ) {
                                itemsIndexed(filtered, key = { _, e -> e.id }) { _, e ->
                                    val selected = e.id == sel
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(canvasPx(82f))
                                            .graphicsLayer {
                                                alpha = enter.value
                                                translationY = (1f - enter.value) * 18f
                                            }
                                            .background(
                                                if (selected) Brush.horizontalGradient(listOf(accent.copy(alpha = 0.17f), accent.copy(alpha = 0.025f)))
                                                else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                            )
                                            .drawBehind {
                                                if (selected) drawRect(accent, topLeft = Offset(0f, size.height * 0.17f), size = androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height * 0.66f))
                                                drawRect(HomeKit.Line, topLeft = Offset(0f, size.height - 1f), size = androidx.compose.ui.geometry.Size(size.width, 1f))
                                            }
                                            .clickable { select(e.id) }
                                            .padding(horizontal = canvasPx(20f)),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(Modifier.size(canvasPx(34f)), contentAlignment = Alignment.Center) {
                                            Text(e.name.take(1), style = kitTitle(18f, 500, if (selected) accent else HomeKit.Muted))
                                        }
                                        Spacer(Modifier.width(canvasPx(18f)))
                                        Column(Modifier.weight(1f)) {
                                            Text(e.name, style = kitTitle(27f, 500, if (e.onHome) Color(0xFFAAA8B3) else HomeKit.Text), maxLines = 1)
                                            Text(e.mini, style = kitSans(16f, 400, HomeKit.Muted), maxLines = 1)
                                        }
                                        Text(if (e.onHome) "On home" else "${e.cols} × ${e.rows}", style = kitMono(16f, 400, HomeKit.Muted, 0f))
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.width(canvasPx(52f)))
                        Column(Modifier.weight(1f).fillMaxHeight()) {
                            Row(Modifier.fillMaxWidth().padding(vertical = canvasPx(8f)), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    if (mode == "resize") "PREVIEW · DRAG THE CORNER TO RESIZE" else if (mode == "move") "PLACEMENT · MOVE IT WHERE YOU WANT IT" else "PREVIEW · YOUR HOME SCREEN",
                                    style = kitMono(16f),
                                )
                                Text(if (mode == "resize") "RESIZING $cols × $rows" else "SIZE $cols × $rows", style = kitMono(16f, 500, if (mode == "resize") accent else HomeKit.Text, 0f))
                            }
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(canvasPx(666f))
                                    .clip(RoundedCornerShape(canvasPx(18f)))
                                    .background(Color(0xFF1A1420))
                                    .border(1.dp, HomeKit.Line, RoundedCornerShape(canvasPx(18f))),
                            ) {
                                PickerHomePreview(
                                    games, jumpBackInGame, gameArtwork, gameHeroArtwork, widgets,
                                    entry, cols, rows, ghostCol, ghostRow, mode == "resize",
                                )
                            }
                            Row(
                                Modifier.fillMaxWidth().height(canvasPx(66f)).padding(top = canvasPx(8f)),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(entry.name, style = kitTitle(29f, 500))
                                    Text(entry.desc, style = kitSans(18f, 400, HomeKit.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (entry.needsGame || entry.needsApp || entry.needsPhoto || entry.needsGames) {
                                    Text(
                                        when {
                                            entry.needsApp -> "Choose app"
                                            entry.needsPhoto -> "Choose photo"
                                            entry.needsGames -> "Choose games"
                                            else -> "Choose game"
                                        },
                                        style = kitSans(19f, 500, Color(0xFFD8D6DF)),
                                        modifier = Modifier.clickable { chooser = true }.padding(horizontal = canvasPx(16f)),
                                    )
                                }
                                Text(
                                    if (mode == "resize") "Done resizing" else "Resize",
                                    style = kitSans(19f, 500, Color(0xFFD8D6DF)),
                                    modifier = Modifier.clickable { mode = if (mode == "resize") "list" else "resize" }.padding(horizontal = canvasPx(16f)),
                                )
                                Box(
                                    Modifier
                                        .height(canvasPx(60f))
                                        .clip(RoundedCornerShape(canvasPx(10f)))
                                        .background(if (entry.onHome) Color(0xFF302E36) else accent)
                                        .clickable { if (!entry.onHome) addWithDrop() }
                                        .padding(horizontal = canvasPx(24f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(if (entry.onHome) "Already on home" else "Add widget", style = kitSans(21f, 700, if (entry.onHome) Color(0xFFAAA7B2) else Color(0xFF160D10)))
                                }
                            }
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().height(canvasPx(70f)),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(canvasPx(30f)),
                    ) {
                        Hint("D-pad", if (mode == "resize") "Resize" else "Browse widgets")
                        Hint("X", if (mode == "resize") "Done" else "Resize")
                        Hint("A", if (mode == "resize") "Done" else "Add widget")
                        Hint("B", if (mode == "resize") "Cancel resize" else "Back to home")
                        Hint("Y", "Wallpaper")
                        Spacer(Modifier.weight(1f))
                        Text("RIFT · HOME", style = kitMono(14f))
                    }
                }
            }
            if (screen == "wallpaper" || wallRise.value > 0.01f) {
                WallpaperStrip(
                    rise = wallRise.value,
                    wallType = wallType,
                    wallFocus = wallFocus,
                    onType = { wallType = it },
                    onFocus = { wallFocus = it },
                    onApplyColor = { onBuiltInBackgroundSelected(it) },
                    onApplyStock = { onStockBackgroundSelected(it, BackgroundTarget.BOTH) },
                    onBack = { screen = "picker" },
                )
            }
            if (chooser) {
                Box(Modifier.fillMaxSize().background(Color(0xCC121116)).clickable { chooser = false }, contentAlignment = Alignment.Center) {
                    Column(Modifier.width(canvasPx(640f)).clip(RoundedCornerShape(canvasPx(12f))).background(Color(0xFF1C1B21)).padding(canvasPx(24f))) {
                        Text(if (entry.needsApp) "Pick an app" else "Pick a game", style = kitTitle(29f, 500))
                        Spacer(Modifier.height(canvasPx(12f)))
                        if (entry.needsApp) {
                            apps.take(8).forEach { app ->
                                Text(app.label, style = kitSans(20f, 500), modifier = Modifier.fillMaxWidth().clickable { chosenApp = app; chooser = false }.padding(vertical = canvasPx(10f)))
                            }
                        } else {
                            games.take(8).forEach { game ->
                                Text(game.title, style = kitSans(20f, 500), modifier = Modifier.fillMaxWidth().clickable { chosenGame = game; chooser = false }.padding(vertical = canvasPx(10f)))
                            }
                        }
                    }
                }
            }
        }
    }
    if (embedded) body()
    else Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) { body() }
}

@Composable
private fun Hint(key: String, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(canvasPx(10f))) {
        Box(
            Modifier
                .height(canvasPx(30f))
                .border(1.5.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(if (key.length > 2) canvasPx(8f) else canvasPx(15f)))
                .padding(horizontal = canvasPx(8f)),
            contentAlignment = Alignment.Center,
        ) { Text(key, style = kitMono(14f, 500, Color(0xFFE4E2E9), 0f)) }
        Text(label, style = kitSans(16f, 400, Color(0xFFB9B6C2)))
    }
}

@Composable
private fun PickerHomePreview(
    games: List<GameEntry>,
    jump: GameEntry?,
    art: Map<String, String>,
    hero: Map<String, String>,
    widgets: List<HomeWidget>,
    entry: PickerKitEntry,
    cols: Int,
    rows: Int,
    ghostCol: Int,
    ghostRow: Int,
    resizing: Boolean,
) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(canvasPx(16f))) {
        val gap = canvasPx(8f)
        val cellW = (maxWidth - gap * 11) / 12
        val cellH = (maxHeight - gap * 5) / 6
        @Composable
        fun tileMod(c: Int, r: Int, w: Int, h: Int) = Modifier
            .offset { IntOffset(((cellW + gap) * c).roundToPx(), ((cellH + gap) * r).roundToPx()) }
            .size(cellW * w + gap * (w - 1), cellH * h + gap * (h - 1))
            .clip(RoundedCornerShape(canvasPx(14f)))
            .homeKitSurface()
            .border(1.dp, HomeKit.Line, RoundedCornerShape(canvasPx(14f)))
        val jumpArt = jump?.let { rememberArtworkBitmap(LocalContext.current, hero[it.id] ?: art[it.id], 480) }
        Box(tileMod(0, 0, 8, 2)) {
            KitJumpFace(8, 2, jump?.title ?: "Moonlight", "Steam / PC · GameNative", false, jumpArt, emptyList(), "Play")
        }
        Box(tileMod(8, 0, 4, 2)) {
            KitShelfFace("Also recent", null, games.take(4).map { it.title to rememberArtworkBitmap(LocalContext.current, art[it.id], 160) }, 4, 2, 4)
        }
        Box(tileMod(0, 2, 3, 2)) { KitAppFace(3, 2, "Steam", "App", null) }
        Box(tileMod(3, 2, 4, 2)) {
            KitGamesFace(4, 2, games.size.coerceAtLeast(54), games.take(4).map { rememberArtworkBitmap(LocalContext.current, art[it.id], 160) })
        }
        Box(tileMod(7, 2, 2, 2)) { KitBatteryFace(2, 2, 54, "~14h 12m left", false) }
        Box(tileMod(9, 2, 3, 2)) {
            val g = games.getOrNull(8) ?: games.firstOrNull()
            KitPickFace(3, 2, g?.title ?: "Deadpool", g?.system?.label ?: "Steam / PC", g?.let { rememberArtworkBitmap(LocalContext.current, art[it.id], 240) })
        }
        Box(tileMod(4, 4, 3, 2)) { KitTempsFace(3, 2, "51", "48", "28", "52", "No throttling", 0.5f, 0.48f, 0.28f, 0.52f) }
        Box(tileMod(9, 4, 3, 2)) { KitDriveFace(3, 2, "Balanced") }
        if (!entry.onHome) {
            Box(
                tileMod(ghostCol, ghostRow, cols, rows)
                    .border(canvasPx(3f), LocalAccentColor.current, RoundedCornerShape(canvasPx(14f))),
            ) {
                PickerGhostFace(entry.id, cols, rows, games, jump, art, hero)
                if (resizing) {
                    Box(
                        Modifier.align(Alignment.BottomEnd).padding(canvasPx(7f)).size(canvasPx(41f))
                            .clip(RoundedCornerShape(canvasPx(12f)))
                            .background(LocalAccentColor.current),
                    )
                    Text(
                        "$cols × $rows",
                        style = kitMono(16f, 500, Color.White, 0f),
                        modifier = Modifier.align(Alignment.TopCenter).offset(y = canvasPx(-22f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeDropPreview(
    games: List<GameEntry>,
    jump: GameEntry?,
    art: Map<String, String>,
    hero: Map<String, String>,
    widgets: List<HomeWidget>,
    t: Float,
    entry: PickerKitEntry,
    cols: Int,
    rows: Int,
    ghostCol: Int,
    ghostRow: Int,
) {
    val e = 1f - (1f - t) * (1f - t) * (1f - t)
    Box(Modifier.fillMaxSize().background(HomeKit.Bg)) {
        Column(Modifier.fillMaxSize().padding(canvasPx(64f))) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Rift  Home", style = kitTitle(34f, 600))
                Text("23:35   54%", style = kitMono(20f, 400, HomeKit.Text, 0f))
            }
            Spacer(Modifier.height(canvasPx(24f)))
            Box(Modifier.fillMaxSize()) {
                PickerHomePreview(
                    games, jump, art, hero, widgets,
                    entry,
                    cols, rows, ghostCol, ghostRow, false,
                )
            }
        }
        if (t < 1f) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .graphicsLayer {
                        translationY = -22f * kotlin.math.sin(Math.PI * t.coerceAtMost(0.8f) / 0.8f).toFloat()
                        scaleX = 1f + 0.03f * kotlin.math.sin(Math.PI * t).toFloat()
                        scaleY = scaleX
                    }
                    .size(canvasPx(280f), canvasPx(160f))
                    .border(canvasPx(3f), HomeKit.Accent, RoundedCornerShape(canvasPx(14f)))
                    .homeKitSurface(),
            ) {
                PickerGhostFace(entry.id, cols, rows, games, jump, art, hero)
            }
        }
    }
}

@Composable
private fun WallpaperStrip(
    rise: Float,
    wallType: Int,
    wallFocus: Int,
    onType: (Int) -> Unit,
    onFocus: (Int) -> Unit,
    onApplyColor: (BuiltInBackground) -> Unit,
    onApplyStock: (String) -> Unit,
    onBack: () -> Unit,
) {
    val catalog = StockWallpapers.catalog.value.ifEmpty {
        listOf(
            com.overclocked.launcher.data.StockWallpaper("night-city", "Night City", "night-city.gif"),
            com.overclocked.launcher.data.StockWallpaper("space-city", "Space City", "space-city.gif"),
            com.overclocked.launcher.data.StockWallpaper("cherry-blossom", "Cherry Blossom", "cherry-blossom.gif"),
            com.overclocked.launcher.data.StockWallpaper("mission-zero", "Mission Zero", "mission-zero.gif"),
            com.overclocked.launcher.data.StockWallpaper("lonely-knight", "Lonely Knight", "lonely-knight.gif"),
            com.overclocked.launcher.data.StockWallpaper("travel-mars", "Travel Mars", "travel-mars.gif"),
        )
    }
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(canvasPx(326f))
                .graphicsLayer { translationY = (1f - rise) * 360f }
                .background(Brush.verticalGradient(listOf(Color(0xE8121116), Color(0xFA121116))))
                .padding(horizontal = canvasPx(72f), vertical = canvasPx(24f)),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(canvasPx(32f))) {
                Text("Wallpaper", style = kitTitle(32f, 600))
                Text("Live wallpapers", style = kitSans(20f, 500, if (wallType == 0) HomeKit.Text else HomeKit.Muted), modifier = Modifier.clickable { onType(0) })
                Text("Colors", style = kitSans(20f, 500, if (wallType == 1) HomeKit.Text else HomeKit.Muted), modifier = Modifier.clickable { onType(1) })
                Spacer(Modifier.weight(1f))
                Text("Live wallpapers collected by Simon Vu", style = kitSans(17f, 400, HomeKit.Muted))
                Text("Back to widgets", style = kitSans(17f, 500, HomeKit.Text), modifier = Modifier.clickable(onClick = onBack))
            }
            Spacer(Modifier.height(canvasPx(20f)))
            Row(horizontalArrangement = Arrangement.spacedBy(canvasPx(24f))) {
                if (wallType == 0) {
                    catalog.take(6).forEachIndexed { i, w ->
                        Column(
                            Modifier
                                .width(canvasPx(276f))
                                .graphicsLayer { translationY = if (wallFocus == i) -5f else 0f }
                                .clickable { onFocus(i); onApplyStock(w.stockUri) },
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(canvasPx(155f))
                                    .clip(RoundedCornerShape(canvasPx(9f)))
                                    .border(if (wallFocus == i) 2.dp else 1.dp, if (wallFocus == i) HomeKit.Accent else HomeKit.Line, RoundedCornerShape(canvasPx(9f)))
                                    .background(Color(0xFF1C1B21)),
                            ) {
                                Text("LIVE", style = kitMono(13f, 500, Color.White, 0.08f), modifier = Modifier.padding(canvasPx(12f)))
                            }
                            Spacer(Modifier.height(canvasPx(12f)))
                            Text(w.label, style = kitTitle(21f, 500))
                            Text("Download", style = kitMono(14f, 400, HomeKit.Muted, 0f))
                        }
                    }
                } else {
                    BuiltInBackground.entries.take(5).forEachIndexed { i, c ->
                        Column(Modifier.width(canvasPx(276f)).clickable { onFocus(i); onApplyColor(c) }) {
                            Box(
                                Modifier.fillMaxWidth().height(canvasPx(155f)).clip(RoundedCornerShape(canvasPx(9f)))
                                    .background(Color(0xFF17181C))
                                    .border(if (wallFocus == i) 2.dp else 1.dp, if (wallFocus == i) HomeKit.Accent else HomeKit.Line, RoundedCornerShape(canvasPx(9f))),
                            )
                            Spacer(Modifier.height(canvasPx(12f)))
                            Text(c.name.lowercase().replaceFirstChar { it.uppercase() }, style = kitTitle(21f, 500))
                            Text("Color", style = kitMono(14f, 400, HomeKit.Muted, 0f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerGhostFace(
    id: String,
    cols: Int,
    rows: Int,
    games: List<GameEntry>,
    jump: GameEntry?,
    art: Map<String, String>,
    hero: Map<String, String>,
) {
    val context = LocalContext.current
    val game = jump ?: games.firstOrNull()
    val gameArt = game?.let { rememberArtworkBitmap(context, hero[it.id] ?: art[it.id], 320) }
    val cover0 = games.getOrNull(0)?.let { rememberArtworkBitmap(context, art[it.id], 160) }
    val cover1 = games.getOrNull(1)?.let { rememberArtworkBitmap(context, art[it.id], 160) }
    val cover2 = games.getOrNull(2)?.let { rememberArtworkBitmap(context, art[it.id], 160) }
    val cover3 = games.getOrNull(3)?.let { rememberArtworkBitmap(context, art[it.id], 160) }
    val covers = listOf(cover0, cover1, cover2, cover3)
    val shelf = games.take(4).mapIndexed { i, g -> g.title to covers[i] }
    when (id) {
        "clock" -> KitClockFace(cols, rows, "23:35", null, "Wednesday", "December 30, 2026")
        "jump" -> KitJumpFace(
            cols, rows, jump?.title ?: "Moonlight", "Android game", false, gameArt,
            games.take(4).mapIndexed { i, g -> Triple(g.title, g.system.label, covers[i]) },
            "Resume",
        )
        "favorites" -> KitShelfFace("Favorites", null, shelf, cols, rows, 4)
        "playtime" -> KitListFace("Most played", null, games.take(3).map { Triple(it.title, it.system.label, "") }, cols, rows)
        "cluster-tune" -> KitDriveFace(cols, rows, "Balanced")
        "hero" -> KitHeroFace(cols, rows, game?.title ?: "Hero", game?.system?.label ?: "Steam / PC", "", gameArt)
        "game" -> KitGameFace(cols, rows, game?.title ?: "Game", game?.system?.label ?: "", "", gameArt)
        "app" -> KitAppFace(cols, rows, "App", "Android", null)
        "photo" -> KitPhotoFace(null, "Photo", rows >= 2)
        "games" -> KitGamesFace(cols, rows, games.size.coerceAtLeast(1), covers)
        "storage-stat" -> KitStorageStatFace(cols, rows, "64", "128", 0.5f)
        "storage" -> KitListFace("Storage", null, listOf(Triple("Internal", "64 GB free", ""), Triple("SD card", "Not inserted", "")), cols, rows)
        "battery-forecast" -> KitBatteryFace(cols, rows, 75, "~8h left", false)
        "today" -> KitTodayFace(cols, rows, "1h 12m", "2h", 0.6f)
        "updates" -> KitUpdatesFace(cols, rows, 2, listOf(KitUpdateItem("Rift", "Update ready"), KitUpdateItem("Eden", "Up to date")))
        "thermals" -> KitTempsFace(cols, rows, "51", "48", "28", "52", "Normal", 0.5f, 0.4f, 0.3f, 0.5f)
        "quick-toggles" -> KitTogglesFace(cols, rows, listOf("Wi-Fi" to true, "Bluetooth" to false, "Fan" to true, "Performance" to true))
        "captures" -> KitPhotoFace(null, "Recent captures", true)
        "ach-points" -> KitPointsFace(cols, rows, "1,240", "860")
        "ach-game" -> KitAchievementsFace(cols, rows, game?.title ?: "Achievements", "12 / 40", 0.3f, gameArt)
        "ra-next" -> KitListFace("Next unlock", null, listOf(Triple("First boss", "Hades", "80%"), Triple("Collector", "Celeste", "60%")), cols, rows)
        "up-next" -> KitShelfFace("Up next", null, shelf, cols, rows, 4)
        "pick-for-me" -> KitPickFace(cols, rows, game?.title ?: "Pick for me", game?.system?.label ?: "", gameArt)
        "free-week" -> KitShelfFace("Free this week", null, listOf("Free game" to null, "Weekly pick" to null), cols, rows, 2)
        else -> KitListFace(id, null, emptyList(), cols, rows)
    }
}
