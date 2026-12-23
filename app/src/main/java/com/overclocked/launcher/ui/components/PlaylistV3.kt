package com.overclocked.launcher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameMetadata
import com.overclocked.launcher.data.Playlist
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.combinedClickable
import com.overclocked.launcher.ui.theme.focusOutline
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random
import kotlinx.coroutines.delay

/**
 * Playlist V3 (0.5.9, Chris's Dec 19 lock of mockup
 * rift-playlist-mockups V3): playlists as a magazine rack.
 * The browse surface ([PlaylistRack]) shows the selected
 * playlist as a "RIFT. MONTHLY" issue cover with the previous
 * issue peeking behind it and colored divider tabs on the
 * right edge; focusing a tab swaps the issue. Opening an
 * issue lands in the tabbed binder ([PlaylistBinder]): a
 * rail of playlist tabs merged into a contents page whose
 * grid opens games in Shelf Shift V2.
 *
 * Input contract (Chris's standing rule): LB/RB strictly
 * cycle the bottom dock and are never consumed here. Bug 4
 * (Dec 20, amending System Note 11): no D-pad/stick
 * tab-flip hijack anywhere — regular focus movement on
 * both surfaces, so left/right inside the binder moves
 * between games. Tabs change by focusing the tab/rail
 * items (focus selects the tab, one source of truth);
 * A opens, Y opens options, B backs out. The hints say so
 * in two places (the hints bar and the rail head line)
 * via the layout-aware ModalHints glyphs. Y on a
 * user-playlist tab opens rename/delete; Y on a binder
 * game opens its options menu.
 *
 * Droppable by design: everything playlist-shaped lives in
 * this file plus small wiring in PlaylistsSection /
 * LibraryScreen / MainActivity, so the Shelf/Console work
 * is untouched if these commits are dropped.
 *
 * Sizes are cqw-style units: unit = frame width / 100,
 * captured once at each BoxWithConstraints level (nested
 * scopes shadow the receiver, so maxWidth is copied into
 * plain vals before any deeper layout).
 */

/** Rift brand coral (Chris's Dec 19 color lock). */
private val PlaylistCoral = Color(0xFFE05A4E)
private val PlaylistCoralSoft = Color(0xFFE8B4AE)
private val PlaylistCoralBright = Color(0xFFFF9A8F)
private val PlaylistYellow = Color(0xFFF2D06B)

/**
 * Note 10 haze: the Console view's panel surface,
 * ConsoleShelfPicker's rgba(14,14,19,.92), reused behind
 * the rack and the binder so playlist text holds contrast
 * over any wallpaper.
 */
private val PlaylistHaze = Color(0xEB0E0E13)

/**
 * Note 14 panel surface: ShelfShiftDetail's ShelfPanelBg
 * (same rgba(14,14,19,.92)), so the binder page and the
 * Shelf Shift detail read as one continuous panel.
 */
private val PlaylistPanelBg = Color(0xEB0E0E13)

/** Solid twin of the haze for the binder backdrop base (ConsoleShelfDetail's ConsolePanelBg). */
private val PlaylistBackdropBg = Color(0xFF0E0E13)

/** User-playlist tab palette, cycled deterministically by index. */
private val UserTabPalette: List<Pair<Color, Color>> = listOf(
    Color(0xFFE60012) to Color.White,
    Color(0xFF5B8DEF) to Color.White,
    Color(0xFF57C785) to Color(0xFF0B2417),
    Color(0xFFF2D06B) to Color(0xFF241A08),
    Color(0xFFC258A0) to Color.White,
    Color(0xFFE8843C) to Color(0xFF241A08)
)

/**
 * Playtime lookup for one entry. Favorited apps ride in
 * Favorites as synthetic "app:<package>" GameEntry ids and
 * their playtime key is the id itself; games key as
 * "game:<id>". (PlaylistsSection's old lookup always
 * prefixed "game:", which silently zeroed favorited apps.)
 */
internal fun playlistPlaytimeEntry(playtime: Map<String, PlaytimeEntry>, game: GameEntry): PlaytimeEntry? =
    if (game.id.startsWith("app:")) playtime[game.id] else playtime["game:${game.id}"]

private fun playlistTotalMinutes(games: List<GameEntry>, playtime: Map<String, PlaytimeEntry>): Int =
    games.sumOf { playlistPlaytimeEntry(playtime, it)?.totalMinutes ?: 0 }

private fun playlistLastPlayedMs(games: List<GameEntry>, playtime: Map<String, PlaytimeEntry>): Long =
    games.maxOfOrNull { playlistPlaytimeEntry(playtime, it)?.lastPlayedEpochMs ?: 0L } ?: 0L

/** Issue number: total finished sessions across the playlist, at least 1. */
private fun playlistIssueNumber(games: List<GameEntry>, playtime: Map<String, PlaytimeEntry>): Int =
    games.sumOf { playlistPlaytimeEntry(playtime, it)?.sessions ?: 0 }.coerceAtLeast(1)

private fun issueLabel(games: List<GameEntry>, playtime: Map<String, PlaytimeEntry>): String =
    "№ %03d".format(Locale.US, playlistIssueNumber(games, playtime))

private fun issueShort(games: List<GameEntry>, playtime: Map<String, PlaytimeEntry>): String =
    "%03d".format(Locale.US, playlistIssueNumber(games, playtime))

/** Dateline: month/year of the latest play, else creation (user), else this month. */
private fun playlistDateline(games: List<GameEntry>, playtime: Map<String, PlaytimeEntry>, createdEpochMs: Long): String {
    val ms = playlistLastPlayedMs(games, playtime).takeIf { it > 0L }
        ?: createdEpochMs.takeIf { it > 0L }
        ?: System.currentTimeMillis()
    return SimpleDateFormat("MMMM yyyy", Locale.US).format(Date(ms)).uppercase(Locale.US)
}

/** "today" / "yesterday" / "Nd ago", or null when never played. */
private fun playlistLastPlayedShort(ms: Long): String? {
    if (ms <= 0L) return null
    val days = ((System.currentTimeMillis() - ms) / 86_400_000L).toInt()
    return when {
        days <= 0 -> "today"
        days == 1 -> "yesterday"
        else -> "${days}d ago"
    }
}

private fun playlistLastPlayedText(games: List<GameEntry>, playtime: Map<String, PlaytimeEntry>): String {
    val short = playlistLastPlayedShort(playlistLastPlayedMs(games, playtime))
    return if (short == null) "Never played" else "Last played $short"
}

/**
 * The cover's feature game: most-played (ties keep list
 * order), else the first game with art, else the first.
 */
private fun playlistFeatureGame(
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    gameMetadata: Map<String, GameMetadata> = emptyMap()
): GameEntry? {
    if (games.isEmpty()) return null
    val mostPlayed = games.maxByOrNull { playlistPlaytimeEntry(playtime, it)?.totalMinutes ?: 0 }
    if (mostPlayed != null && (playlistPlaytimeEntry(playtime, mostPlayed)?.totalMinutes ?: 0) > 0) return mostPlayed
    return games.firstOrNull { gameHeroArtwork[it.id] != null || gameArtwork[it.id] != null }
        ?: games.firstOrNull { gameMetadata[it.id]?.hasAnything == true }
        ?: games.first()
}

/** Tab (background, foreground) for a collection; [userIndex] cycles the palette. */
private fun playlistTabColors(collection: PlaylistCollection, userIndex: Int): Pair<Color, Color> = when (collection.key) {
    "favorites" -> PlaylistCoral to Color.White
    "surprise" -> Color(0xFF8B5CF6) to Color.White
    "most-played" -> Color(0xFFF2B04E) to Color(0xFF241A08)
    "continue" -> Color(0xFF3EC6B8) to Color(0xFF07211E)
    else -> UserTabPalette[((userIndex % UserTabPalette.size) + UserTabPalette.size) % UserTabPalette.size]
}

/**
 * Info-column description. Playlists store no description,
 * so the line is derived: auto-collections get a fixed
 * line, user playlists read as picked-by-you (deviation
 * from the mockup's authored copy, noted in the report).
 */
private fun playlistDescription(collection: PlaylistCollection): String = when (collection.key) {
    "favorites" -> "Your starred games & apps"
    "surprise" -> "One random game from your whole library"
    "continue" -> "Pick up where you left off"
    "most-played" -> "Your most-played games, ranked"
    else -> "${collection.games.size} games picked by you"
}

private fun collectionCreatedMs(collection: PlaylistCollection): Long =
    (collection as? PlaylistCollection.User)?.playlist?.createdEpochMs ?: 0L

private fun collectionIsAuto(collection: PlaylistCollection): Boolean =
    collection is PlaylistCollection.Auto

/** One rack tab: a collection, the Surprise action, or the New-playlist action. */
private sealed interface RackEntry {
    val key: String
    val title: String

