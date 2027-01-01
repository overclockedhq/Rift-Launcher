package com.overclocked.launcher.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.overclocked.launcher.ui.theme.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.readableOn

/**
 * One game row, shared by the console games menu and the
 * all-games detail popup (v0.1.4): title, playtime if any, and the
 * emulator it will launch with. Tap launches immediately (one-tap
 * launch); long-press opens the game's options menu. The press
 * highlight is clipped to the row's own rounded corners.
 *
 * v0.1.5: scraped / custom artwork shows as a thumbnail on the left
 * when the game has it (item 19).
 *
 * v0.4.5 (wave 1): [onYPress] — Y on a focused row opens the game's
 * detail menu, the same sheet the long-press "Game details" opens.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GameRowCard(
    game: GameEntry,
    emulatorLabel: String,
    playedMinutes: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    artworkPath: String? = null,
    // Per-tile artwork fit (v0.1.8, item 12b).
    artworkFit: com.overclocked.launcher.data.ArtworkFit =
        com.overclocked.launcher.data.ArtworkFit.DEFAULT,
    onYPress: (() -> Unit)? = null,
    // R3 hotfix (Dec 20): while a detail/menu layer sits
    // above this row, Y must NOT be consumed here — a
    // consumed Y re-opens the same detail (a no-op) and
    // starves the detail's Y counter fallback, which is
    // how console detail Y stayed dead. Returning false
    // lets the press reach the activity counter.
    ySuspended: Boolean = false,
    // Variant A list parity: mockup meta under the title
    // (replaces the hours line) and a NEW tag beside it.
    metaText: String? = null,
    isNew: Boolean = false,
    // B63: favorited games wear a small star badge on the bottom
    // right of their artwork thumbnail.
    isFavorite: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val art = rememberArtworkBitmap(context, artworkPath, maxDim = 640)
    // Rift Resume: cracked edge on the thumbnail when this game
    // is the running session (rows carry no chip).
    val resumeUi = LocalResumeUi.current
    val resumeKey = if (game.id.startsWith("app:")) game.id else "game:${game.id}"
    val resumeIndicator = resumeUi?.indicatorVisible(resumeKey, null) == true
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .registerResumeTile(resumeKey)
            .onPreviewKeyEvent { e ->
                if (e.key != androidx.compose.ui.input.key.Key.ButtonY || ySuspended) return@onPreviewKeyEvent false
                if (e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) {
                    onYPress?.invoke()
                }
                true
            }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        colors = CardDefaults.cardColors(containerColor = OverclockedColors.CardElevated)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (art != null) {
                // B63: the star badge sits on the bottom right of the
                // artwork thumbnail.
                Box(modifier = Modifier.size(48.dp)) {
                    ArtworkImage(
                        bitmap = art,
                        fit = artworkFit,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(8.dp))
                    )
                    if (resumeIndicator && resumeUi != null) {
                        RunningIndicator(
                            modifier = Modifier.fillMaxSize(),
                            sealStartMs = resumeUi.sealStartFor(resumeKey, null),
                            seed = resumeKey,
                            targetKey = resumeKey,
                        )
                    }
                    if (isFavorite) {
                        Box(
                            Modifier.align(Alignment.BottomEnd)
                                .size(18.dp)
                                .background(Color.Black.copy(alpha = 0.55f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.Star,
                                contentDescription = "Favorite",
                                tint = OverclockedColors.Warn,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        game.title,
                        style = OverclockedTypography.bodyLarge,
                        color = OverclockedColors.TextPrimary,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isNew) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            Modifier
                                .background(LocalAccentColor.current, RoundedCornerShape(999.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                "NEW",
                                style = com.overclocked.launcher.controlcenter.mono(8.5f, 800, LocalAccentColor.current.readableOn(), 0.08f),
                                maxLines = 1
                            )
                        }
                    }
                    // B63: no artwork to badge — the star rides next
                    // to the title instead, so a favorite still shows.
                    if (isFavorite && art == null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            Icons.Filled.Star,
                            contentDescription = "Favorite",
                            tint = OverclockedColors.Warn,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                if (metaText != null) {
                    Text(
                        metaText,
                        style = OverclockedTypography.labelSmall,
                        color = OverclockedColors.TextMuted,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                } else if (playedMinutes > 0) {
                    Text(
                        "${formatPlaytime(playedMinutes)} played",
                        style = OverclockedTypography.labelSmall,
                        color = OverclockedColors.TextMuted
                    )
                }
            }
            // HQ compat (Variant B): dot + label at the row end.
            HqCompatBadge(game, modifier = Modifier.padding(end = 10.dp))
            Text(
                emulatorLabel,
                style = OverclockedTypography.labelSmall,
                color = LocalAccentColor.current
            )
        }
    }
}

/**
 * The long-press options for one game, shared by the console games
 * menu and the all-games popup. "Play" launches immediately with the
 * game's resolved emulator; "Change emulator" opens the emulator
 * picker, where a new choice becomes that game's remembered override
 * (and beats the console default for that game); "Change artwork" /
 * "Scrape artwork" set the game's tile art (v0.1.5, item 19) — the
 * scrape prompts for the SteamGridDB key when none is set. "Open file"
 * only appears when the game has a file URI to open.
 *
 * v0.1.8: "Browse artwork…" opens the SteamGridDB browser to pick
 * an image directly (item 7), and "Artwork fit…" adjusts how the art
 * fits the tile — Fill / Fit + zoom, per tile (item 12b).
 */
