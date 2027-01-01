package com.overclocked.launcher.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.key
import kotlinx.coroutines.launch
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.input.key.onPreviewKeyEvent

import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameMetadata
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.data.RetroAchievements
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.readableOn
import androidx.compose.foundation.border
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * B72 (Wave 2): the FULL game detail screen — the fuller version
 * of the Y detail sheet (v1, B43), and the design Chris picked on
 * Dec 6, 2026: the game's box art / hero moves to the LEFT side
 * and stays visible, with a details panel beside it.
 *
 * - Left: big artwork, with the scraped gameplay video playing
 *   underneath (muted loop — ScreenScraper / EmuMovies mp4 snap;
 *   an IGDB trailer is a YouTube link instead, shown as a button).
 * - Right: description, release year, system, developer,
 *   publisher, genres, players, rating, HowLongToBeat times, the
 *   RetroAchievements set (where one exists), screenshots, and
 *   the manual when a source provides one.
 * - Actions: Play launches the game; Edit metadata opens the
 *   hand-edit dialog (edits are flagged user-edited, so a
 *   re-scrape never overwrites them).
 *
 * Reached from Cover Flow (tap a game), from the long-press
 * "Game details" entry, and from the Y sheet's "Full details"
 * button. Grid tap-to-launch is untouched — this screen never
 * opens from a grid tap.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun GameDetailScreen(
    game: GameEntry,
    metadata: GameMetadata?,
    emulatorLabel: String,
    playtime: PlaytimeEntry?,
    artworkPath: String? = null,
    heroArtworkPath: String? = null,
    onPlay: () -> Unit,
    onFetchMetadata: () -> Unit = {},
    onSaveMetadata: (GameMetadata) -> Unit = {},
    onDismiss: () -> Unit
) {
    if (com.overclocked.launcher.ui.theme.themeBaseId() == "cyber") {
        CyberGameDetailScreen(
            game = game,
            metadata = metadata,
            emulatorLabel = emulatorLabel,
            playtime = playtime,
            artworkPath = artworkPath,
            heroArtworkPath = heroArtworkPath,
            onPlay = onPlay,
            onFetchMetadata = onFetchMetadata,
            onSaveMetadata = onSaveMetadata,
            onDismiss = onDismiss,
        )
        return
    }
    val accent = LocalAccentColor.current
    val context = LocalContext.current
    val art = rememberArtworkBitmap(context, artworkPath, maxDim = 768)
    val heroArt = rememberArtworkBitmap(context, heroArtworkPath, maxDim = 1024)
    val displayArt = art ?: heroArt
        var editOpen by remember { mutableStateOf(false) }
    // Scroll fix: the right column scrolls again, so D-pad up/down and the right stick reach the full description.
    val scrollState = rememberScrollState()
    val scrollScope = androidx.compose.runtime.rememberCoroutineScope()
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val scrollStep = with(androidx.compose.ui.platform.LocalDensity.current) { 120.dp.toPx() }

    val playFocus = remember { androidx.compose.ui.focus.FocusRequester() }

    // RetroAchievements set for this game (B72): resolved live
    // when the screen opens; the tab's in-memory caches make a
    // re-open cheap. Not signed in → the sign-in hint, no set →
    // an honest "no set", never a guessed game.
    var raResult by remember { mutableStateOf<RetroAchievements.ResolveResult?>(null) }
    LaunchedEffect(game.id) {
        raResult = RetroAchievements.ResolveResult.Loading
        raResult = RetroAchievements.resolveGame(context, game)
    }

    // Round 2: the detail takes over the whole screen — edge to
    // edge, artwork + video + About + stats all in view at once,
    // actions pinned at the bottom. The right column keeps a
    // scroll only as overflow safety for short windows; at Odin
    // landscape size everything fits without it.
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val dialogView = androidx.compose.ui.platform.LocalView.current
        var detailHasFocus by remember { mutableStateOf(false) }
        val detailHasFocusState = androidx.compose.runtime.rememberUpdatedState(detailHasFocus)
        val editOpenState = androidx.compose.runtime.rememberUpdatedState(editOpen)
        androidx.compose.runtime.SideEffect {
            val window = (dialogView.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
            if (window != null) {
                androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
                window.setLayout(
                    android.view.WindowManager.LayoutParams.MATCH_PARENT,
                    android.view.WindowManager.LayoutParams.MATCH_PARENT
                )
                window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0xFF121116.toInt()))
                window.setDimAmount(0f)
                dialogView.alpha = 1f
            }
        }
        LaunchedEffect(game.id) {
            repeat(20) {
                if (detailHasFocusState.value) return@LaunchedEffect
                runCatching {
                    if (dialogView.isInTouchMode) dialogView.requestFocusFromTouch()
                    playFocus.requestFocus()
                }
                kotlinx.coroutines.delay(60)
            }
        }
        LaunchedEffect(detailHasFocus, editOpen) {
            if (!detailHasFocus && !editOpen) {
                kotlinx.coroutines.delay(140)
                if (!detailHasFocusState.value && !editOpenState.value) {
                    runCatching {
                        if (dialogView.isInTouchMode) dialogView.requestFocusFromTouch()
                        playFocus.requestFocus()
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .focusProperties {
                    exit = { androidx.compose.ui.focus.FocusRequester.Cancel }
                    enter = { playFocus }
                }
                .focusGroup()
                .onFocusChanged { detailHasFocus = it.hasFocus }
                .onPreviewKeyEvent { e ->
                    val down = e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown
                    val key = e.key
                    if (down && !detailHasFocusState.value && (
                        key == androidx.compose.ui.input.key.Key.DirectionDown ||
                        key == androidx.compose.ui.input.key.Key.DirectionUp ||
                        key == androidx.compose.ui.input.key.Key.DirectionLeft ||
                        key == androidx.compose.ui.input.key.Key.DirectionRight
                    )) {
                        runCatching {
                            if (dialogView.isInTouchMode) dialogView.requestFocusFromTouch()
                            playFocus.requestFocus()
                        }
                        return@onPreviewKeyEvent true
                    }
                    if (key == androidx.compose.ui.input.key.Key.DirectionDown || key == androidx.compose.ui.input.key.Key.DirectionUp) {
                        val forward = key == androidx.compose.ui.input.key.Key.DirectionDown
                        val canScroll = if (forward) scrollState.canScrollForward else scrollState.canScrollBackward
                        // Let D-pad focus travel between controls first; only once focus has
                        // nowhere left to go in that direction does up/down scroll the text.
                        val moved = down && focusManager.moveFocus(
                            if (forward) androidx.compose.ui.focus.FocusDirection.Down
                            else androidx.compose.ui.focus.FocusDirection.Up
                        )
                        if (moved) true
                        else if (canScroll) {
                            if (down) scrollScope.launch {
                                scrollState.animateScrollBy(if (forward) scrollStep else -scrollStep)
                            }
                            true
                        } else false
                    } else false
                }
                .background(androidx.compose.ui.graphics.Color(0xFF121116))
        ) {
            Row(modifier = Modifier.fillMaxSize().padding(24.dp)) {
                // ---- Left: artwork + video ----
                Column(
                    modifier = Modifier.weight(0.40f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(OverclockedColors.Card)
                    ) {
                        if (displayArt != null) {
                            ArtworkImage(
                                bitmap = displayArt,
                                // B73: show the WHOLE artwork,
                                // letterboxed — the default FILL
                                // cropped the box top/bottom in this
                                // tall left panel, the same crop
                                // Cover Flow had.
                                fit = com.overclocked.launcher.data.ArtworkFit(
                                    com.overclocked.launcher.data.ArtworkFitMode.FIT
                                ),
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                Modifier.fillMaxSize().background(
                                    androidx.compose.ui.graphics.Brush.linearGradient(
                                        listOf(accent.copy(alpha = 0.30f), androidx.compose.ui.graphics.Color.Transparent)
                                    )
                                )
                            )
                        }
                    }
                    // The scraped video, muted and looping.
                    val videoUrl = metadata?.videoUrl
                    when {
                        videoUrl == null -> {
                            Text(
                                "No video yet. Add a ScreenScraper or EmuMovies login in Settings, Artwork and SteamGridDB, Metadata sources to fetch gameplay video.",
                                style = sans(12.5f, 500, OverclockedColors.TextMuted, lineHeight = 1.5f)
                            )
                        }
                        videoUrl.contains("youtube.com") || videoUrl.contains("youtu.be") -> {
                            PillButton("▶ Watch trailer on YouTube", onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(videoUrl))
                                    )
                                }
                            })
                        }
                        else -> {
                            Column {
                                Kicker("GAMEPLAY VIDEO")
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(androidx.compose.ui.graphics.Color(0xFF1C1B21)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (displayArt != null) {
                                        ArtworkImage(
                                            bitmap = displayArt,
                                            fit = com.overclocked.launcher.data.ArtworkFit(
                                                com.overclocked.launcher.data.ArtworkFitMode.FILL
                                            ),
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Text("Artwork", style = sans(13f, 600, OverclockedColors.TextMuted))
                                    }
                                    GamePreviewVideo(
                                        url = videoUrl,
                                        gameId = game.id,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.width(24.dp))
                // ---- Right: details, actions pinned at the bottom ----
                Column(
                    modifier = Modifier
                        .weight(0.60f)
                        .fillMaxHeight()
                ) {
                    // Dec 12: no scrolling — the whole overview
                    // (About, facts, stats) fits on one screen;
                    // About and the facts grid are capped below.
                                        Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(scrollState)
                    ) {
                        Kicker("GAME DETAILS")
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            game.title,
                            style = riftTitle(26f, 800, OverclockedColors.TextPrimary),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Switch2Tag(game, modifier = Modifier.padding(top = 6.dp))
                        Text(
                            if (game.id.startsWith("app:")) "Android app"
                            else "${game.system.label} · via $emulatorLabel",
                            style = sans(13f, 600, OverclockedColors.TextMuted)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        // Overclocked HQ compat: rating section,
                        // click/A expands recommended settings.
                        HqCompatDetailSection(game)
                        Spacer(modifier = Modifier.height(12.dp))

                        // About — the whole overview paragraph,
                        // capped so the stats stay in view.
                        if (metadata?.description != null) {
                            Text(
                                metadata.description,
                                style = sans(13.5f, 500, OverclockedColors.TextPrimary, lineHeight = 1.55f),
                                                            )
                        } else if (metadata?.hasAnything == true) {
                            Text(
                                "No description yet for this game.",
                                style = sans(13.5f, 500, OverclockedColors.TextMuted)
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "No metadata yet.",
                                    style = sans(13.5f, 500, OverclockedColors.TextMuted),
                                    modifier = Modifier.weight(1f)
                                )
                                PillButton("Fetch metadata", onClick = onFetchMetadata, small = true)
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))

                        // Facts + play stats, two to a row so the
                        // whole block reads at a glance.
                        val facts = buildList {
                            metadata?.releaseDate?.let { add("Released" to it) }
                                ?: metadata?.releaseYear?.let { add("Released" to "$it") }
                            metadata?.developer?.let { add("Developer" to it) }
                            metadata?.publisher?.let { add("Publisher" to it) }
                            metadata?.displayGenres?.takeIf { it.isNotEmpty() }?.let {
                                add("Genres" to it.joinToString(", "))
                            }
                            metadata?.players?.let { add("Players" to it) }
                            metadata?.rating?.let { rating ->
                                val source = metadata.ratingSource?.let { " · $it" } ?: ""
                                add("Rating" to "%.1f / 10$source".format(rating))
                            }
                            if ((playtime?.totalMinutes ?: 0) > 0) {
                                add("Played" to formatPlaytime(playtime!!.totalMinutes))
                                add("Sessions" to "${playtime.sessions}")
                            }
                        }
                        facts.chunked(2).take(4).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                pair.forEach { (label, value) ->
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            label.uppercase(),
                                            style = com.overclocked.launcher.controlcenter.mono(10f, 600, OverclockedColors.TextMuted, 0.12f),
                                            maxLines = 1
                                        )
                                        Text(
                                            value,
                                            style = sans(13.5f, 700, OverclockedColors.TextPrimary),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                        }

                        // HowLongToBeat.
                        val hltb = buildList {
                            metadata?.hltbMainHours?.let { add("Main ~${it.toInt()}h") }
                            metadata?.hltbExtraHours?.let { add("+Extras ~${it.toInt()}h") }
                            metadata?.hltbCompletionistHours?.let { add("100% ~${it.toInt()}h") }
                        }
                        if (hltb.isNotEmpty() || metadata?.hltbReviewScore != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Kicker("HOWLONGTOBEAT")
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                hltb.joinToString(" · ") +
                                    (metadata?.hltbReviewScore?.let { " · Score $it/100" } ?: ""),
                                style = sans(13f, 600, OverclockedColors.TextMuted)
                            )
                        }

                        // RetroAchievements set.
                        Spacer(modifier = Modifier.height(10.dp))
                        Kicker("RETROACHIEVEMENTS")
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            when (val result = raResult) {
                                null, RetroAchievements.ResolveResult.Loading ->
                                    "Checking RetroAchievements…"
                                is RetroAchievements.ResolveResult.Ok ->
                                    "${result.progress.title} · ${result.progress.unlockedCount}/${result.progress.achievements.size} unlocked · ${result.progress.earnedPoints}/${result.progress.totalPoints} pts"
                                RetroAchievements.ResolveResult.NotSignedIn ->
                                    "Sign in to RetroAchievements in Settings → Accounts to see this game's set."
                                RetroAchievements.ResolveResult.NoSet ->
                                    "No RetroAchievements set for this ROM."
                                RetroAchievements.ResolveResult.NotSupportedSystem ->
                                    "This system has no RetroAchievements sets."
                                RetroAchievements.ResolveResult.NoFile ->
                                    "No ROM file to match against RetroAchievements."
                                RetroAchievements.ResolveResult.HashFailed ->
                                    "Couldn't read the ROM to match it (e.g. CHD)."
                                RetroAchievements.ResolveResult.NetworkError ->
                                    "Couldn't reach retroachievements.org."
                            },
                            style = sans(13f, 600, OverclockedColors.TextMuted)
                        )

                        // Screenshots.
                        val screenshots = metadata?.screenshots.orEmpty()
                        if (screenshots.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Kicker("SCREENSHOTS")
                            Spacer(modifier = Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(screenshots) { url ->
                                    val shot = rememberRemoteBitmap(url)
                                    if (shot != null) {
                                        androidx.compose.foundation.Image(
                                            bitmap = shot,
                                            contentDescription = "Screenshot",
                                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                            modifier = Modifier
                                                .width(128.dp)
                                                .aspectRatio(16f / 9f)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                    }
                                }
                            }
                        }

                        // Sources, so the user can see where the facts came from.
                        if (metadata?.sources?.isNotEmpty() == true) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                "Sources: ${metadata.sources.joinToString(", ")}",
                                style = sans(12f, 500, OverclockedColors.TextMuted)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    // Actions stay pinned in view; B backs out (the
                    // footer hints carry it — no top-right close).
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton(
                            "Play", onClick = onPlay, primary = true,
                            modifier = Modifier.focusRequester(playFocus)
                        )
                        PillButton("Edit metadata", onClick = { editOpen = true })
                        if (metadata?.manualUrl != null) {
                            PillButton("Open manual", onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(metadata.manualUrl))
                                    )
                                }
                            })
                        }
                        PillButton("Close", onClick = onDismiss)
                    }
                    ModalHints(
                        listOf(
                            ControllerHint("A", "Select", MenuSheetColors.Green),
                            ControllerHint("B", "Back", OverclockedColors.Bad)
                        ),
                        Modifier.padding(top = 6.dp)
                    )
                }
            }
        }
    }

    // Hand-edit dialog (Dec 6 design: "Edit game / Edit metadata").
    // Saves straight back to the stored metadata, flagged
    // user-edited, so a later scrape fills blanks around the edits
    // instead of overwriting them.
    if (editOpen) {
        EditMetadataDialog(
            metadata = metadata,
            onSave = { edited ->
                onSaveMetadata(edited)
                editOpen = false
            },
            onDismiss = { editOpen = false }
        )
    }
}