    data class OfCollection(val collection: PlaylistCollection, val userIndex: Int) : RackEntry {
        override val key: String get() = collection.key
        override val title: String get() = collection.title
    }

    data object Surprise : RackEntry {
        override val key: String = "surprise"
        override val title: String = "Surprise me"
    }

    data object NewPlaylist : RackEntry {
        override val key: String = "new-playlist"
        override val title: String = "New playlist"
    }
}

private fun rackEntryGames(entry: RackEntry, allGames: List<GameEntry>): List<GameEntry> = when (entry) {
    is RackEntry.OfCollection -> entry.collection.games
    RackEntry.Surprise -> allGames
    RackEntry.NewPlaylist -> emptyList()
}

private fun rackEntryTabColors(entry: RackEntry): Pair<Color, Color> = when (entry) {
    is RackEntry.OfCollection -> playlistTabColors(entry.collection, entry.userIndex)
    RackEntry.Surprise -> Color(0xFF8B5CF6) to Color.White
    RackEntry.NewPlaylist -> Color(0xFF2A2933) to Color(0xFFE8E6EE)
}

private fun rackEntryIsAuto(entry: RackEntry): Boolean = when (entry) {
    is RackEntry.OfCollection -> collectionIsAuto(entry.collection)
    RackEntry.Surprise -> true
    RackEntry.NewPlaylist -> false
}

/**
 * The magazine rack: info column (29.5% of the frame),
 * the front issue with the previous issue peeking behind
 * it, and the divider-tab rail. Focusing a tab selects it
 * (the cover swaps); A / tap on the selected tab or the
 * cover opens the issue (Surprise launches a random game,
 * New opens the create dialog). B returns to the Console
 * view via [onBack].
 */