fun gameMenuOptions(
    game: GameEntry,
    onPlay: () -> Unit,
    onChangeEmulator: () -> Unit,
    onPin: () -> Unit,
    onEmulatorInfo: () -> Unit,
    onOpenFile: (() -> Unit)?,
    onHide: () -> Unit,
    onChangeArtwork: (() -> Unit)? = null,
    onScrapeArtwork: (() -> Unit)? = null,
    onBrowseArtwork: (() -> Unit)? = null,
    onArtworkFit: (() -> Unit)? = null,
    // v0.4.5 (wave 1): open the Y detail menu for the game.
    onDetails: (() -> Unit)? = null,
    onReportCompat: (() -> Unit)? = null,
): List<MenuOption> = buildList {
    add(MenuOption("Play", onPlay))
    if (onDetails != null) {
        add(MenuOption("Details", onDetails))
    }
    add(MenuOption(if (game.system == com.overclocked.launcher.data.GameSystem.PC) "Change front-end" else "Change emulator", onChangeEmulator))
    add(MenuOption("Pin", onPin))
    add(MenuOption("Emulator info", onEmulatorInfo))
    if (onOpenFile != null) {
        add(MenuOption("Open file location", onOpenFile))
    }
    add(MenuOption("Hide", onHide))
    if (onReportCompat != null) {
        add(MenuOption("Report how it ran", onReportCompat))
    }
    if (onChangeArtwork != null) {
        add(MenuOption("Change artwork", onChangeArtwork))
    }
    if (onScrapeArtwork != null) {
        add(MenuOption("Scrape artwork", onScrapeArtwork))
    }
    if (onBrowseArtwork != null) {
        add(MenuOption("Browse artwork", onBrowseArtwork))
    }
    if (onArtworkFit != null) {
        add(MenuOption("Artwork fit", onArtworkFit))
    }
}

/** Games of one console, recently played first, then never-played A to Z. */
fun gamesRecentlyPlayedFirst(
    games: List<GameEntry>,
    playtime: Map<String, com.overclocked.launcher.data.PlaytimeEntry>,
): List<GameEntry> = games.sortedWith(
    compareByDescending<GameEntry> { playtime["game:${it.id}"]?.lastPlayedEpochMs ?: 0L }
        .thenBy { it.title.lowercase() }
)