/**
 * Cyberpunk full details. Same facts and actions as [GameDetailScreen],
 * restyled as a cyberdeck panel. Default Rift details stay unchanged
 * when Cyberpunk is not active.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun CyberGameDetailScreen(
    game: GameEntry,
    metadata: GameMetadata?,
    emulatorLabel: String,
    playtime: PlaytimeEntry?,
    artworkPath: String?,
    heroArtworkPath: String?,
    onPlay: () -> Unit,
    onFetchMetadata: () -> Unit,
    onSaveMetadata: (GameMetadata) -> Unit,
    onDismiss: () -> Unit,
) {
    val accent = LocalAccentColor.current
    val context = LocalContext.current
    val art = rememberArtworkBitmap(context, artworkPath, maxDim = 768)
    val heroArt = rememberArtworkBitmap(context, heroArtworkPath, maxDim = 1024)
    val displayArt = art ?: heroArt
    var editOpen by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val scrollScope = androidx.compose.runtime.rememberCoroutineScope()
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val scrollStep = with(androidx.compose.ui.platform.LocalDensity.current) { 120.dp.toPx() }
    val playFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    var raResult by remember { mutableStateOf<RetroAchievements.ResolveResult?>(null) }
    LaunchedEffect(game.id) {
        raResult = RetroAchievements.ResolveResult.Loading
        raResult = RetroAchievements.resolveGame(context, game)
    }
    val chamfer = com.overclocked.launcher.ui.theme.ChamferShape(10.dp)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val dialogView = androidx.compose.ui.platform.LocalView.current
        var detailHasFocus by remember { mutableStateOf(false) }
        val detailHasFocusState = androidx.compose.runtime.rememberUpdatedState(detailHasFocus)
        val editOpenState = androidx.compose.runtime.rememberUpdatedState(editOpen)
        androidx.compose.runtime.SideEffect {
            val window = (dialogView.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
            if (window != null) {
                androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
                window.setLayout(
                    android.view.WindowManager.LayoutParams.MATCH_PARENT,
                    android.view.WindowManager.LayoutParams.MATCH_PARENT
                )
                window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0xFF121116.toInt()))
                window.setDimAmount(0f)
                dialogView.alpha = 1f
            }
        }
        LaunchedEffect(game.id) {
            repeat(20) {
                if (detailHasFocusState.value) return@LaunchedEffect
                runCatching {
                    if (dialogView.isInTouchMode) dialogView.requestFocusFromTouch()
                    playFocus.requestFocus()
                }
                kotlinx.coroutines.delay(60)
            }
        }
        LaunchedEffect(detailHasFocus, editOpen) {
            if (!detailHasFocus && !editOpen) {
                kotlinx.coroutines.delay(140)
                if (!detailHasFocusState.value && !editOpenState.value) {
                    runCatching {
                        if (dialogView.isInTouchMode) dialogView.requestFocusFromTouch()
                        playFocus.requestFocus()
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .focusProperties {
                    exit = { androidx.compose.ui.focus.FocusRequester.Cancel }
                    enter = { playFocus }
                }
                .focusGroup()
                .onFocusChanged { detailHasFocus = it.hasFocus }
                .onPreviewKeyEvent { e ->
                    val down = e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown
                    val key = e.key
                    if (down && !detailHasFocusState.value && (
                        key == androidx.compose.ui.input.key.Key.DirectionDown ||
                        key == androidx.compose.ui.input.key.Key.DirectionUp ||
                        key == androidx.compose.ui.input.key.Key.DirectionLeft ||
                        key == androidx.compose.ui.input.key.Key.DirectionRight
                    )) {
                        runCatching {
                            if (dialogView.isInTouchMode) dialogView.requestFocusFromTouch()
                            playFocus.requestFocus()
                        }
                        return@onPreviewKeyEvent true
                    }
                    if (key == androidx.compose.ui.input.key.Key.DirectionDown || key == androidx.compose.ui.input.key.Key.DirectionUp) {
                        val forward = key == androidx.compose.ui.input.key.Key.DirectionDown
                        val canScroll = if (forward) scrollState.canScrollForward else scrollState.canScrollBackward
                        val moved = down && focusManager.moveFocus(
                            if (forward) androidx.compose.ui.focus.FocusDirection.Down
                            else androidx.compose.ui.focus.FocusDirection.Up
                        )
                        if (moved) true
                        else if (canScroll) {
                            if (down) scrollScope.launch {
                                scrollState.animateScrollBy(if (forward) scrollStep else -scrollStep)
                            }
                            true
                        } else false
                    } else false
                }
                .background(androidx.compose.ui.graphics.Color(0xFF07060F))
        ) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("RIFT//DECK", style = com.overclocked.launcher.controlcenter.mono(13f, 800, accent))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "inspect --game  # ${game.title.uppercase()}",
                        style = com.overclocked.launcher.controlcenter.mono(12f, 700, androidx.compose.ui.graphics.Color(0xFF00F0FF)),
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Column(
                        modifier = Modifier.weight(0.40f).fillMaxHeight()
                            .clip(chamfer)
                            .border(1.dp, androidx.compose.ui.graphics.Color(0x6600F0FF), chamfer)
                            .background(androidx.compose.ui.graphics.Color(0xEE121026))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("// BOX_FEED", style = com.overclocked.launcher.controlcenter.mono(10f, 700, androidx.compose.ui.graphics.Color(0xFF00F0FF)))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(chamfer)
                                .background(androidx.compose.ui.graphics.Color(0xFF1A2744))
                        ) {
                            if (displayArt != null) {
                                ArtworkImage(
                                    bitmap = displayArt,
                                    fit = com.overclocked.launcher.data.ArtworkFit(
                                        com.overclocked.launcher.data.ArtworkFitMode.FIT
                                    ),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        val videoUrl = metadata?.videoUrl
                        when {
                            videoUrl == null -> {
                                Text(
                                    "No video yet. Add a ScreenScraper or EmuMovies login in Settings, Artwork and SteamGridDB, Metadata sources to fetch gameplay video.",
                                    style = sans(12.5f, 500, OverclockedColors.TextMuted, lineHeight = 1.5f)
                                )
                            }
                            videoUrl.contains("youtube.com") || videoUrl.contains("youtu.be") -> {
                                CyberDetailBtn("WATCH TRAILER", accent, true) {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(videoUrl)))
                                    }
                                }
                            }
                            else -> {
                                Text("GAMEPLAY VIDEO", style = com.overclocked.launcher.controlcenter.mono(10f, 700, androidx.compose.ui.graphics.Color(0xFF00F0FF)))
                                GamePreviewVideo(
                                    url = videoUrl,
                                    gameId = game.id,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                        .clip(chamfer)
                                        .background(androidx.compose.ui.graphics.Color.Black)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(
                        modifier = Modifier
                            .weight(0.60f)
                            .fillMaxHeight()
                            .clip(chamfer)
                            .border(1.dp, androidx.compose.ui.graphics.Color(0x6600F0FF), chamfer)
                            .background(androidx.compose.ui.graphics.Color(0xEE121026))
                            .padding(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(scrollState)
                        ) {
                            Text("// GAME_DETAILS", style = com.overclocked.launcher.controlcenter.mono(10f, 700, androidx.compose.ui.graphics.Color(0xFF00F0FF)))
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                game.title.uppercase(),
                                style = riftTitle(26f, 800, OverclockedColors.TextPrimary),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                if (game.id.startsWith("app:")) "Android app"
                                else "${game.system.label} via $emulatorLabel",
                                style = sans(13f, 600, OverclockedColors.TextMuted)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            if (metadata?.description != null) {
                                Text(
                                    metadata.description,
                                    style = sans(13.5f, 500, OverclockedColors.TextPrimary, lineHeight = 1.55f),
                                )
                            } else if (metadata?.hasAnything == true) {
                                Text(
                                    "No description yet for this game.",
                                    style = sans(13.5f, 500, OverclockedColors.TextMuted)
                                )
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "No metadata yet.",
                                        style = sans(13.5f, 500, OverclockedColors.TextMuted),
                                        modifier = Modifier.weight(1f)
                                    )
                                    CyberDetailBtn("FETCH METADATA", accent, false, onClick = onFetchMetadata)
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            val facts = buildList {
                                metadata?.releaseDate?.let { add("Released" to it) }
                                    ?: metadata?.releaseYear?.let { add("Released" to "$it") }
                                metadata?.developer?.let { add("Developer" to it) }
                                metadata?.publisher?.let { add("Publisher" to it) }
                                metadata?.displayGenres?.takeIf { it.isNotEmpty() }?.let {
                                    add("Genres" to it.joinToString(", "))
                                }
                                metadata?.players?.let { add("Players" to it) }
                                metadata?.rating?.let { rating ->
                                    val source = metadata.ratingSource?.let { " $it" } ?: ""
                                    add("Rating" to "%.1f / 10$source".format(rating))
                                }
                                if ((playtime?.totalMinutes ?: 0) > 0) {
                                    add("Played" to formatPlaytime(playtime!!.totalMinutes))
                                    add("Sessions" to "${playtime.sessions}")
                                }
                            }
                            facts.chunked(2).take(4).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    pair.forEach { (label, value) ->
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                label.uppercase(),
                                                style = com.overclocked.launcher.controlcenter.mono(10f, 600, OverclockedColors.TextMuted, 0.12f),
                                                maxLines = 1
                                            )
                                            Text(
                                                value,
                                                style = sans(13.5f, 700, OverclockedColors.TextPrimary),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                            val hltb = buildList {
                                metadata?.hltbMainHours?.let { add("Main ~${it.toInt()}h") }
                                metadata?.hltbExtraHours?.let { add("+Extras ~${it.toInt()}h") }
                                metadata?.hltbCompletionistHours?.let { add("100% ~${it.toInt()}h") }
                            }
                            if (hltb.isNotEmpty() || metadata?.hltbReviewScore != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("HOWLONGTOBEAT", style = com.overclocked.launcher.controlcenter.mono(10f, 700, androidx.compose.ui.graphics.Color(0xFF00F0FF)))
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    hltb.joinToString("  ") +
                                        (metadata?.hltbReviewScore?.let { "  Score $it/100" } ?: ""),
                                    style = sans(13f, 600, OverclockedColors.TextMuted)
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("RETROACHIEVEMENTS", style = com.overclocked.launcher.controlcenter.mono(10f, 700, androidx.compose.ui.graphics.Color(0xFF00F0FF)))
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                when (val result = raResult) {
                                    null, RetroAchievements.ResolveResult.Loading ->
                                        "Checking RetroAchievements."
                                    is RetroAchievements.ResolveResult.Ok ->
                                        "${result.progress.title}: ${result.progress.unlockedCount}/${result.progress.achievements.size} unlocked, ${result.progress.earnedPoints}/${result.progress.totalPoints} pts"
                                    RetroAchievements.ResolveResult.NotSignedIn ->
                                        "Sign in to RetroAchievements in Settings, Accounts to see this game's set."
                                    RetroAchievements.ResolveResult.NoSet ->
                                        "No RetroAchievements set for this ROM."
                                    RetroAchievements.ResolveResult.NotSupportedSystem ->
                                        "This system has no RetroAchievements sets."
                                    RetroAchievements.ResolveResult.NoFile ->
                                        "No ROM file to match against RetroAchievements."
                                    RetroAchievements.ResolveResult.HashFailed ->
                                        "Could not read the ROM to match it."
                                    RetroAchievements.ResolveResult.NetworkError ->
                                        "Could not reach retroachievements.org."
                                },
                                style = sans(13f, 600, OverclockedColors.TextMuted)
                            )
                            val screenshots = metadata?.screenshots.orEmpty()
                            if (screenshots.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("SCREENSHOTS", style = com.overclocked.launcher.controlcenter.mono(10f, 700, androidx.compose.ui.graphics.Color(0xFF00F0FF)))
                                Spacer(modifier = Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(screenshots) { url ->
                                        val shot = rememberRemoteBitmap(url)
                                        if (shot != null) {
                                            androidx.compose.foundation.Image(
                                                bitmap = shot,
                                                contentDescription = "Screenshot",
                                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                                modifier = Modifier
                                                    .width(128.dp)
                                                    .aspectRatio(16f / 9f)
                                                    .clip(chamfer)
                                            )
                                        }
                                    }
                                }
                            }
                            if (metadata?.sources?.isNotEmpty() == true) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    "Sources: ${metadata.sources.joinToString(", ")}",
                                    style = sans(12f, 500, OverclockedColors.TextMuted)
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CyberDetailBtn(
                                "EXECUTE", accent, true,
                                modifier = Modifier.focusRequester(playFocus),
                                onClick = onPlay,
                            )
                            CyberDetailBtn("EDIT METADATA", accent, false) { editOpen = true }
                            if (metadata?.manualUrl != null) {
                                CyberDetailBtn("OPEN MANUAL", accent, false) {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(metadata.manualUrl)))
                                    }
                                }
                            }
                            CyberDetailBtn("CLOSE", accent, false, onClick = onDismiss)
                        }
                        ModalHints(
                            listOf(
                                ControllerHint("A", "Select", MenuSheetColors.Green),
                                ControllerHint("B", "Back", OverclockedColors.Bad)
                            ),
                            Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }
        }
    }
    if (editOpen) {
        EditMetadataDialog(
            metadata = metadata,
            onSave = { edited ->
                onSaveMetadata(edited)
                editOpen = false
            },
            onDismiss = { editOpen = false }
        )
    }
}

@Composable
private fun CyberDetailBtn(
    label: String,
    accent: androidx.compose.ui.graphics.Color,
    primary: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = com.overclocked.launcher.ui.theme.ChamferShape(6.dp)
    Box(
        modifier
            .clip(shape)
            .background(if (primary) accent else androidx.compose.ui.graphics.Color.Transparent)
            .border(1.dp, accent.copy(alpha = 0.7f), shape)
            .focusOutline(0.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            label,
            style = sans(12f, 800, if (primary) accent.readableOn() else androidx.compose.ui.graphics.Color(0xFF00F0FF))
        )
    }
}

/**
 * One remote screenshot / fan-art image, downloaded once into
 * Rift Launcher/ScreenScraperDB (0.5.0) and decoded at [maxDim]. A failed
 * download just yields null — the strip skips it.
 */