@Composable
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
fun PlaylistRack(
    favorites: PlaylistCollection.Auto,
    collections: List<PlaylistCollection>,
    allGames: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    gameMetadata: Map<String, GameMetadata>,
    userName: String,
    /** Key of the collection open in the binder, so the rack can follow binder tab changes. */
    selectedCollectionKey: String?,
    onOpenCollection: (PlaylistCollection) -> Unit,
    onSurprise: () -> Unit,
    onNewPlaylist: () -> Unit,
    onPlaylistOptions: (Playlist) -> Unit,
    onBack: () -> Unit,
    onRegisterEntryClaim: ((() -> Boolean)?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val entries = remember(favorites, collections) {
        buildList {
            add(RackEntry.OfCollection(favorites, -1))
            add(RackEntry.Surprise)
            var userIndex = 0
            collections.forEach { collection ->
                val idx = if (collection is PlaylistCollection.User) userIndex++ else -1
                add(RackEntry.OfCollection(collection, idx))
            }
            add(RackEntry.NewPlaylist)
        }
    }
    var selectedIndex by remember { mutableStateOf(0) }
    val safeSelectedIndex = selectedIndex.coerceIn(0, entries.lastIndex)
    val selected = entries[safeSelectedIndex]
    val peek = entries[(safeSelectedIndex - 1 + entries.size) % entries.size]
    val tabFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    val tabListState = rememberLazyListState()
    val motionReduced = rememberResumeMotionReduced()

    fun openEntry(entry: RackEntry) {
        when (entry) {
            is RackEntry.OfCollection -> onOpenCollection(entry.collection)
            RackEntry.Surprise -> onSurprise()
            RackEntry.NewPlaylist -> onNewPlaylist()
        }
    }

    fun selectEntry(index: Int) {
        if (index in entries.indices) selectedIndex = index
    }

    // R2 Bug 4 (Dec 20): verified entry claim. The #172
    // build fired one requestFocus 60ms after selection
    // change and swallowed the result — on first entry
    // the LazyColumn tabs had not attached yet, the claim
    // silently failed, and spatial search parked focus on
    // the magazine side (tabs unreachable until the
    // playlist was opened). The claim now retries until
    // the selected tab verifiably reports focus gain, and
    // the rack root is a focus group whose enter
    // redirects to the selected tab, so entering the rack
    // from the dock or header can never land on the
    // cover.
    var focusedTabKey by remember { mutableStateOf<String?>(null) }
    suspend fun claimSelectedTab(why: String) {
        val key = entries[safeSelectedIndex].key
        for (attempt in 0 until 24) {
            if (focusedTabKey == key) {
                com.overclocked.launcher.ui.components.RiftEditFocus.log(
                    "playlist rack claim $why -> $key ok after $attempt tries"
                )
                return
            }
            if (selectedCollectionKey != null) return
            runCatching { tabFocusRequesters[key]?.requestFocus() }
            delay(80)
        }
        com.overclocked.launcher.ui.components.RiftEditFocus.log(
            "playlist rack claim $why -> $key FAILED focused=$focusedTabKey"
        )
    }
    // Follow binder tab changes; when the binder closes
    // (key back to null) pull focus back onto the selected tab.
    LaunchedEffect(selectedCollectionKey, entries) {
        val idx = entries.indexOfFirst { it.key == selectedCollectionKey }
        if (idx >= 0) selectedIndex = idx
        if (selectedCollectionKey == null) {
            delay(80)
            claimSelectedTab("binder-close")
        }
    }
    LaunchedEffect(safeSelectedIndex) {
        runCatching { tabListState.animateScrollToItem(safeSelectedIndex) }
        // One source of truth — after any selection change
        // focus lands on the newly selected tab, so
        // selection, cover, and focus ring always agree.
        if (selectedCollectionKey == null) {
            delay(60)
            claimSelectedTab("selection")
        }
    }

    val claimEntry: () -> Boolean = {
        if (selectedCollectionKey != null) {
            false
        } else {
            val key = entries[safeSelectedIndex].key
            runCatching {
                tabFocusRequesters[key]?.requestFocus()
                true
            }.getOrDefault(false)
        }
    }
    val latestClaimEntry by rememberUpdatedState(claimEntry)
    DisposableEffect(Unit) {
        onRegisterEntryClaim { latestClaimEntry() }
        onDispose { onRegisterEntryClaim(null) }
    }

    BackHandler(enabled = selectedCollectionKey == null) { onBack() }

    // 0.6.0 dual screen: the selected issue's lineup on the bottom screen.
    run {
        val entryGames = rackEntryGames(selected, allGames)
        val entryDescription = when (val e = selected) {
            is RackEntry.OfCollection -> playlistDescription(e.collection)
            RackEntry.Surprise -> "One random game from your whole library"
            RackEntry.NewPlaylist -> "A group across systems"
        }
        val feature = playlistFeatureGame(entryGames, playtime, gameArtwork, gameHeroArtwork, gameMetadata)
        DualPlaylistRackScene(
            key = selected.key,
            title = selected.title,
            tag = "ISSUE " + issueShort(entryGames, playtime),
            description = entryDescription,
            games = entryGames.map { dualHeroFor(it, playtime, gameArtwork, gameHeroArtwork) },
            featureId = feature?.id,
            tint = rackEntryTabColors(selected).first.value.toLong(), // Color.value is 64-bit
            openLabel = when (selected) {
                RackEntry.Surprise -> "Surprise me"
                RackEntry.NewPlaylist -> "New playlist"
                else -> "Open binder"
            },
            onOpen = { openEntry(selected) },
            kind = when (selected) {
                RackEntry.Surprise -> "surprise"
                RackEntry.NewPlaylist -> "new"
                else -> "collection"
            },
        )
    }

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            // R2 Bug 4: entering the rack from the dock or
            // header lands on the selected tab, never the
            // magazine cover (which is not a control).
            .focusGroup()
            .focusProperties {
                enter = {
                    tabFocusRequesters[entries[safeSelectedIndex].key]
                        ?: androidx.compose.ui.focus.FocusRequester.Default
                }
            }
            .onPreviewKeyEvent { e ->
                val down = e.type == KeyEventType.KeyDown
                when {
                    // Bug 4: no DirectionLeft/Right branch —
                    // D-pad/stick left/right is regular focus
                    // movement (cover <-> tabs), and tabs
                    // change by focusing them (DividerTab's
                    // onFocused selects). Only Y/B are
                    // intercepted here.
                    down && e.key == Key.ButtonY && e.nativeKeyEvent.repeatCount == 0 -> {
                        val user = (selected as? RackEntry.OfCollection)?.collection as? PlaylistCollection.User
                        if (user != null) {
                            onPlaylistOptions(user.playlist)
                            true
                        } else false
                    }
                    down && e.key == Key.ButtonB -> {
                        if (selectedCollectionKey == null) {
                            onBack()
                            true
                        } else false
                    }
                    // LB/RB (ButtonL1/ButtonR1) are never
                    // consumed: they keep cycling the dock.
                    else -> false
                }
            }
    ) {
        val unit = maxWidth / 100f
        val frameWidth = maxWidth
        val frameHeight = maxHeight
        // Cover height: 26.4u wide at 3/4.05, capped so the
        // hints bar always clears the dock and the haze
        // panel's padding (Note 10) never crowds the cover.
        val coverHeight = minOf(unit * 35.64f, frameHeight - unit * 10.8f).coerceAtLeast(unit * 18f)
        val coverWidth = coverHeight * (3f / 4.05f)
        val peekWidth = coverWidth * (23.5f / 26.4f)
        val peekHeight = peekWidth * (4.05f / 3f)

        // Note 10: the Console view's hazed panel behind
        // the whole rack, so the info column, tab labels,
        // and hints hold contrast over any wallpaper. The
        // magazine/tabs composition sits on it unchanged.
        val hazeShape = com.overclocked.launcher.ui.theme.themeTileShape(unit * 2.4f)
        Box(
            Modifier
                .fillMaxSize()
                .clip(hazeShape)
                .background(PlaylistHaze)
                .border(1.dp, Color.White.copy(alpha = 0.10f), hazeShape)
        )
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = unit * 2.2f, vertical = unit * 1.8f)
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                RackInfoColumn(
                    entry = selected,
                    allGames = allGames,
                    playtime = playtime,
                    unit = unit,
                    modifier = Modifier
                        .width(frameWidth * 0.295f)
                        .fillMaxHeight()
                )
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    // Peek: the previous issue, behind and
                    // tilted, dimmed and desaturated.
                    Box(
                        Modifier
                            .offset(x = -(coverWidth * 0.52f), y = -(unit * 1.2f))
                            .graphicsLayer {
                                rotationZ = -4.5f
                                alpha = 0.62f
                            }
                    ) {
                        MagazineCover(
                            entry = peek,
                            allGames = allGames,
                            playtime = playtime,
                            gameArtwork = gameArtwork,
                            gameHeroArtwork = gameHeroArtwork,
                            gameMetadata = gameMetadata,
                            userName = userName,
                            front = false,
                            modifier = Modifier
                                .width(peekWidth)
                                .height(peekHeight)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (motionReduced) {
                            MagazineCover(
                                entry = selected,
                                allGames = allGames,
                                playtime = playtime,
                                gameArtwork = gameArtwork,
                                gameHeroArtwork = gameHeroArtwork,
                                gameMetadata = gameMetadata,
                                userName = userName,
                                front = true,
                                modifier = Modifier
                                    .width(coverWidth)
                                    .height(coverHeight)
                                    .combinedClickable(
                                        onClick = { openEntry(selected) },
                                        onLongClick = {
                                            val user = (selected as? RackEntry.OfCollection)?.collection as? PlaylistCollection.User
                                            if (user != null) onPlaylistOptions(user.playlist) else openEntry(selected)
                                        }
                                    )
                            )
                        } else {
                            Crossfade(targetState = selected, label = "rackCover") { entry ->
                                MagazineCover(
                                    entry = entry,
                                    allGames = allGames,
                                    playtime = playtime,
                                    gameArtwork = gameArtwork,
                                    gameHeroArtwork = gameHeroArtwork,
                                    gameMetadata = gameMetadata,
                                    userName = userName,
                                    front = true,
                                    modifier = Modifier
                                        .width(coverWidth)
                                        .height(coverHeight)
                                        .combinedClickable(
                                            onClick = { openEntry(entry) },
                                            onLongClick = {
                                                val user = (entry as? RackEntry.OfCollection)?.collection as? PlaylistCollection.User
                                                if (user != null) onPlaylistOptions(user.playlist) else openEntry(entry)
                                            }
                                        )
                                )
                            }
                        }
                        Column {
                            // Rail head hint (second D-pad
                            // hint spot): glyph + words — tabs
                            // are picked by focusing them
                            // (Bug 4), never a bumper action.
                            Row(
                                Modifier.padding(start = unit * 0.8f, bottom = unit * 0.7f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(unit * 0.6f)
                            ) {
                                HintGlyph("D-padUD", PlaylistCoralBright, size = unit * 2.4f, fontSp = unit.value * 1f)
                                Text(
                                    "Pick a tab",
                                    style = sans(unit.value * 1.15f, 700, OverclockedColors.TextMuted),
                                    maxLines = 1
                                )
                            }
                            LazyColumn(
                                state = tabListState,
                                modifier = Modifier.height(coverHeight),
                                verticalArrangement = Arrangement.spacedBy(unit * 0.45f),
                                contentPadding = PaddingValues(end = unit * 0.4f)
                            ) {
                                items(entries, key = { it.key }) { entry ->
                                    val index = entries.indexOf(entry)
                                    DividerTab(
                                        entry = entry,
                                        allGames = allGames,
                                        active = index == safeSelectedIndex,
                                        unit = unit,
                                        height = maxOf(coverHeight / entries.size, unit * 4.6f),
                                        focusRequester = tabFocusRequesters.getOrPut(entry.key) { FocusRequester() },
                                        onFocused = {
                                            focusedTabKey = entry.key
                                            selectEntry(index)
                                        },
                                        onClick = {
                                            if (index == safeSelectedIndex) openEntry(entry) else selectEntry(index)
                                        },
                                        onLongClick = {
                                            val user = (entry as? RackEntry.OfCollection)?.collection as? PlaylistCollection.User
                                            if (user != null) onPlaylistOptions(user.playlist) else openEntry(entry)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            ModalHints(
                listOf(
                    ControllerHint("D-pad", "Navigate", null),
                    ControllerHint("A", "Open issue", Color(0xFF57C785)),
                    ControllerHint("Y", "Options", Color(0xFFF2D38A)),
                    ControllerHint("B", "Back", OverclockedColors.Bad)
                ),
                Modifier.padding(top = unit * 0.6f)
            )
        }
    }
}

/** Left info column: eyebrow, name, description, stats, contents. */
@Composable
private fun RackInfoColumn(
    entry: RackEntry,
    allGames: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    unit: Dp,
    modifier: Modifier = Modifier
) {
    val u = unit.value
    val games = rackEntryGames(entry, allGames)
    val createdMs = (entry as? RackEntry.OfCollection)?.let { collectionCreatedMs(it.collection) } ?: 0L
    val totalMinutes = playlistTotalMinutes(games, playtime)
    val description = when (entry) {
        is RackEntry.OfCollection -> playlistDescription(entry.collection)
        RackEntry.Surprise -> "One random game from your whole library"
        RackEntry.NewPlaylist -> "A group across systems"
    }
    Column(modifier.padding(end = unit * 1.6f)) {
        Text(
            "PLAYLISTS · ISSUE ${issueShort(games, playtime)}" + if (rackEntryIsAuto(entry)) " · AUTO" else "",
            style = mono(u * 1.25f, 800, PlaylistCoralSoft, spacingEm = 0.32f / 1.25f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(unit * 0.9f))
        Text(
            entry.title,
            style = riftTitle(u * 4.3f, 800, OverclockedColors.TextPrimary, lineHeight = 1.02f),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(unit * 0.9f))
        Text(
            description,
            style = sans(u * 1.55f, 500, OverclockedColors.TextMuted, lineHeight = 1.35f),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(unit * 2f))
        Row(horizontalArrangement = Arrangement.spacedBy(unit * 2.2f)) {
            RackStat("GAMES", games.size.toString(), unit)
            RackStat("TOTAL TIME", formatPlaytime(totalMinutes), unit)
            RackStat(
                "LAST PLAYED",
                playlistLastPlayedShort(playlistLastPlayedMs(games, playtime)) ?: "Never",
                unit
            )
        }
        Spacer(Modifier.weight(1f))
        Text(
            "CONTENTS",
            style = mono(u * 1.05f, 800, OverclockedColors.TextMuted, spacingEm = 0.24f),
            maxLines = 1
        )
        Spacer(Modifier.height(unit * 0.8f))
        if (games.isEmpty()) {
            Text(
                when (entry) {
                    RackEntry.NewPlaylist -> "Name it and start adding games."
                    else -> "Nothing here yet."
                },
                style = sans(u * 1.3f, 500, OverclockedColors.TextMuted),
                maxLines = 2
            )
        } else {
            games.take(4).forEachIndexed { index, game ->
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(unit * 0.8f)
                ) {
                    Text(
                        "%02d".format(Locale.US, index + 1),
                        style = mono(u * 1.25f, 800, PlaylistCoral),
                        maxLines = 1
                    )
                    Text(
                        game.title,
                        style = sans(u * 1.35f, 600, OverclockedColors.TextPrimary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Canvas(
                        Modifier
                            .weight(1f)
                            .height(unit * 0.35f)
                    ) {
                        drawLine(
                            color = Color.White.copy(alpha = 0.35f),
                            start = Offset(0f, size.height * 0.72f),
                            end = Offset(size.width, size.height * 0.72f),
                            strokeWidth = 1.6f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.2f, 3.4f))
                        )
                    }
                    Text(
                        "p.${(index + 1) * 2}",
                        style = mono(u * 1.15f, 600, OverclockedColors.TextMuted),
                        maxLines = 1
                    )
                }
                Spacer(Modifier.height(unit * 0.55f))
            }
        }
        Spacer(Modifier.height(unit * 0.6f))
        Text(
            "${issueLabel(games, playtime)} · ${playlistDateline(games, playtime, createdMs)}",
            style = mono(u * 1f, 600, OverclockedColors.TextMuted, spacingEm = 0.14f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RackStat(label: String, value: String, unit: Dp) {
    Column {
        Text(
            label,
            style = mono(unit.value * 0.95f, 800, OverclockedColors.TextMuted, spacingEm = 0.2f),
            maxLines = 1
        )
        Spacer(Modifier.height(unit * 0.35f))
        Text(
            value,
            style = sans(unit.value * 1.9f, 800, OverclockedColors.TextPrimary),
            maxLines = 1
        )
    }
}

/** The 16-point PLUS! starburst outline (mockup percent coordinates). */
private val StarburstShape = GenericShape { size, _ ->
    val points = listOf(
        100f to 50f, 86.7f to 59.8f, 93.3f to 75f, 76.9f to 76.9f,
        75f to 93.3f, 59.8f to 86.7f, 50f to 100f, 40.2f to 86.7f,
        25f to 93.3f, 23.1f to 76.9f, 6.7f to 75f, 13.3f to 59.8f,
        0f to 50f, 13.3f to 40.2f, 6.7f to 25f, 23.1f to 23.1f,
        25f to 6.7f, 40.2f to 13.3f, 50f to 0f, 59.8f to 13.3f,
        75f to 6.7f, 76.9f to 23.1f, 93.3f to 25f, 86.7f to 40.2f
    )
    moveTo(size.width * points[0].first / 100f, size.height * points[0].second / 100f)
    points.drop(1).forEach { (x, y) -> lineTo(size.width * x / 100f, size.height * y / 100f) }
    close()
}

/**
 * One magazine issue cover. The front issue carries the
 * PLUS! starburst and the subscriber label; the peek issue
 * is the same cover without them, at a smaller title size.
 */
@Composable
private fun MagazineCover(
    entry: RackEntry,
    allGames: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    gameMetadata: Map<String, GameMetadata>,
    userName: String,
    front: Boolean,
    modifier: Modifier = Modifier
) {
    // Cover-local unit: the mockup sizes the cover at
    // 26.4 frame-units wide, so cu = width / 26.4 keeps
    // every internal size proportional when the frame
    // height caps the cover below its design width.
    BoxWithConstraints(modifier) {
    val cu = maxWidth / 26.4f
    val u = cu.value
    val context = LocalContext.current
    val games = rackEntryGames(entry, allGames)
    val createdMs = (entry as? RackEntry.OfCollection)?.let { collectionCreatedMs(it.collection) } ?: 0L
    val feature = playlistFeatureGame(games, playtime, gameArtwork, gameHeroArtwork, gameMetadata)
    val featureArt = rememberArtworkBitmap(
        context,
        feature?.let { gameHeroArtwork[it.id] ?: gameArtwork[it.id] },
        maxDim = 1200
    )
    val coverLines = games.filter { it.id != feature?.id }.take(3)
    val totalMinutes = playlistTotalMinutes(games, playtime)
    val coverShape = RoundedCornerShape(cu * 0.45f)
    val tabColors = rackEntryTabColors(entry)

    Box(
        Modifier
            .fillMaxSize()
            .clip(coverShape)
            .background(Color(0xFF101016))
            .border(1.dp, Color.White.copy(alpha = 0.14f), coverShape)
    ) {
        // Hero art (hero slot, else box art), cropped.
        if (featureArt != null) {
            Image(
                bitmap = featureArt,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = if (front) null else ColorFilter.colorMatrix(
                    ColorMatrix().apply { setToSaturation(0.85f) }
                ),
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.linearGradient(listOf(tabColors.first.copy(alpha = 0.55f), Color(0xFF101016))))
            )
            Text(
                entry.title.firstOrNull()?.uppercase() ?: "?",
                style = riftTitle(u * 10f, 900, Color.White.copy(alpha = 0.35f)),
                modifier = Modifier.align(Alignment.Center)
            )
        }
        if (!front) {
            // Peek brightness .82, over the desaturated art.
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f)))
        }
        // Shade: dark top and bottom, clear middle.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0xDB08080C),
                        0.34f to Color.Transparent,
                        0.48f to Color.Transparent,
                        1f to Color(0xED08080C)
                    )
                )
        )
        // Spine roll on the left edge.
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .width(cu * 1.5f)
                .fillMaxHeight()
                .background(
                    Brush.horizontalGradient(
                        0f to Color.Black.copy(alpha = 0.72f),
                        0.34f to Color.Black.copy(alpha = 0.34f),
                        0.58f to Color.White.copy(alpha = 0.22f),
                        0.78f to Color.White.copy(alpha = 0.05f),
                        1f to Color.Transparent
                    )
                )
        )
        // Page stack along the bottom edge.
        PageStackStrip(
            unit = cu,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(cu * 0.5f)
        )

        Column(
            Modifier
                .fillMaxSize()
                .padding(start = cu * 1.9f, end = cu * 1.2f, top = cu * 1.5f, bottom = cu * 1.1f)
        ) {
            // Masthead.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column {
                    Row {
                        Text(
                            "RIFT",
                            style = riftTitle(u * 2.5f, 900, Color.White).copy(letterSpacing = (0.34f / 2.5f).em),
                            maxLines = 1
                        )
                        Text(
                            ".",
                            style = riftTitle(u * 2.5f, 900, PlaylistCoral),
                            maxLines = 1
                        )
                    }
                    Text(
                        "MONTHLY",
                        style = sans(u * 1.02f, 800, PlaylistCoralBright).copy(letterSpacing = (0.62f / 1.02f).em),
                        maxLines = 1
                    )
                }
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "ISSUE ${issueShort(games, playtime)}",
                        style = mono(u * 1.05f, 800, Color.White, spacingEm = 0.12f),
                        maxLines = 1
                    )
                    Text(
                        playlistDateline(games, playtime, createdMs),
                        style = mono(u * 0.95f, 600, Color.White.copy(alpha = 0.85f), spacingEm = 0.1f),
                        maxLines = 1
                    )
                    Text(
                        "FREE WITH RIFT",
                        style = sans(u * 0.95f, 900, PlaylistYellow).copy(letterSpacing = (0.14f / 0.95f).em),
                        maxLines = 1
                    )
                }
            }

            Spacer(Modifier.height(cu * 1.6f))
            Text(
                when (entry) {
                    RackEntry.Surprise -> "MYSTERY ISSUE"
                    RackEntry.NewPlaylist -> "NEW PLAYLIST"
                    is RackEntry.OfCollection -> entry.title.uppercase(Locale.US)
                },
                style = riftTitle(
                    u * if (front) 3.85f else 3.71f, 900, Color.White, lineHeight = 0.98f
                ).copy(shadow = Shadow(Color.Black.copy(alpha = 0.65f), Offset(0f, 3f), 8f)),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.weight(1f))

            // Cover lines.
            if (games.isEmpty()) {
                Text(
                    "INSIDE: NOTHING YET",
                    style = sans(u * 1.45f, 900, PlaylistCoralBright).copy(letterSpacing = (0.18f / 1.45f).em),
                    maxLines = 1
                )
                Text(
                    when (entry) {
                        RackEntry.NewPlaylist -> "Name it and start adding games"
                        else -> "Add games and they will make the cover"
                    },
                    style = sans(u * 1.25f, 600, Color.White.copy(alpha = 0.88f)),
                    maxLines = 2
                )
            } else {
                Text(
                    "INSIDE:",
                    style = sans(u * 1.2f, 900, PlaylistCoralBright).copy(letterSpacing = (0.3f / 1.2f).em),
                    maxLines = 1
                )
                Spacer(Modifier.height(cu * 0.35f))
                val lines = when (entry) {
                    RackEntry.Surprise -> listOf("One random game", "From your whole library", "No peeking")
                    else -> coverLines.map { it.title }
                }
                lines.forEachIndexed { index, line ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "▸ ",
                            style = sans(u * 1.3f, 900, PlaylistCoral),
                            maxLines = 1
                        )
                        Text(
                            line,
                            style = if (index == 0) {
                                sans(u * 1.45f, 800, PlaylistYellow)
                            } else {
                                sans(u * 1.3f, 700, Color.White)
                            }.copy(shadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 2f), 5f)),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(Modifier.height(cu * 1.2f))
            // Bottom strip: mini covers, subscriber label, barcode.
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(cu * 0.55f)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(cu * 0.3f)) {
                    coverLines.take(3).forEachIndexed { index, game ->
                        MiniCover(
                            game = game,
                            gameArtwork = gameArtwork,
                            gameHeroArtwork = gameHeroArtwork,
                            unit = cu,
                            rotation = if (index % 2 == 0) -3f else 2.4f
                        )
                    }
                }
                if (front) {
                    SubscriberLabel(
                        userName = userName,
                        count = games.size,
                        totalMinutes = totalMinutes,
                        unit = cu
                    )
                }
                Spacer(Modifier.weight(1f))
                BarcodeSticker(
                    count = games.size,
                    seed = playlistIssueNumber(games, playtime) * 31 + games.size,
                    unit = cu
                )
            }
        }

        // PLUS! starburst, front issue only.
        if (front && games.size > 4) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = cu * 6.4f, end = cu * 1.1f)
                    .size(cu * 6.6f)
                    .graphicsLayer { rotationZ = 10f }
                    .background(PlaylistYellow, StarburstShape),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "PLUS!",
                        style = sans(u * 1.25f, 900, Color(0xFF241A08)),
                        maxLines = 1
                    )
                    Text(
                        "${games.size - 4} MORE",
                        style = sans(u * 1.05f, 900, Color(0xFF241A08)),
                        maxLines = 1
                    )
                    Text(
                        "INSIDE",
                        style = sans(u * 0.85f, 800, Color(0xFF241A08)).copy(letterSpacing = (0.16f / 0.85f).em),
                        maxLines = 1
                    )
                }
            }
        }
    }
}
    }
