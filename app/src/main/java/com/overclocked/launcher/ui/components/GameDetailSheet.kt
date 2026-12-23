package com.overclocked.launcher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.overclocked.launcher.ui.theme.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.key
import kotlinx.coroutines.launch
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.input.key.onPreviewKeyEvent

import androidx.compose.ui.window.DialogProperties
import com.overclocked.launcher.clustertune.ClusterTune
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameFanMode
import com.overclocked.launcher.data.GameMetadata
import com.overclocked.launcher.data.Milestones
import com.overclocked.launcher.data.Playlist
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.readableOn
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * v0.4.5 (wave 1): the Y game-detail menu — the v1 foundation for the
 * fuller Cover Flow detail view coming in wave 2. Pressing Y on a game
 * in the All Games tab opens this panel: the game's metadata
 * (description, system, emulator, playtime, last played, sessions),
 * its Rift-native milestones, its performance profile (per-game drive
 * mode + fan mode, default = follow the global setting), the manual
 * "Mark as beaten" toggle, playlist membership, and the existing
 * actions (launch, change emulator, pin, artwork, hide).
 *
 * Nothing here is invented: a field stays blank when its source has
 * nothing to offer, and milestones come only from tracked play data.
 */
@Composable
fun GameDetailSheet(
    game: GameEntry,
    metadata: GameMetadata?,
    emulatorLabel: String,
    playtime: PlaytimeEntry?,
    gameDriveMode: ClusterTune.DriveMode?,
    gameFanMode: GameFanMode?,
    beaten: Boolean,
    playlists: List<Playlist>,
    artworkPath: String? = null,
    onPlay: () -> Unit,
    onChangeEmulator: () -> Unit,
    onPinGame: () -> Unit,
    onHideGame: () -> Unit,
    onChangeArtwork: () -> Unit = {},
    onScrapeArtwork: () -> Unit = {},
    onBrowseArtwork: () -> Unit = {},
    onDriveModeSelected: (ClusterTune.DriveMode?) -> Unit = {},
    onFanModeSelected: (GameFanMode?) -> Unit = {},
    onToggleBeaten: () -> Unit = {},
    onAddToPlaylist: (String) -> Unit = {},
    onCreatePlaylist: (String) -> Unit = {},
    onFetchMetadata: () -> Unit = {},
    // B63: the favorite star next to the title — the caller toggles
    // this game's (or app's, for "app:" entries) favorite flag.
    onToggleFavorite: () -> Unit = {},
    // B72: open the fuller detail screen (Cover Flow's target).
    onOpenFullDetails: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val accent = LocalAccentColor.current
    val context = LocalContext.current
    val art = rememberArtworkBitmap(context, artworkPath, maxDim = 768)
    val milestones = remember(playtime) { Milestones.forGame(playtime, game.title) }
    val unlockedCount = milestones.count { it.unlocked }
    val lastPlayed = playtime?.lastPlayedEpochMs?.takeIf { it > 0 }?.let {
        SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(it))
    } ?: "Never"
    var playlistMenuOpen by remember { mutableStateOf(false) }
    var newPlaylistOpen by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    // B63: the star next to the title — this game's (or app's, for
    // "app:" entries) favorite flag, from the DataStore sets.
        // Scroll fix: the right column scrolls again, so D-pad up/down and the right stick reach the full description.
    val scrollState = rememberScrollState()
    // Bug 17: entry focus claim for Play (retrying, logged —
    // Shelf Shift's claim discipline).
    val playFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(game.id) {
        kotlinx.coroutines.delay(80)
        repeat(6) { attempt ->
            val ok = runCatching { playFocus.requestFocus(); true }.getOrDefault(false)
            RiftEditFocus.log("detailSheet entry try $attempt req=$ok game=${game.id}")
            if (ok == true) return@LaunchedEffect
            kotlinx.coroutines.delay(80)
        }
    }
    val scrollScope = androidx.compose.runtime.rememberCoroutineScope()
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val scrollStep = with(androidx.compose.ui.platform.LocalDensity.current) { 120.dp.toPx() }
    val favorite = if (game.id.startsWith("app:")) {
        game.id.removePrefix("app:") in LocalFavoriteAppPackages.current
    } else {
        game.id in LocalFavoriteGameIds.current
    }

    // Dec 12 (Chris): the detail popup takes over the screen —
    // artwork and video on the left, the whole overview (About,
    // facts, playtime, milestones, profile, actions) on the right,
    // everything visible at once with no scrolling. Same Dialog
    // sizing as GameDetailScreen.
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val dialogView = androidx.compose.ui.platform.LocalView.current
        androidx.compose.runtime.SideEffect {
            val window = (dialogView.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
            if (window != null) {
                androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
                window.setLayout(
                    android.view.WindowManager.LayoutParams.MATCH_PARENT,
                    android.view.WindowManager.LayoutParams.MATCH_PARENT
                )
            }
        }
                Box(
            modifier = Modifier
                .fillMaxSize()
                .background(OverclockedColors.Background)
                .onPreviewKeyEvent { e ->
                    val down = e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown
                    val key = e.key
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
        ) {
            Row(modifier = Modifier.fillMaxSize().padding(24.dp)) {
                // ---- Left: artwork + video ----
                Column(
                    modifier = Modifier.weight(0.38f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(OverclockedColors.Card)
                    ) {
                        if (art != null) {
                            ArtworkImage(
                                bitmap = art,
                                fit = com.overclocked.launcher.data.ArtworkFit(
                                    com.overclocked.launcher.data.ArtworkFitMode.FIT
                                ),
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                Modifier.fillMaxSize().background(
                                    androidx.compose.ui.graphics.Brush.linearGradient(
                                        listOf(accent.copy(alpha = 0.30f), Color.Transparent)
                                    )
                                )
                            )
                        }
                    }
                    val videoUrl = metadata?.videoUrl
                    when {
                        videoUrl == null -> {
                            Text(
                                "No video yet — add a ScreenScraper or EmuMovies login in Settings → Artwork & SteamGridDB → Metadata sources to fetch gameplay video.",
                                style = sans(12.5f, 500, OverclockedColors.TextMuted, lineHeight = 1.5f)
                            )
                        }
                        videoUrl.contains("youtube.com") || videoUrl.contains("youtu.be") -> {
                            PillButton("▶ Watch trailer on YouTube", onClick = {
                                runCatching {
                                    context.startActivity(
                                        android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(videoUrl))
                                    )
                                }
                            })
                        }
                        else -> {
                            Column {
                                Kicker("GAMEPLAY VIDEO")
                                Spacer(modifier = Modifier.height(6.dp))
                                GamePreviewVideo(
                                    url = videoUrl,
                                    gameId = game.id,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.Black)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.width(24.dp))
                        // ---- Right: the overview scrolls above the pinned actions ----
        Column(
            modifier = Modifier.weight(0.62f).fillMaxHeight()
        ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Kicker("GAME DETAILS")
                            Text(
                                game.title,
                                style = riftTitle(24f, 800, OverclockedColors.TextPrimary),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                // B63: "app:" entries are Android apps, not ROMs.
                                if (game.id.startsWith("app:")) "Android app"
                                else "${game.system.label} · via $emulatorLabel",
                                style = OverclockedTypography.bodyMedium,
                                color = OverclockedColors.TextMuted
                            )
                        }
                        // B63: favorite star — a real focusable target.
                        Box(
                            Modifier.size(44.dp)
                                .clip(CircleShape)
                                .background(if (favorite) accent.copy(alpha = 0.15f) else Color.Transparent)
                                .border(1.dp, if (favorite) accent else Color.White.copy(alpha = 0.15f), CircleShape)
                                .focusOutline()
                                .clickable { onToggleFavorite() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.Star,
                                contentDescription = if (favorite) "Favorited — activate to unfavorite" else "Not favorited — activate to favorite",
                                tint = if (favorite) OverclockedColors.Warn else OverclockedColors.TextMuted,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        CloseButton(onClick = onDismiss)
                    }
                              Column(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(scrollState)) {
            Spacer(modifier = Modifier.height(10.dp))

            // About: full description, scrolls with the column.
                    if (metadata?.description != null) {
                        Text(
                            metadata.description,
                            style = sans(13.5f, 500, OverclockedColors.TextPrimary, lineHeight = 1.55f),
                                            )
                    } else if (metadata?.hasAnything == true) {
                        Text(
                            "No description yet for this game.",
                            style = OverclockedTypography.bodyMedium,
                            color = OverclockedColors.TextMuted
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "No metadata yet.",
                                style = OverclockedTypography.bodyMedium,
                                color = OverclockedColors.TextMuted,
                                modifier = Modifier.weight(1f)
                            )
                            PillButton("Fetch metadata", onClick = onFetchMetadata, small = true)
                        }
                    }
                    // Facts, two to a row.
                    val facts = buildList {
                        metadata?.genre?.let { add("Genre" to it) }
                        metadata?.releaseYear?.let { add("Released" to "$it") }
                        metadata?.developer?.let { add("Developer" to it) }
                        metadata?.publisher?.let { add("Publisher" to it) }
                        metadata?.players?.let { add("Players" to it) }
                        metadata?.hltbMainHours?.let { add("Main story" to "~${it.toInt()}h") }
                    }
                    if (facts.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        facts.chunked(2).take(3).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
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
                                            style = sans(13f, 700, OverclockedColors.TextPrimary),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    // Playtime stats.
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatChip("Played", if ((playtime?.totalMinutes ?: 0) > 0) formatPlaytime(playtime!!.totalMinutes) else "—")
                        StatChip("Sessions", "${playtime?.sessions ?: 0}")
                        StatChip("Last played", lastPlayed)
                        StatChip("Longest session", if ((playtime?.longestSessionMinutes ?: 0) > 0) formatPlaytime(playtime!!.longestSessionMinutes) else "—")
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    // Milestones — first three rows; the rest live
                    // in Full details. Hidden while naming a new
                    // playlist so the field always fits.
                    if (!newPlaylistOpen) {
                        Kicker("MILESTONES · $unlockedCount OF ${milestones.size} UNLOCKED")
                        Spacer(modifier = Modifier.height(6.dp))
                        milestones.take(3).forEach { state ->
                            MilestoneRow(state)
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        if (milestones.size > 3) {
                            Text(
                                "+${milestones.size - 3} more in Full details",
                                style = sans(11.5f, 600, OverclockedColors.TextMuted)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    // Performance profile: per-game drive mode + fan mode.
                    Kicker("PERFORMANCE PROFILE")
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Drive mode", style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextMuted)
                        DetailChip("Default", gameDriveMode == null, chamfered = true) { onDriveModeSelected(null) }
                        ClusterTune.DriveMode.entries.forEach { mode ->
                            DetailChip(mode.label, gameDriveMode == mode, chamfered = true) { onDriveModeSelected(mode) }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Fan mode", style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextMuted)
                        DetailChip("Follow global", gameFanMode == null) { onFanModeSelected(null) }
                        GameFanMode.entries.forEach { mode ->
                            DetailChip(mode.label, gameFanMode == mode) { onFanModeSelected(mode) }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    GameOverlayProfileRow(game.id)
                    Spacer(modifier = Modifier.height(12.dp))

                    // Beaten + playlists.
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DetailChip(
                            if (beaten) "✓ Beaten" else "Mark as beaten",
                            beaten,
                            onClick = onToggleBeaten
                        )
                        Box {
                            DetailChip("Add to playlist", false) { playlistMenuOpen = true }
                            DropdownMenu(
                                expanded = playlistMenuOpen,
                                onDismissRequest = { playlistMenuOpen = false },
                                modifier = Modifier.background(OverclockedColors.Card)
                            ) {
                                playlists.forEach { playlist ->
                                    val inPlaylist = game.id in playlist.gameIds
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                playlist.name + if (inPlaylist) " ✓" else "",
                                                style = OverclockedTypography.bodyLarge,
                                                color = OverclockedColors.TextPrimary
                                            )
                                        },
                                        onClick = {
                                            playlistMenuOpen = false
                                            if (!inPlaylist) onAddToPlaylist(playlist.id)
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "New playlist…",
                                            style = OverclockedTypography.bodyLarge,
                                            color = accent
                                        )
                                    },
                                    onClick = { playlistMenuOpen = false; newPlaylistOpen = true }
                                )
                            }
                        }
                    }
                    if (newPlaylistOpen) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.weight(1f)) {
                                StableTextField(
                                    value = newPlaylistName,
                                    onValueChange = { newPlaylistName = it },
                                    label = "Playlist name"
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            PillButton(
                                "Create",
                                onClick = {
                                    if (newPlaylistName.isNotBlank()) {
                                        onCreatePlaylist(newPlaylistName.trim())
                                        newPlaylistName = ""
                                        newPlaylistOpen = false
                                    }
                                },
                                primary = true,
                                small = true,
                                enabled = newPlaylistName.isNotBlank()
                            )
                        }
                    }

                                Spacer(modifier = Modifier.height(12.dp))
          }

            // Actions, pinned at the bottom.
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Bug 17: entry focus lands on Play,
                        // claimed with retry + log (the sheet
                        // previously had no entry claim at all).
                        PillButton(
                            "Play",
                            onClick = { onDismiss(); onPlay() },
                            primary = true,
                            modifier = Modifier.focusRequester(playFocus)
                        )
                        PillButton("Full details", onClick = onOpenFullDetails)
                        PillButton("Change emulator", onClick = onChangeEmulator)
                        PillButton("Pin to home", onClick = onPinGame)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Change artwork", onClick = onChangeArtwork)
                        PillButton("Scrape artwork", onClick = onScrapeArtwork)
                        PillButton("Browse artwork", onClick = onBrowseArtwork)
                        PillButton("Hide game", onClick = onHideGame)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatChip(label: String, value: String) {
    Column(
        modifier = Modifier
            .background(Color(0xB324232B), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(label, style = sans(10.5f, 700, OverclockedColors.TextMuted))
        Text(value, style = sans(13f, 800, OverclockedColors.TextPrimary), maxLines = 1)
    }
}

@Composable
private fun DetailChip(label: String, selected: Boolean, chamfered: Boolean = false, onClick: () -> Unit) {
    val accent = LocalAccentColor.current
    val chipShape = if (chamfered) com.overclocked.launcher.ui.theme.ClusterTuneChipShape else RoundedCornerShape(999.dp)
    Box(
        modifier = Modifier
            .background(if (selected) accent else Color(0xB324232B), chipShape)
            .border(1.dp, if (selected) accent else Color.White.copy(alpha = 0.08f), chipShape)
            .clip(chipShape)
            .focusOutline()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            label,
            style = sans(12f, 800, if (selected) accent.readableOn() else OverclockedColors.TextPrimary)
        )
    }
}

/** One milestone row: title, progress text, and a progress bar. Unlocked rows get the accent. */
@Composable
fun MilestoneRow(state: Milestones.State, modifier: Modifier = Modifier) {
    val accent = LocalAccentColor.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                (if (state.unlocked) "✓ " else "") + state.def.title,
                style = sans(13f, 800, if (state.unlocked) accent else OverclockedColors.TextPrimary),
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(8.dp))
            Text(
                state.progressText,
                style = sans(11.5f, 600, OverclockedColors.TextMuted),
                maxLines = 1
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "${state.def.points} pts",
                style = sans(11.5f, 800, OverclockedColors.TextMuted),
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        LinearProgressIndicator(
            progress = { state.progressFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = if (state.unlocked) accent else OverclockedColors.TextMuted,
            trackColor = Color(0xB324232B)
        )
        if (state.bestGameTitle != null && state.bestGameTitle.isNotEmpty()) {
            Text(
                state.bestGameTitle,
                style = sans(11f, 600, OverclockedColors.TextMuted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GameOverlayProfileRow(gameId: String) {
    val context = LocalContext.current
    var profile by remember(gameId) {
        mutableStateOf(com.overclocked.launcher.data.GameSessionProfiles.profile(context, gameId))
    }
    Kicker("GAME OVERLAY")
    Spacer(modifier = Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        DetailChip("Follow current", profile?.overlayOn == null) {
            com.overclocked.launcher.data.GameSessionProfiles.set(context, gameId, null)
            profile = null
        }
        DetailChip("Overlay on", profile?.overlayOn == true) {
            val next = com.overclocked.launcher.data.GameOverlayProfile(overlayOn = true, overlayMetrics = profile?.overlayMetrics)
            com.overclocked.launcher.data.GameSessionProfiles.set(context, gameId, next)
            profile = next
        }
        DetailChip("Overlay off", profile?.overlayOn == false) {
            val next = com.overclocked.launcher.data.GameOverlayProfile(overlayOn = false, overlayMetrics = profile?.overlayMetrics)
            com.overclocked.launcher.data.GameSessionProfiles.set(context, gameId, next)
            profile = next
        }
    }
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        "Drive mode and fan mode stay in Performance profile above. Overlay choices apply when this game launches and restore when you return.",
        style = sans(11.5f, 600, OverclockedColors.TextMuted),
    )
}