@Composable
private fun rememberRemoteBitmap(url: String, maxDim: Int = 512): ImageBitmap? {
    val context = LocalContext.current
    var bitmap by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url) {
        bitmap = withContext(Dispatchers.IO) {
            // 0.5.0: cached in Rift Launcher/ScreenScraperDB (or the folder of
            // whichever source the URL belongs to), not filesDir/metadata-cache.
            runCatching {
                com.overclocked.launcher.data.RemoteImageCache.bitmap(context, url, maxDim)?.asImageBitmap()
            }.getOrNull()
        }
    }
    return bitmap
}

/** Hand-edit dialog for one game's metadata (B72). */
@Composable
private fun EditMetadataDialog(
    metadata: GameMetadata?,
    onSave: (GameMetadata) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalAccentColor.current
    var description by remember { mutableStateOf(metadata?.description ?: "") }
    var releaseYear by remember { mutableStateOf(metadata?.releaseYear?.toString() ?: "") }
    var developer by remember { mutableStateOf(metadata?.developer ?: "") }
    var publisher by remember { mutableStateOf(metadata?.publisher ?: "") }
    var genres by remember { mutableStateOf(metadata?.displayGenres?.joinToString(", ") ?: "") }
    var players by remember { mutableStateOf(metadata?.players ?: "") }
    var rating by remember { mutableStateOf(metadata?.rating?.toString() ?: "") }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = OverclockedColors.TextPrimary,
        unfocusedTextColor = OverclockedColors.TextPrimary,
        focusedBorderColor = accent,
        unfocusedBorderColor = OverclockedColors.CardElevated,
        cursorColor = accent
    )
    val firstFieldFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit metadata", color = OverclockedColors.TextPrimary, style = OverclockedTypography.headlineSmall) },
        text = {
            val dialogView = androidx.compose.ui.platform.LocalView.current
            LaunchedEffect(Unit) {
                kotlinx.coroutines.delay(50)
                runCatching {
                    if (dialogView.isInTouchMode) dialogView.requestFocusFromTouch()
                    firstFieldFocus.requestFocus()
                }
            }
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Your edits stick. A later scrape only fills in fields you left blank.",
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = description, onValueChange = { description = it },
                    label = { Text("Description", color = OverclockedColors.TextMuted) },
                    minLines = 3, maxLines = 6,
                    modifier = Modifier.fillMaxWidth().focusRequester(firstFieldFocus), colors = fieldColors
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = releaseYear, onValueChange = { releaseYear = it },
                    label = { Text("Release year", color = OverclockedColors.TextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(), colors = fieldColors
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = developer, onValueChange = { developer = it },
                    label = { Text("Developer", color = OverclockedColors.TextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(), colors = fieldColors
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = publisher, onValueChange = { publisher = it },
                    label = { Text("Publisher", color = OverclockedColors.TextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(), colors = fieldColors
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = genres, onValueChange = { genres = it },
                    label = { Text("Genres (comma-separated)", color = OverclockedColors.TextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(), colors = fieldColors
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = players, onValueChange = { players = it },
                    label = { Text("Players (e.g. Single-player)", color = OverclockedColors.TextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(), colors = fieldColors
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = rating, onValueChange = { rating = it },
                    label = { Text("Rating, 0–10", color = OverclockedColors.TextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(), colors = fieldColors
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val genreList = genres.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                onSave(
                    (metadata ?: GameMetadata()).copy(
                        description = description.trim().ifBlank { null },
                        releaseYear = releaseYear.trim().toIntOrNull(),
                        developer = developer.trim().ifBlank { null },
                        publisher = publisher.trim().ifBlank { null },
                        genres = genreList,
                        genre = genreList.firstOrNull() ?: metadata?.genre,
                        players = players.trim().ifBlank { null },
                        rating = rating.trim().toDoubleOrNull()?.coerceIn(0.0, 10.0),
                        ratingSource = if (rating.trim().toDoubleOrNull() != null) "Hand-edited" else metadata?.ratingSource,
                        userEdited = true,
                        fetchedEpochMs = System.currentTimeMillis()
                    )
                )
            }) { Text("Save", color = accent, style = OverclockedTypography.labelLarge) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = OverclockedColors.TextMuted, style = OverclockedTypography.labelLarge)
            }
        },
        containerColor = SheetGlass,
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
    )
}