/** Bottom page-stack: repeating pale page bands. */
@Composable
private fun PageStackStrip(unit: Dp, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    Canvas(modifier) {
        val band = with(density) { (unit * 0.12f).toPx() }.coerceAtLeast(1f)
        var x = 0f
        var pale = true
        while (x < size.width) {
            drawRect(
                color = (if (pale) Color(0xFFE8E4DA) else Color(0xFF8F8B83)).copy(alpha = 0.45f),
                topLeft = Offset(x, 0f),
                size = androidx.compose.ui.geometry.Size(band, size.height)
            )
            x += band
            pale = !pale
        }
    }
}

/** One mini cover in the bottom strip. */
@Composable
private fun MiniCover(
    game: GameEntry,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    unit: Dp,
    rotation: Float
) {
    val context = LocalContext.current
    val art = rememberArtworkBitmap(context, gameArtwork[game.id] ?: gameHeroArtwork[game.id], maxDim = 256)
    Box(
        Modifier
            .width(unit * 3f)
            .aspectRatio(3f / 4.1f)
            .graphicsLayer { rotationZ = rotation }
            .clip(RoundedCornerShape(unit * 0.18f))
            .background(Color(0xFF1C1B21))
            .border(unit * 0.22f, Color.White, RoundedCornerShape(unit * 0.18f)),
        contentAlignment = Alignment.Center
    ) {
        if (art != null) {
            Image(
                bitmap = art,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                game.title.firstOrNull()?.uppercase() ?: "?",
                style = riftTitle(unit.value * 1.3f, 800, Color.White.copy(alpha = 0.7f)),
                maxLines = 1
            )
        }
    }
}

/** Front-cover subscriber label with the coral star stamp. */
@Composable
private fun SubscriberLabel(userName: String, count: Int, totalMinutes: Int, unit: Dp) {
    val u = unit.value
    Box(
        Modifier
            .width(unit * 6.5f)
            .graphicsLayer { rotationZ = -1.6f }
            .clip(RoundedCornerShape(unit * 0.15f))
            .background(Color(0xFFF4F1E8))
            .padding(horizontal = unit * 0.45f, vertical = unit * 0.35f)
    ) {
        Column {
            Text(
                "SUBSCRIBER",
                style = mono(u * 0.62f, 800, Color(0xFF6B675C), spacingEm = 0.14f),
                maxLines = 1
            )
            Text(
                userName.trim().uppercase(Locale.US).ifBlank { "RIFT SUBSCRIBER" },
                style = mono(u * 0.78f, 800, Color(0xFF1E1C16)),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "$count GAMES",
                style = mono(u * 0.68f, 600, Color(0xFF3A372E)),
                maxLines = 1
            )
            Text(
                "${formatPlaytime(totalMinutes)} LOGGED",
                style = mono(u * 0.68f, 600, Color(0xFF3A372E)),
                maxLines = 1
            )
        }
        Text(
            "★",
            style = sans(u * 1.15f, 900, PlaylistCoral),
            modifier = Modifier.align(Alignment.TopEnd),
            maxLines = 1
        )
    }
}

/** Barcode sticker: deterministic bars from the issue seed. */
@Composable
private fun BarcodeSticker(count: Int, seed: Int, unit: Dp) {
    val u = unit.value
    Column(
        Modifier
            .width(unit * 4.85f)
            .graphicsLayer { rotationZ = 0.8f }
            .clip(RoundedCornerShape(unit * 0.12f))
            .background(Color.White)
            .padding(horizontal = unit * 0.3f, vertical = unit * 0.25f),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(unit * 1.9f)
        ) {
            val random = Random(seed)
            var x = 0f
            val unitPx = size.width / 60f
            while (x < size.width) {
                val barWidth = unitPx * (1 + random.nextInt(3))
                if (random.nextBoolean()) {
                    drawRect(
                        color = Color.Black,
                        topLeft = Offset(x, 0f),
                        size = androidx.compose.ui.geometry.Size(barWidth, size.height)
                    )
                }
                x += barWidth + unitPx * 0.7f
            }
        }
        Text(
            "$count GAMES",
            style = mono(u * 0.62f, 700, Color(0xFF1E1C16), spacingEm = 0.1f),
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * One divider tab on the rack's right edge. The active tab
 * is wider (animated) and full-strength; inactive tabs dim.
 * Bug 4: focusing a tab (up/down travel) selects it — tabs
 * change by focus, never by a left/right flip hijack — so
 * focus and selection stay one source of truth.
 */
@Composable
private fun DividerTab(
    entry: RackEntry,
    allGames: List<GameEntry>,
    active: Boolean,
    unit: Dp,
    height: Dp,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val u = unit.value
    val games = rackEntryGames(entry, allGames)
    val colors = rackEntryTabColors(entry)
    val width by animateDpAsState(
        targetValue = unit * if (active) 16.8f else 14.8f,
        animationSpec = tween(220),
        label = "tabWidth"
    )
    val shape = RoundedCornerShape(
        topStart = 0.dp, bottomStart = 0.dp,
        topEnd = unit * 1f, bottomEnd = unit * 1f
    )
    Box(
        Modifier
            .width(width)
            .height(height)
            .graphicsLayer { alpha = if (active) 1f else 0.66f }
            .clip(shape)
            .background(colors.first)
            .focusRequester(focusRequester)
            .onFocusChanged { if (it.isFocused) onFocused() }
            .focusOutline(unit * 1f)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = unit * 1.1f, end = unit * 0.9f, top = unit * 0.55f, bottom = unit * 0.55f)
    ) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when (entry) {
                        RackEntry.NewPlaylist -> "+ New playlist"
                        else -> entry.title
                    },
                    style = sans(u * 1.42f, 800, colors.second),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (active) {
                    // Bug 4: tabs travel vertically by focus
                    // now — the old ◀ ▶ flip glyph is gone.
                    Text(
                        "▲ ▼",
                        style = sans(u * 1f, 800, colors.second.copy(alpha = 0.75f)),
                        maxLines = 1
                    )
                }
            }
            Text(
                when (entry) {
                    RackEntry.NewPlaylist -> "TAP TO CREATE"
                    RackEntry.Surprise -> "${games.size} GAMES · AUTO"
                    is RackEntry.OfCollection ->
                        "${games.size} GAMES" + if (collectionIsAuto(entry.collection)) " · AUTO" else ""
                },
                style = mono(u * 1.12f, 700, colors.second.copy(alpha = 0.85f), spacingEm = 0.08f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * The tabbed binder: an opened issue. The left rail lists
 * every tab in rack order (Favorites, Surprise me, Continue
 * Playing, Most Played, user playlists). Bug 4: regular
 * focus movement everywhere — left/right moves between
 * games in the contents grid and over to the rail, where
 * focusing a tab selects it without backing out; A opens a
 * game in Shelf Shift V2 via [onOpenGame], and the pinned
 * footer plays (or, on Surprise me, launches a random
 * pick) or marks beaten the focused game. Focus is trapped
 * (ModalSurface pattern) so D-pad travel can never reach
 * the library behind; while [suspended] (Shelf Shift or a
 * menu sits over the binder) key handling and back step
 * aside, following the Console Shelf precedent.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun PlaylistBinder(
    collections: List<PlaylistCollection>,
    selectedKey: String,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    gameMetadata: Map<String, GameMetadata>,
    beatenGameIds: Set<String>,
    emptyText: String,
    suspended: Boolean,
    onSelectCollection: (PlaylistCollection) -> Unit,
    onOpenGame: (GameEntry) -> Unit,
    onLaunchGame: (GameEntry) -> Unit,
    onLongPressGame: (GameEntry) -> Unit,
    onToggleBeaten: (GameEntry) -> Unit,
    onRemoveGame: ((GameEntry) -> Unit)?,
    onClose: () -> Unit,
    // 0.6.0 dual screen: Hide from the bottom-screen Y options.
    onHideGame: (GameEntry) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val collection = collections.firstOrNull { it.key == selectedKey } ?: collections.firstOrNull()
    val games = collection?.games ?: emptyList()
    val userIndexByKey = remember(collections) {
        var next = 0
        collections.associate { c -> c.key to if (c is PlaylistCollection.User) next++ else -1 }
    }
    var focusedGameId by remember(selectedKey) { mutableStateOf(games.firstOrNull()?.id) }
    val focusedGame = games.firstOrNull { it.id == focusedGameId } ?: games.firstOrNull()
    var menuGameId by remember(selectedKey) { mutableStateOf<String?>(null) }
    val cardFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    // Bug 4: rail tabs are focus stops; focusing one selects
    // its collection. [railSelectedKey] records a selection
    // the rail's focus just drove, so the entry-focus effect
    // below does not yank focus off the rail tab onto the
    // first game of the newly selected contents.
    val railFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    var railSelectedKey by remember { mutableStateOf<String?>(null) }
    // Focus anchor for an empty playlist, so B/Y routing
    // always has a focus owner inside the binder.
    val emptyFocusRequester = remember { FocusRequester() }
    val railState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val motionReduced = rememberResumeMotionReduced()
    val flip = remember { Animatable(0f) }
    // Note 14: contents crossfade on tab changes, so the
    // panel reads as one screen opening out rather than a
    // hard swap (true shared-element morph needs a
    // LibraryScreen-level SharedTransitionLayout).
    val contentFade = remember { Animatable(1f) }
    val context = LocalContext.current
    val backdropArt = rememberArtworkBitmap(
        context,
        focusedGame?.let { gameHeroArtwork[it.id] ?: gameArtwork[it.id] },
        maxDim = 900
    )

    LaunchedEffect(Unit) {
        if (motionReduced) flip.snapTo(1f) else flip.animateTo(1f, tween(550))
    }
    LaunchedEffect(selectedKey) {
        focusedGameId = games.firstOrNull()?.id
        menuGameId = null
        val idx = collections.indexOfFirst { it.key == selectedKey }
        if (idx >= 0) runCatching { railState.animateScrollToItem(idx) }
        if (motionReduced) {
            contentFade.snapTo(1f)
        } else {
            contentFade.snapTo(0.55f)
            contentFade.animateTo(1f, tween(260))
        }
    }
    // Entry focus, and focus restore after Shelf Shift /
    // a menu closes over the binder. Bug 4: a selection
    // change driven by rail-tab focus keeps focus on the
    // rail tab (the user is mid tab-pick; right returns to
    // the grid) instead of landing on the first game.
    var binderHasFocus by remember { mutableStateOf(false) }
    val binderHasFocusState = rememberUpdatedState(binderHasFocus)
    val suspendedState = rememberUpdatedState(suspended)
    val entryTarget: FocusRequester =
        (focusedGame ?: games.firstOrNull())?.let { cardFocusRequesters.getOrPut(it.id) { FocusRequester() } }
            ?: emptyFocusRequester

    LaunchedEffect(suspended, selectedKey) {
        if (!suspended) {
            if (railSelectedKey == selectedKey) {
                railSelectedKey = null
                return@LaunchedEffect
            }
            delay(60L)
            val targetGame = focusedGame ?: games.firstOrNull()
            val target = targetGame?.let { cardFocusRequesters.getOrPut(it.id) { FocusRequester() } }
                ?: emptyFocusRequester
            repeat(20) {
                if (suspendedState.value || binderHasFocusState.value) return@LaunchedEffect
                runCatching { target.requestFocus() }
                delay(80L)
            }
            com.overclocked.launcher.ui.components.RiftEditFocus.log(
                "playlist binder claim -> ${targetGame?.id} focused=$focusedGameId hasFocus=$binderHasFocus"
            )
        }
    }

    BackHandler(enabled = !suspended) { onClose() }

    // 0.6.0 dual screen: the binder's focused game on the bottom screen.
    DualPlaylistBinderScene(
        collectionKey = selectedKey,
        title = collection?.title ?: "Playlist",
        focusedGame = focusedGame,
        playtime = playtime,
        gameArtwork = gameArtwork,
        gameHeroArtwork = gameHeroArtwork,
        rating = focusedGame?.let { gameMetadata[it.id]?.rating },
        beaten = focusedGame != null && focusedGame.id in beatenGameIds,
        games = games,
        onLaunchGame = onLaunchGame,
        onOpenGame = onOpenGame,
        onToggleBeaten = onToggleBeaten,
        onHideGame = onHideGame,
    )

    BackHandler(enabled = !suspended) { onClose() }

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .modalOverlay(enterTarget = if (suspended) FocusRequester.Cancel else entryTarget)
            .onFocusChanged { binderHasFocus = it.hasFocus }
            .onPreviewKeyEvent { e ->
                if (suspended) return@onPreviewKeyEvent false
                val down = e.type == KeyEventType.KeyDown
                when {
                    // Bug 4: no DirectionLeft/Right branch —
                    // left/right is regular focus movement
                    // (game <-> game in the grid, grid <->
                    // rail). Tabs change by focusing rail
                    // tabs, which select via onSelectCollection
                    // (one source of truth for rail, contents,
                    // and game focus). While the game menu is
                    // open the menu keeps its keys by focus,
                    // not by interception here.
                    down && e.key == Key.ButtonY && e.nativeKeyEvent.repeatCount == 0 -> {
                        val game = focusedGame
                        if (game != null) {
                            menuGameId = game.id
                            true
                        } else false
                    }
                    down && e.key == Key.ButtonB -> {
                        onClose()
                        true
                    }
                    // LB/RB are never consumed here.
                    else -> false
                }
            }
    ) {
        val unit = maxWidth / 100f
        val u = unit.value
        val frameWidth = maxWidth

        // Note 10 backdrop: the Console view's hazed
        // treatment — solid panel base, blurred focused
        // art, dark veil — so rail and contents text hold
        // contrast over any wallpaper or library behind.
        Box(Modifier.fillMaxSize().background(PlaylistBackdropBg))
        if (backdropArt != null) {
            Image(
                bitmap = backdropArt,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(28.dp)
                    .graphicsLayer { alpha = 0.4f }
            )
        }
        Box(Modifier.fillMaxSize().background(PlaylistBackdropBg.copy(alpha = 0.55f)))

        Row(
            Modifier
                .fillMaxSize()
                .padding(horizontal = unit * 2.2f, vertical = unit * 2f)
                .graphicsLayer {
                    val p = flip.value
                    rotationY = -10f * (1f - p)
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    cameraDistance = 14f * density
                    alpha = 0.35f + 0.65f * p
                }
        ) {
            // Rail.
            Column(
                Modifier
                    .width(unit * 21.5f)
                    .fillMaxHeight()
            ) {
                Text(
                    "PLAYLISTS",
                    style = mono(u * 1.15f, 800, PlaylistCoralSoft, spacingEm = 0.26f),
                    maxLines = 1
                )
                Spacer(Modifier.height(unit * 0.5f))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(unit * 0.6f)
                ) {
                    HintGlyph("D-pad", PlaylistCoralBright, size = unit * 2.3f, fontSp = u * 0.95f)
                    Text(
                        "focus a tab to switch — no backing out",
                        style = sans(u * 1.1f, 600, OverclockedColors.TextMuted),
                        maxLines = 2
                    )
                }
                Spacer(Modifier.height(unit * 1.1f))
                LazyColumn(
                    state = railState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(unit * 0.35f)
                ) {
                    items(collections, key = { it.key }) { railCollection ->
                        BinderRailTab(
                            collection = railCollection,
                            userIndex = userIndexByKey[railCollection.key] ?: -1,
                            active = railCollection.key == selectedKey,
                            playtime = playtime,
                            gameArtwork = gameArtwork,
                            gameHeroArtwork = gameHeroArtwork,
                            unit = unit,
                            focusRequester = railFocusRequesters.getOrPut(railCollection.key) { FocusRequester() },
                            // Bug 4: focusing a rail tab selects
                            // it (selected tab = focused tab);
                            // focus stays on the tab so up/down
                            // keeps picking and right returns
                            // to the grid.
                            onFocused = {
                                if (railCollection.key != selectedKey) {
                                    railSelectedKey = railCollection.key
                                    onSelectCollection(railCollection)
                                }
                            },
                            onClick = {
                                onSelectCollection(railCollection)
                                val first = railCollection.games.firstOrNull()
                                if (first != null) {
                                    runCatching { cardFocusRequesters[first.id]?.requestFocus() }
                                }
                            }
                        )
                    }
                }
            }

            // Contents page. Note 14: Shelf Shift V2's
            // panel style verbatim — 2.4u corner radius,
            // ShelfPanelBg surface, 1dp white .10 border —
            // so binder -> detail reads as the same panel
            // opening out. The flip crossfade rides on top.
            val pageShape = com.overclocked.launcher.ui.theme.themeTileShape(unit * 2.4f)
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .graphicsLayer { alpha = contentFade.value }
                    .clip(pageShape)
                    .background(PlaylistPanelBg)
                    .border(1.dp, Color.White.copy(alpha = 0.10f), pageShape)
                    .padding(horizontal = unit * 2.1f, vertical = unit * 1.7f)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "CONTENTS · ISSUE ${issueShort(games, playtime)}",
                            style = mono(u * 1.1f, 800, PlaylistCoralSoft, spacingEm = 0.24f),
                            maxLines = 1
                        )
                        Spacer(Modifier.height(unit * 0.4f))
                        Text(
                            collection?.title ?: "",
                            style = riftTitle(u * 3.3f, 800, OverclockedColors.TextPrimary, lineHeight = 1.02f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    // Note 12: stats inset down and in from
                    // the right edge so the status pill and
                    // screen edge never clip them, at every
                    // playlist.
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.padding(top = unit * 1.8f, end = unit * 1.8f)
                    ) {
                        Text(
                            "${games.size} GAMES",
                            style = mono(u * 1.15f, 800, OverclockedColors.TextPrimary, spacingEm = 0.1f),
                            maxLines = 1
                        )
                        Text(
                            "${formatPlaytime(playlistTotalMinutes(games, playtime))} LOGGED",
                            style = mono(u * 1.05f, 600, OverclockedColors.TextMuted, spacingEm = 0.08f),
                            maxLines = 1
                        )
                        Text(
                            playlistLastPlayedText(games, playtime),
                            style = sans(u * 1.1f, 600, OverclockedColors.TextMuted),
                            maxLines = 1
                        )
                    }
                }
                Spacer(Modifier.height(unit * 1.2f))

                if (games.isEmpty()) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .focusRequester(emptyFocusRequester)
                            .focusable(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            emptyText,
                            style = sans(u * 1.45f, 500, OverclockedColors.TextMuted, lineHeight = 1.4f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(frameWidth * 0.42f)
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        state = gridState,
                        horizontalArrangement = Arrangement.spacedBy(unit * 1.1f),
                        verticalArrangement = Arrangement.spacedBy(unit * 1.1f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        items(games, key = { it.id }) { game ->
                            val index = games.indexOf(game)
                            Box {
                                BinderGameCard(
                                    game = game,
                                    index = index,
                                    entry = playlistPlaytimeEntry(playtime, game),
                                    releaseYear = gameMetadata[game.id]?.releaseYear,
                                    gameArtwork = gameArtwork,
                                    gameHeroArtwork = gameHeroArtwork,
                                    beaten = game.id in beatenGameIds,
                                    unit = unit,
                                    focusRequester = cardFocusRequesters.getOrPut(game.id) { FocusRequester() },
                                    onFocused = { focusedGameId = game.id },
                                    onClick = { onOpenGame(game) },
                                    onLongClick = { menuGameId = game.id }
                                )
                                DropdownMenu(
                                    expanded = menuGameId == game.id,
                                    onDismissRequest = { menuGameId = null },
                                    modifier = Modifier.background(OverclockedColors.Card)
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Play", style = sans(14f, 700, OverclockedColors.TextPrimary)) },
                                        onClick = { menuGameId = null; onLaunchGame(game) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Game options…", style = sans(14f, 700, OverclockedColors.TextPrimary)) },
                                        onClick = { menuGameId = null; onLongPressGame(game) }
                                    )
                                    if (onRemoveGame != null) {
                                        DropdownMenuItem(
                                            text = { Text("Remove from playlist", style = sans(14f, 700, OverclockedColors.Bad)) },
                                            onClick = { menuGameId = null; onRemoveGame(game) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(unit * 1f))
                // Pinned footer.
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(unit * 1f)
                ) {
                    Text(
                        if (focusedGame != null) {
                            "Focused: ${focusedGame.title} · ${binderSystemLabel(focusedGame)}"
                        } else {
                            "No games yet"
                        },
                        style = sans(u * 1.3f, 600, OverclockedColors.TextMuted),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    BinderPill(
                        label = if (focusedGame != null && focusedGame.id in beatenGameIds) "Beaten" else "Mark as beaten",
                        beaten = focusedGame != null && focusedGame.id in beatenGameIds,
                        primary = false,
                        enabled = focusedGame != null,
                        unit = unit,
                        onClick = { focusedGame?.let(onToggleBeaten) }
                    )
                    BinderPill(
                        // Surprise me keeps its random-pick
                        // action in the binder: the primary
                        // pill launches a random game from
                        // the whole library (A on a card
                        // still opens that game's detail).
                        label = if (collection?.key == "surprise") "Surprise me" else "Play",
                        beaten = false,
                        primary = true,
                        enabled = focusedGame != null,
                        unit = unit,
                        onClick = {
                            if (collection?.key == "surprise") {
                                games.randomOrNull()?.let(onLaunchGame)
                            } else {
                                focusedGame?.let(onLaunchGame)
                            }
                        }
                    )
                }
                ModalHints(
                    listOf(
                        ControllerHint("D-pad", "Navigate", null),
                        ControllerHint("A", "Details", Color(0xFF57C785)),
                        ControllerHint("Y", "Options", Color(0xFFF2D38A)),
                        ControllerHint("B", "Back to rack", OverclockedColors.Bad)
                    ),
                    Modifier.padding(top = unit * 0.5f)
                )
            }
        }
    }
}

private fun binderSystemLabel(game: GameEntry): String =
    if (game.id.startsWith("app:")) "Android app" else game.system.label

/**
 * One rail tab in the binder; the active tab merges into
 * the page. Bug 4 (amending Note 11): rail tabs ARE D-pad
 * focus stops — focusing a tab selects it, and the active
 * tab derives from the same selectedKey as the contents,
 * so rail selection, contents, and game focus can never
 * disagree. A coral border marks the tab holding focus
 * (the active merge alone does not say where focus sits).
 * Tap still selects and moves focus into the contents.
 */
@Composable
private fun BinderRailTab(
    collection: PlaylistCollection,
    userIndex: Int,
    active: Boolean,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    unit: Dp,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    onClick: () -> Unit
) {
    val u = unit.value
    val context = LocalContext.current
    val colors = playlistTabColors(collection, userIndex)
    val feature = playlistFeatureGame(collection.games, playtime, gameArtwork, gameHeroArtwork)
    val thumb = rememberArtworkBitmap(
        context,
        feature?.let { gameArtwork[it.id] ?: gameHeroArtwork[it.id] },
        maxDim = 256
    )
    val shape = RoundedCornerShape(
        topStart = unit * 0.9f, bottomStart = unit * 0.9f,
        topEnd = 0.dp, bottomEnd = 0.dp
    )
    var focused by remember(collection.key) { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (active) PlaylistPanelBg else Color.White.copy(alpha = 0.03f))
            .border(
                width = if (focused) unit * 0.14f else 0.dp,
                color = if (focused) PlaylistCoral else Color.Transparent,
                shape = shape
            )
            .focusRequester(focusRequester)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .focusOutline()
            .combinedClickable(onClick = onClick)
            .padding(end = if (active) 0.dp else unit * 0.8f, top = unit * 0.55f, bottom = unit * 0.55f),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .width(unit * if (active) 0.75f else 0.6f)
                .height(unit * 3.75f)
                .background(colors.first)
        )
        Spacer(Modifier.width(unit * 0.7f))
        Box(
            Modifier
                .width(unit * 2.7f)
                .height(unit * 3.75f)
                .clip(RoundedCornerShape(unit * 0.25f))
                .background(Color(0xFF1C1B21)),
            contentAlignment = Alignment.Center
        ) {
            if (thumb != null) {
                Image(
                    bitmap = thumb,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    collection.title.firstOrNull()?.uppercase() ?: "?",
                    style = riftTitle(u * 1.4f, 800, Color.White.copy(alpha = 0.7f)),
                    maxLines = 1
                )
            }
        }
        Spacer(Modifier.width(unit * 0.8f))
        Column(Modifier.weight(1f)) {
            Text(
                collection.title,
                style = sans(u * 1.45f, 800, if (active) OverclockedColors.TextPrimary else OverclockedColors.TextPrimary.copy(alpha = 0.8f)),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${collection.games.size} games · ${formatPlaytime(playlistTotalMinutes(collection.games, playtime))}" +
                    if (collectionIsAuto(collection)) " · Auto" else "",
                style = sans(u * 1.1f, 600, OverclockedColors.TextMuted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** One contents-grid card. A / tap opens Shelf Shift; long-press / Y opens options. */
@Composable
private fun BinderGameCard(
    game: GameEntry,
    index: Int,
    entry: PlaytimeEntry?,
    releaseYear: Int?,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    beaten: Boolean,
    unit: Dp,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val u = unit.value
    val context = LocalContext.current
    var focused by remember(game.id) { mutableStateOf(false) }
    val art = rememberArtworkBitmap(context, gameArtwork[game.id] ?: gameHeroArtwork[game.id], maxDim = 384)
    val shape = RoundedCornerShape(unit * 0.8f)
    val minutes = entry?.totalMinutes ?: 0
    val metaLine = if ((entry?.sessions ?: 0) <= 0) {
        "Not played yet"
    } else {
        "${formatPlaytime(minutes)} played · ${playlistLastPlayedShort(entry?.lastPlayedEpochMs ?: 0L) ?: "—"}"
    }
    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val s = if (focused) 1.02f else 1f
                scaleX = s
                scaleY = s
                translationY = if (focused) -unit.toPx() * 0.18f else 0f
            }
            .clip(shape)
            .background(if (focused) PlaylistCoral.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.03f))
            .border(
                width = if (focused) unit * 0.16f else 1.dp,
                color = if (focused) PlaylistCoral else Color.White.copy(alpha = 0.08f),
                shape = shape
            )
            .focusRequester(focusRequester)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .focusOutline()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(unit * 0.85f),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .width(unit * 4.55f)
                .height(unit * 6.35f)
                .clip(RoundedCornerShape(unit * 0.35f))
                .background(Color(0xFF1C1B21)),
            contentAlignment = Alignment.Center
        ) {
            if (art != null) {
                Image(
                    bitmap = art,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    game.title.firstOrNull()?.uppercase() ?: "?",
                    style = riftTitle(u * 2f, 800, Color.White.copy(alpha = 0.65f)),
                    maxLines = 1
                )
            }
            if (beaten) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(unit * 0.3f)
                        .size(unit * 1.5f)
                        .clip(RoundedCornerShape(999.dp))
                        .background(PlaylistCoral),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = "Beaten",
                        tint = Color.White,
                        modifier = Modifier.size(unit * 1f)
                    )
                }
            }
        }
        Spacer(Modifier.width(unit * 0.9f))
        Column(Modifier.weight(1f)) {
            Text(
                "%02d".format(Locale.US, index + 1),
                style = mono(u * 1.2f, 800, PlaylistCoral),
                maxLines = 1
            )
            Spacer(Modifier.height(unit * 0.25f))
            Text(
                game.title,
                style = sans(u * 1.5f, 800, OverclockedColors.TextPrimary, lineHeight = 1.12f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(unit * 0.3f))
            Text(
                binderSystemLabel(game) + (releaseYear?.let { " · $it" } ?: ""),
                style = sans(u * 1.15f, 600, OverclockedColors.TextMuted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                metaLine,
                style = sans(u * 1.15f, 600, OverclockedColors.TextMuted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Footer pill: coral Play, ghost Mark as beaten. */
@Composable
private fun BinderPill(
    label: String,
    beaten: Boolean,
    primary: Boolean,
    enabled: Boolean,
    unit: Dp,
    onClick: () -> Unit
) {
    val u = unit.value
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(999.dp)
    Row(
        Modifier
            .graphicsLayer {
                alpha = if (enabled) 1f else 0.4f
                val s = if (focused && enabled) 1.04f else 1f
                scaleX = s
                scaleY = s
            }
            .clip(shape)
            .background(
                when {
                    primary -> PlaylistCoral
                    beaten -> PlaylistCoral.copy(alpha = 0.16f)
                    else -> Color.White.copy(alpha = 0.04f)
                }
            )
            .border(
                width = if (focused && enabled) unit * 0.14f else 1.dp,
                color = when {
                    focused && enabled -> Color.White
                    primary -> PlaylistCoral
                    beaten -> PlaylistCoral.copy(alpha = 0.7f)
                    else -> Color.White.copy(alpha = 0.25f)
                },
                shape = shape
            )
            .onFocusChanged { focused = it.isFocused }
            .focusOutline()
            .combinedClickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = unit * 1.7f, vertical = unit * 0.95f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(unit * 0.55f)
    ) {
        if (primary) {
            Icon(
                Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(unit * 1.5f)
            )
        } else if (beaten) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                tint = PlaylistCoralBright,
                modifier = Modifier.size(unit * 1.3f)
            )
        }
        Text(
            label,
            style = sans(u * 1.35f, 800, if (primary) Color.White else OverclockedColors.TextPrimary),
            maxLines = 1
        )
    }
}

/** 0.6.0 dual screen: Playlist Rack publishes the selected issue while dual screen is active. */
@Composable
private fun DualPlaylistRackScene(
    key: String,
    title: String,
    tag: String,
    description: String,
    games: List<com.overclocked.launcher.data.DualHero>,
    featureId: String?,
    tint: Long,
    openLabel: String,
    onOpen: () -> Unit,
    kind: String = "collection",
) {
    val dualActive by com.overclocked.launcher.data.DualScreenBus.active.collectAsState()
    val owner = remember { Any() }
    val open by rememberUpdatedState(onOpen)
    val scene = if (!dualActive) null else com.overclocked.launcher.data.DualScene.PlaylistRack(
        key = key,
        title = title,
        tag = tag,
        description = description,
        games = games,
        featureId = featureId,
        tint = tint,
        openLabel = openLabel,
        onOpen = { open() },
        onPlay = { id -> com.overclocked.launcher.data.DualScreenBus.launchGame?.invoke(id) },
        kind = kind,
    )
    androidx.compose.runtime.SideEffect {
        if (scene != null) com.overclocked.launcher.data.DualScreenBus.claim(owner, scene)
        else com.overclocked.launcher.data.DualScreenBus.release(owner)
    }
    DisposableEffect(owner) {
        onDispose { com.overclocked.launcher.data.DualScreenBus.release(owner) }
    }
}

/** 0.6.0 dual screen: Playlist Binder publishes the open playlist and its focused game. */
@Composable
private fun DualPlaylistBinderScene(
    collectionKey: String,
    title: String,
    focusedGame: GameEntry?,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    rating: Double?,
    beaten: Boolean,
    games: List<GameEntry>,
    onLaunchGame: (GameEntry) -> Unit,
    onOpenGame: (GameEntry) -> Unit,
    onToggleBeaten: (GameEntry) -> Unit,
    onHideGame: (GameEntry) -> Unit,
) {
    val dualActive by com.overclocked.launcher.data.DualScreenBus.active.collectAsState()
    val owner = remember { Any() }
    val launch by rememberUpdatedState(onLaunchGame)
    val openGame by rememberUpdatedState(onOpenGame)
    val beatenCb by rememberUpdatedState(onToggleBeaten)
    val hide by rememberUpdatedState(onHideGame)
    val byId by rememberUpdatedState(games)
    val scene = if (!dualActive) null else com.overclocked.launcher.data.DualScene.PlaylistBinder(
        key = collectionKey,
        title = title,
        focused = focusedGame?.let { dualHeroFor(it, playtime, gameArtwork, gameHeroArtwork) },
        beaten = beaten,
        rating = rating,
        onPlay = { id -> byId.firstOrNull { it.id == id }?.let { launch(it) } },
        onShelfShift = { id -> byId.firstOrNull { it.id == id }?.let { openGame(it) } },
        onToggleBeaten = { id -> byId.firstOrNull { it.id == id }?.let { beatenCb(it) } },
        onHide = { id -> byId.firstOrNull { it.id == id }?.let { hide(it) } },
        milestoneLine = focusedGame?.let { g ->
            val pt = if (g.id.startsWith("app:")) playtime[g.id] else playtime["game:" + g.id]
            val ms = com.overclocked.launcher.data.Milestones.forGame(pt, g.title)
            ms.firstOrNull { !it.unlocked }?.let { it.def.title + " next" } ?: "All milestones earned"
        },
    )
    androidx.compose.runtime.SideEffect {
        if (scene != null) com.overclocked.launcher.data.DualScreenBus.claim(owner, scene)
        else com.overclocked.launcher.data.DualScreenBus.release(owner)
    }
    DisposableEffect(owner) {
        onDispose { com.overclocked.launcher.data.DualScreenBus.release(owner) }
    }
}
