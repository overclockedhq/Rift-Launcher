package com.overclocked.launcher.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.overclocked.launcher.ui.theme.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.focusable
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.MoreVert
import com.overclocked.launcher.ui.components.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.focus.FocusDirection
import com.overclocked.launcher.data.ArtworkFit
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameMetadata
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.SteamGridDb
import com.overclocked.launcher.ui.components.ArtworkImage
import com.overclocked.launcher.ui.components.Kicker
import com.overclocked.launcher.ui.components.rememberArtworkBitmap
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.readableOn

/**
 * Dedicated artwork screen (v0.1.6) — its own section of the app,
 * not a popup. The scrape runs here and every game gets a row: the
 * artwork found, the scrape result, and view / pick / re-scrape
 * actions. Also here: which platforms to scrape, the region whose
 * artwork language is preferred, and clearing downloaded media.
 *
 * - Platform selection: "All platforms" or individual platforms.
 *   Only platforms with linked ROM folders or games are offered.
 * - Region: US / EU / JP / ROK (Korea). SteamGridDB's grids carry a
 *   `language` tag; the scrape prefers artwork in the region's
 *   language and falls back to any artwork when none matches.
 * - Clear downloaded media: deletes the cached scraped images (with
 *   a confirm step). Custom-picked images (SAF) are never touched.
 * - Rows also show the scraped HowLongToBeat main-story time when
 *   metadata was fetched for the game.
 *
 * v0.2.2, bug 32 — tightened to the artwork browser mockup and the
 * Cocoon FE "Folder artwork" reference
 * (`design-reference/cocoon-folder-artwork.png`, notes in
 * `steamgrid-artwork-0.2.2.md`): layout and feel only, our own
 * Overclocked identity. Back link, search pill, 3-column pick cards
 * (crisp art, no matte overlay), and a Scrape / Close footer — the
 * same language as the browser, so the scrape flow feels cleaner and
 * less cluttered. The per-game actions live on each card: Scrape and
 * Browse up front, the rest (Pick image, Fit, Remove, Fetch details)
 * under a "···" menu.
 *
 * "Platforms to scrape" now lists ONLY platforms the user actually
 * has games for: the list is derived from the scanned library
 * ([games]) on every composition, so adding a game to a folder
 * populates its platform automatically, and a platform with no games
 * never appears (no Dreamcast option without Dreamcast games). A
 * stored selection that names a platform with no games any more is
 * pruned back to the platforms that have games.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArtworkScreen(
    games: List<GameEntry>,
    gameArtwork: Map<String, String>,
    consoleArtwork: Map<String, String>,
    // v0.2.3, bug 41: the Hero / Logo slots, to show which are set.
    gameHeroArtwork: Map<String, String> = emptyMap(),
    gameLogoArtwork: Map<String, String> = emptyMap(),
    consoleHeroArtwork: Map<String, String> = emptyMap(),
    consoleLogoArtwork: Map<String, String> = emptyMap(),
    gameMetadata: Map<String, GameMetadata>,
    outcomes: Map<String, SteamGridDb.ScrapeOutcome>,
    scraping: Boolean,
    scrapeProgress: String?,
    scrapeStatus: String?,
    keyValid: Boolean?,
    keyBlank: Boolean,
    scrapeRegion: SteamGridDb.ArtworkRegion,
    onScrapeRegionSelected: (SteamGridDb.ArtworkRegion) -> Unit,
    availablePlatforms: List<GameSystem>,
    selectedPlatforms: Set<String>,
    onSelectedPlatformsChanged: (Set<String>) -> Unit,
    onScrapeAll: () -> Unit,
    /** B76: artwork types the bulk scraper skips ("BOX", "HERO", "LOGO", "ICON", "SPINE"); the rest are on. "METADATA" is the game-info scrape (description, year, developer, publisher, genres, players) — off skips the standalone metadata fetch in the bulk scrape. */
    scrapeTypesOff: Set<String> = emptySet(),
    onScrapeTypesOffChanged: (Set<String>) -> Unit = {},
    onScrapeGame: (GameEntry) -> Unit,
    onScrapeConsole: (GameSystem) -> Unit,
    onPickGameArtwork: (GameEntry) -> Unit,
    onPickConsoleArtwork: (GameSystem) -> Unit,
    // Browse SteamGridDB and pick an image directly (v0.1.8, item 7).
    onBrowseGameArtwork: (GameEntry) -> Unit = {},
    onBrowseConsoleArtwork: (GameSystem) -> Unit = {},
    // Per-tile artwork fit editor (v0.1.8, item 12b).
    onOpenGameArtworkFit: (GameEntry) -> Unit = {},
    onOpenConsoleArtworkFit: (GameSystem) -> Unit = {},
    gameArtworkFit: Map<String, com.overclocked.launcher.data.ArtworkFit> = emptyMap(),
    consoleArtworkFit: Map<String, com.overclocked.launcher.data.ArtworkFit> = emptyMap(),
    onRemoveGameArtwork: (GameEntry) -> Unit,
    onRemoveConsoleArtwork: (GameSystem) -> Unit,
    onFetchMetadata: (GameEntry) -> Unit,
    onClearDownloadedMedia: () -> Unit,
    cachedMediaCount: Int,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
    bottomClearance: Dp = 0.dp,
    /** Render-test hook: start with the list scrolled to this item. */
    previewFirstIndex: Int = 0,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    var viewingArtwork by remember { mutableStateOf<String?>(null) }
    var clearConfirmOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeSearch by remember { mutableStateOf("") }

    BackHandler(enabled = true) { onBack() }

    if (com.overclocked.launcher.ui.theme.isGlassTheme()) {
        ArtworkGameListRedesign(
            games = games,
            gameArtwork = gameArtwork,
            outcomes = outcomes,
            scraping = scraping,
            scrapeStatus = scrapeStatus,
            searchQuery = searchQuery,
            onSearch = { searchQuery = it; activeSearch = it },
            selectedPlatforms = selectedPlatforms,
            onBrowse = onBrowseGameArtwork,
            onScrape = onScrapeGame,
            onScrapeAll = onScrapeAll,
            onBack = onBack,
            modifier = modifier,
        )
        return
    }

    // v0.2.2, bug 32: platforms to scrape come from the scanned
    // library only — a platform appears the moment its first game
    // lands, and never appears without one. [availablePlatforms]
    // (linked folders OR games, from the caller) is deliberately
    // not used for the list any more: a linked folder with no games
    // in it yet is not something to scrape.
    val platformsWithGames = remember(games) {
        games.map { it.system }.distinct()
    }
    // Prune a stored selection that names platforms with no games
    // any more (e.g. a folder was unlinked) — the empty selection
    // means "All platforms" and is never touched.
    LaunchedEffect(selectedPlatforms, platformsWithGames) {
        if (selectedPlatforms.isNotEmpty()) {
            val pruned = selectedPlatforms.intersect(
                platformsWithGames.map { it.name }.toSet()
            )
            if (pruned != selectedPlatforms) onSelectedPlatformsChanged(pruned)
        }
    }

    // Games grouped by platform, in library order; only the selected
    // platforms' games are listed when a selection is active, and the
    // search pill filters by title.
    val shownGames = games.filter {
        (selectedPlatforms.isEmpty() || it.system.name in selectedPlatforms) &&
            (activeSearch.isBlank() || it.title.contains(activeSearch, ignoreCase = true))
    }
    val systemsWithGames = games.map { it.system }.distinct()
    val shownConsoles = (systemsWithGames + consoleArtwork.keys.mapNotNull {
        runCatching { GameSystem.valueOf(it) }.getOrNull()
    }).distinct().filter {
        (selectedPlatforms.isEmpty() || it.name in selectedPlatforms) &&
            (activeSearch.isBlank() || it.label.contains(activeSearch, ignoreCase = true))
    }

    // Browser-mockup sub-screen padding: 14dp top, 16dp sides, 12dp bottom.
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OverclockedColors.Background)
            // v0.3.0: the redesign's soft accent wash, still opaque.
            .background(
                androidx.compose.ui.graphics.Brush.radialGradient(
                    listOf(com.overclocked.launcher.ui.theme.LocalAccentColor.current.copy(alpha = 0.10f), androidx.compose.ui.graphics.Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(0f, 0f),
                    radius = 1400f
                )
            )
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp)
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            state = androidx.compose.foundation.lazy.grid.rememberLazyGridState(initialFirstVisibleItemIndex = previewFirstIndex),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Text(
                        "‹ Back",
                        style = OverclockedTypography.titleMedium,
                        color = accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onBack)
                            .focusOutline()
                            .padding(4.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Kicker("Artwork")
                    Text(
                        "Game artwork",
                        style = OverclockedTypography.titleLarge.copy(
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = OverclockedColors.TextPrimary
                    )
                    Text(
                        "Scrape box art for your library, check the results per game, and manage what is cached.",
                        style = OverclockedTypography.bodyMedium.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = OverclockedColors.TextMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }

            // SteamGridDB key status.
            item(span = { GridItemSpan(maxLineSpan) }) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = com.overclocked.launcher.ui.theme.tileCardColor()),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.08f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "SteamGridDB API key",
                                style = OverclockedTypography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                color = OverclockedColors.TextPrimary
                            )
                            Text(
                                when {
                                    keyBlank -> "No key set. Scraping needs one."
                                    keyValid == true -> "✓ Verified. The key works."
                                    keyValid == false -> "Key was rejected. Check it in Settings."
                                    else -> "Not tested yet."
                                },
                                style = OverclockedTypography.bodyMedium,
                                color = if (keyValid == true) accent else OverclockedColors.TextMuted
                            )
                        }
                        if (keyBlank || keyValid == false) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = onOpenSettings,
                                colors = ButtonDefaults.buttonColors(containerColor = accent)
                            ) {
                                Text("Open Settings", color = accent.readableOn(), style = OverclockedTypography.labelLarge)
                            }
                        }
                    }
                }
            }

            // Search pill (browser mockup .art-search): filters the
            // games and consoles below by name.
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            textStyle = OverclockedTypography.bodyMedium, // v0.2.3, bug 42
                            placeholder = {
                                Text(
                                    "Search your library",
                                    style = OverclockedTypography.bodyMedium.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = OverclockedColors.TextMuted
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { activeSearch = searchQuery }),
                            modifier = Modifier
                                .weight(1f)
                                .focusOutline(),
                            shape = RoundedCornerShape(11.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = OverclockedColors.TextPrimary,
                                unfocusedTextColor = OverclockedColors.TextPrimary,
                                focusedContainerColor = OverclockedColors.Card,
                                unfocusedContainerColor = OverclockedColors.Card,
                                focusedBorderColor = accent,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.08f),
                                cursorColor = accent
                            )
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Button(
                            onClick = { activeSearch = searchQuery },
                            enabled = searchQuery.isNotBlank() && !scraping,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = OverclockedColors.CardElevated,
                                contentColor = OverclockedColors.TextPrimary,
                                disabledContainerColor = OverclockedColors.CardElevated,
                                disabledContentColor = OverclockedColors.TextMuted
                            ),
                            border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.08f)),
                            shape = RoundedCornerShape(999.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                            modifier = Modifier.focusOutline()
                        ) {
                            Text(
                                "Search",
                                style = OverclockedTypography.bodyMedium.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                        if (activeSearch.isNotBlank()) {
                            Spacer(modifier = Modifier.size(8.dp))
                            TextButton(onClick = { searchQuery = ""; activeSearch = "" }) {
                                Text("Clear", style = OverclockedTypography.labelMedium, color = accent)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }

            // Region — which artwork language to prefer (dropdown for
            // a multi-choice setting, v0.2.2 settings polish).
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Text(
                        "Artwork region",
                        style = OverclockedTypography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                        color = OverclockedColors.TextPrimary
                    )
                    Text(
                        "Prefers box art in the region's language when SteamGridDB has it; falls back to any art otherwise.",
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    RegionDropdown(
                        value = scrapeRegion,
                        onSelect = onScrapeRegionSelected
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // B76: which artwork types the bulk scraper fetches. Box art and Spines are on by default.
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Text(
                        "Artwork to scrape",
                        style = OverclockedTypography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                        color = OverclockedColors.TextPrimary
                    )
                    Text(
                        "Box art is the portrait cover from SteamGridDB. Spines come from ScreenScraper (its box-2D-side art); when ScreenScraper has none, the spine is drawn from the edge of the box art. Metadata is the game info, description, year, developer, publisher, genres and players, fetched ScreenScraper-first, with other sources filling gaps.",
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 12.dp)
                    ) {
                        listOf("BOX" to "Box art", "HERO" to "Heroes", "LOGO" to "Logos", "ICON" to "Icons", "SPINE" to "Spines", "METADATA" to "Metadata").forEach { (id, label) ->
                            ChoiceChip(
                                label = label,
                                selected = id !in scrapeTypesOff,
                                onClick = {
                                    val next = scrapeTypesOff.toMutableSet()
                                    if (id in next) next.remove(id) else next.add(id)
                                    onScrapeTypesOffChanged(next)
                                }
                            )
                        }
                    }
                }
            }

            // Platform selection — only platforms with games.
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Text(
                        "Platforms to scrape",
                        style = OverclockedTypography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                        color = OverclockedColors.TextPrimary
                    )
                    Text(
                        if (platformsWithGames.isEmpty()) {
                            "No games in the library yet. Link a ROM folder first."
                        } else {
                            "Only platforms with games are listed. A platform appears when its first game is added."
                        },
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 12.dp)
                    ) {
                        ChoiceChip(
                            label = "All platforms",
                            selected = selectedPlatforms.isEmpty(),
                            onClick = { onSelectedPlatformsChanged(emptySet()) }
                        )
                        platformsWithGames.forEach { system ->
                            val count = games.count { it.system == system }
                            ChoiceChip(
                                label = "${system.label} ($count)",
                                selected = system.name in selectedPlatforms,
                                onClick = {
                                    val next = selectedPlatforms.toMutableSet()
                                    if (system.name in next) next.remove(system.name) else next.add(system.name)
                                    onSelectedPlatformsChanged(next)
                                }
                            )
                        }
                    }
                }
            }

            // Per-game pick cards.
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    "Games (${shownGames.size})",
                    style = OverclockedTypography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    color = OverclockedColors.TextPrimary
                )
            }
            if (shownGames.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        if (games.isEmpty()) {
                            "No games here yet. Link a ROM folder first, then come back to scrape."
                        } else {
                            "No games match that search."
                        },
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextMuted
                    )
                }
            } else {
                items(shownGames, key = { it.id }) { game ->
                    val artPath = gameArtwork[game.id]
                    val outcome = outcomes["game:${game.id}"]
                    val metadata = gameMetadata[game.id]
                    ArtworkPickCard(
                        title = game.title,
                        subtitle = buildString {
                            append(game.system.label)
                            val status = when {
                                outcome != null -> outcomeLabel(outcome)
                                artPath != null -> "Artwork set"
                                else -> "Not scraped yet"
                            }
                            append(" · $status")
                            // v0.2.3, bug 41: which extra slots are set.
                            if (gameHeroArtwork[game.id] != null) append(" · Hero ✓")
                            if (gameLogoArtwork[game.id] != null) append(" · Logo ✓")
                            metadata?.hltbMainHours?.let { append(" · ~${formatHours(it)} main story") }
                        },
                        artPath = artPath,
                        scraping = scraping,
                        onView = { artPath?.let { viewingArtwork = it } },
                        artFit = gameArtworkFit[game.id] ?: ArtworkFit.DEFAULT,
                        onRescrape = { onScrapeGame(game) },
                        onPick = { onPickGameArtwork(game) },
                        onBrowse = { onBrowseGameArtwork(game) },
                        onArtworkFit = { onOpenGameArtworkFit(game) },
                        onRemove = if (artPath != null) ({ onRemoveGameArtwork(game) }) else null,
                        onFetchDetails = if (metadata == null) ({ onFetchMetadata(game) }) else null
                    )
                }
            }

            // Console pick cards.
            if (shownConsoles.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            "Consoles",
                            style = OverclockedTypography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                            color = OverclockedColors.TextPrimary
                        )
                    }
                }
                items(shownConsoles, key = { "console:${it.name}" }) { system ->
                    val artPath = consoleArtwork[system.name]
                    val outcome = outcomes["console:${system.name}"]
                    ArtworkPickCard(
                        title = system.label,
                        subtitle = when {
                            outcome != null -> outcomeLabel(outcome)
                            artPath != null -> "Artwork set"
                            else -> "Not scraped yet"
                        } + (if (consoleHeroArtwork[system.name] != null) " · Hero ✓" else "") +
                            (if (consoleLogoArtwork[system.name] != null) " · Logo ✓" else ""), // v0.2.3, bug 41
                        artPath = artPath,
                        scraping = scraping,
                        onView = { artPath?.let { viewingArtwork = it } },
                        artFit = consoleArtworkFit[system.name] ?: ArtworkFit.DEFAULT,
                        onRescrape = { onScrapeConsole(system) },
                        onPick = { onPickConsoleArtwork(system) },
                        onBrowse = { onBrowseConsoleArtwork(system) },
                        onArtworkFit = { onOpenConsoleArtworkFit(system) },
                        onRemove = if (artPath != null) ({ onRemoveConsoleArtwork(system) }) else null,
                        onFetchDetails = null
                    )
                }
            }

            // Clear downloaded media.
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Spacer(modifier = Modifier.height(20.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = com.overclocked.launcher.ui.theme.tileCardColor()),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.08f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "Downloaded media",
                                style = OverclockedTypography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                color = OverclockedColors.TextPrimary
                            )
                            Text(
                                "$cachedMediaCount cached image${if (cachedMediaCount == 1) "" else "s"} from scraping. " +
                                    "Clearing removes the downloaded files; images you picked yourself are never touched.",
                                style = OverclockedTypography.bodyMedium,
                                color = OverclockedColors.TextMuted
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { clearConfirmOpen = true },
                                enabled = cachedMediaCount > 0 && !scraping,
                                colors = ButtonDefaults.buttonColors(containerColor = OverclockedColors.Bad)
                            ) {
                                Text("Clear downloaded media", color = Color.White, style = OverclockedTypography.labelLarge)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(bottomClearance))
                }
            }
        }

        // Footer (browser mockup .art-browser-foot): scrape progress
        // above the pill row — Scrape all artwork, then Close.
        if (scrapeProgress != null) {
            Text(scrapeProgress, style = OverclockedTypography.bodyMedium, color = accent)
        }
        if (scrapeStatus != null) {
            Text(scrapeStatus, style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextMuted)
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = onScrapeAll,
                enabled = !scraping,
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                shape = RoundedCornerShape(999.dp),
                contentPadding = PaddingValues(horizontal = 13.dp, vertical = 7.dp),
                modifier = Modifier.focusOutline()
            ) {
                Text(
                    if (scraping) "Scraping…"
                    else if ("METADATA" !in scrapeTypesOff &&
                        listOf("BOX", "HERO", "LOGO", "ICON", "SPINE").all { it in scrapeTypesOff }
                    ) "Scrape metadata"
                    else "Scrape all artwork",
                    style = OverclockedTypography.bodyMedium.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = accent.readableOn()
                )
            }
            Button(
                onClick = onBack,
                colors = ButtonDefaults.buttonColors(
                    containerColor = OverclockedColors.CardElevated,
                    contentColor = OverclockedColors.TextPrimary
                ),
                border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.08f)),
                shape = RoundedCornerShape(999.dp),
                contentPadding = PaddingValues(horizontal = 13.dp, vertical = 7.dp),
                modifier = Modifier.focusOutline()
            ) {
                Text(
                    "Close",
                    style = OverclockedTypography.bodyMedium.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                )
            }
        }
    }

    // Full-size artwork viewer.
    viewingArtwork?.let { path ->
        val bitmap = rememberArtworkBitmap(context, path)
        AlertDialog(
            onDismissRequest = { viewingArtwork = null },
            title = { Text("Artwork", color = OverclockedColors.TextPrimary, style = OverclockedTypography.headlineSmall) },
            text = {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = "Game artwork",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(
                        "Could not load this image.",
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextMuted
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { viewingArtwork = null }) { Text("Close", color = accent, style = OverclockedTypography.labelLarge) }
            },
            containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
        )
    }

    // Clear-media confirm step.
    if (clearConfirmOpen) {
        AlertDialog(
            onDismissRequest = { clearConfirmOpen = false },
            title = { Text("Clear downloaded media?", color = OverclockedColors.TextPrimary, style = OverclockedTypography.headlineSmall) },
            text = {
                Text(
                    "This deletes $cachedMediaCount cached image${if (cachedMediaCount == 1) "" else "s"} " +
                        "downloaded by scraping. Games keep working. They just lose their box art until you scrape again. " +
                        "Images you picked yourself are not affected.",
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    clearConfirmOpen = false
                    onClearDownloadedMedia()
                }) { Text("Delete", color = OverclockedColors.Bad, style = OverclockedTypography.labelLarge) }
            },
            dismissButton = {
                TextButton(onClick = { clearConfirmOpen = false }) { Text("Cancel", color = OverclockedColors.TextMuted, style = OverclockedTypography.labelLarge) }
            },
            containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
        )
    }
}

private fun outcomeLabel(outcome: SteamGridDb.ScrapeOutcome): String = when (outcome) {
    is SteamGridDb.ScrapeOutcome.Found -> "Artwork found"
    SteamGridDb.ScrapeOutcome.NoMatch -> "No match on SteamGridDB"
    SteamGridDb.ScrapeOutcome.NoImage -> "No artwork on SteamGridDB"
    SteamGridDb.ScrapeOutcome.AuthFailed -> "Key rejected. Check Settings"
    SteamGridDb.ScrapeOutcome.NetworkError -> "Couldn't reach SteamGridDB"
    is SteamGridDb.ScrapeOutcome.HttpError -> "SteamGridDB error ${outcome.code}"
}

private fun formatHours(hours: Double): String =
    if (hours % 1.0 == 0.0) "${hours.toInt()}h" else "${"%.1f".format(hours)}h"

/** Region picker as a dropdown pill (v0.2.2 settings polish:
 * dropdowns for multi-choice settings). */
@Composable
private fun RegionDropdown(
    value: SteamGridDb.ArtworkRegion,
    onSelect: (SteamGridDb.ArtworkRegion) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val accent = LocalAccentColor.current
    Box {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(OverclockedColors.CardElevated)
                .clickable { expanded = true }.focusOutline()
                .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                value.label,
                style = OverclockedTypography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = OverclockedColors.TextPrimary
            )
            Icon(
                Icons.Filled.ArrowDropDown,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(OverclockedColors.Card)
        ) {
            SteamGridDb.ArtworkRegion.entries.forEach { region ->
                DropdownMenuItem(
                    text = {
                        Text(
                            region.label,
                            style = OverclockedTypography.bodyLarge,
                            color = if (region == value) accent else OverclockedColors.TextPrimary
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(region)
                    }
                )
            }
        }
    }
}

/**
 * One artwork pick card (v0.2.2, bug 32): the browser mockup's card
 * — artwork on top, then the name in extrabold 11.5sp and a muted
 * 10sp status line underneath. Crisp art, no matte overlay. Tapping
 * the card views the artwork (or opens the browser when none is set);
 * Scrape and Browse sit up front, the rest lives under the "···" menu.
 */
@Composable
private fun ArtworkPickCard(
    title: String,
    subtitle: String,
    artPath: String?,
    scraping: Boolean,
    onView: () -> Unit,
    onRescrape: () -> Unit,
    onPick: () -> Unit,
    // Browse SteamGridDB (v0.1.8, item 7) and per-tile fit (item 12b).
    onBrowse: () -> Unit = {},
    onArtworkFit: () -> Unit = {},
    artFit: com.overclocked.launcher.data.ArtworkFit =
        com.overclocked.launcher.data.ArtworkFit.DEFAULT,
    onRemove: (() -> Unit)?,
    onFetchDetails: (() -> Unit)?
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val bitmap = artPath?.let { rememberArtworkBitmap(context, it) }
    var menuExpanded by remember { mutableStateOf(false) }
    Card(
        onClick = { if (artPath != null) onView() else onBrowse() },
        modifier = Modifier.focusOutline(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = com.overclocked.launcher.ui.theme.tileCardColor()),
        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.08f))
    ) {
        Column {
            if (bitmap != null) {
                ArtworkImage(
                    bitmap = bitmap,
                    fit = artFit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(460f / 215f)
                        .background(OverclockedColors.CardElevated)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(460f / 215f)
                        .background(OverclockedColors.CardElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Text("?", style = OverclockedTypography.titleLarge, color = OverclockedColors.TextMuted)
                }
            }
            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                Text(
                    title,
                    style = com.overclocked.launcher.controlcenter.sans(14f, 800, OverclockedColors.TextPrimary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    subtitle,
                    style = com.overclocked.launcher.controlcenter.sans(11f, 600, OverclockedColors.TextMuted),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // v0.3.1: real pill buttons. Scrape is a quiet glass pill, Browse the
                    // accent pill; both have the pink focus outline.
                    com.overclocked.launcher.ui.components.PillButton(
                        "Scrape", onClick = onRescrape, small = true, enabled = !scraping,
                        modifier = Modifier.weight(1f)
                    )
                    com.overclocked.launcher.ui.components.PillButton(
                        "Browse", onClick = onBrowse, small = true, primary = true,
                        modifier = Modifier.weight(1f)
                    )
                    Box {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = "More artwork actions",
                            tint = OverclockedColors.TextPrimary,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0xCC1E1D24), RoundedCornerShape(999.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(999.dp))
                                .clickable { menuExpanded = true }
                                .focusOutline()
                                .padding(6.dp)
                        )
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            modifier = Modifier.background(OverclockedColors.Card)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Pick image", style = OverclockedTypography.bodyLarge, color = OverclockedColors.TextPrimary) },
                                onClick = { menuExpanded = false; onPick() }
                            )
                            DropdownMenuItem(
                                text = { Text("Fit…", style = OverclockedTypography.bodyLarge, color = OverclockedColors.TextPrimary) },
                                onClick = { menuExpanded = false; onArtworkFit() }
                            )
                            if (onRemove != null) {
                                DropdownMenuItem(
                                    text = { Text("Remove", style = OverclockedTypography.bodyLarge, color = OverclockedColors.TextPrimary) },
                                    onClick = { menuExpanded = false; onRemove() }
                                )
                            }
                            if (onFetchDetails != null) {
                                DropdownMenuItem(
                                    text = { Text("Fetch details", style = OverclockedTypography.bodyLarge, color = OverclockedColors.TextPrimary) },
                                    onClick = { menuExpanded = false; onFetchDetails() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A selectable chip (region / platform). */
@Composable
private fun ChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val accent = LocalAccentColor.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) accent else OverclockedColors.CardElevated)
            .border(1.dp, if (selected) accent else Color.Transparent, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = com.overclocked.launcher.controlcenter.sans(12.5f, 800, if (selected) accent.readableOn() else OverclockedColors.TextPrimary),
        )
    }
}

@Composable
private fun ArtworkGameListRedesign(
    games: List<GameEntry>,
    gameArtwork: Map<String, String>,
    outcomes: Map<String, SteamGridDb.ScrapeOutcome>,
    scraping: Boolean,
    scrapeStatus: String?,
    searchQuery: String,
    onSearch: (String) -> Unit,
    selectedPlatforms: Set<String>,
    onBrowse: (GameEntry) -> Unit,
    onScrape: (GameEntry) -> Unit,
    onScrapeAll: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shown = games.filter {
        (selectedPlatforms.isEmpty() || it.system.name in selectedPlatforms) &&
            (searchQuery.isBlank() || it.title.contains(searchQuery, ignoreCase = true))
    }
    val scale = com.overclocked.launcher.ui.components.rememberFit()
    val accent = LocalAccentColor.current
    val firstCardFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var listHasFocus by remember { mutableStateOf(false) }
    val listHasFocusState = androidx.compose.runtime.rememberUpdatedState(listHasFocus)
    androidx.compose.runtime.LaunchedEffect(shown.firstOrNull()?.id) {
        repeat(16) {
            if (listHasFocusState.value) return@LaunchedEffect
            runCatching { firstCardFocus.requestFocus() }
            kotlinx.coroutines.delay(50L)
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(com.overclocked.launcher.ui.components.LocalCanvasScale provides scale) {
        Column(
            modifier
                .fillMaxSize()
                .background(Color(0xFF121116))
                .onFocusChanged { listHasFocus = it.hasFocus }
                .onPreviewKeyEvent { event ->
                    val code = event.nativeKeyEvent.keyCode
                    val shoulder = code == android.view.KeyEvent.KEYCODE_BUTTON_L1 ||
                        code == android.view.KeyEvent.KEYCODE_BUTTON_R1 ||
                        event.key == Key.ButtonL1 || event.key == Key.ButtonR1
                    if (shoulder) return@onPreviewKeyEvent true
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val dir = when (event.key) {
                        Key.DirectionLeft -> FocusDirection.Left
                        Key.DirectionRight -> FocusDirection.Right
                        Key.DirectionUp -> FocusDirection.Up
                        Key.DirectionDown -> FocusDirection.Down
                        else -> null
                    } ?: return@onPreviewKeyEvent false
                    focusManager.moveFocus(dir)
                    true
                }
                .padding(
                    start = com.overclocked.launcher.ui.components.canvasPx(64f),
                    end = com.overclocked.launcher.ui.components.canvasPx(64f),
                    top = com.overclocked.launcher.ui.components.canvasPx(72f),
                    bottom = com.overclocked.launcher.ui.components.canvasPx(10f),
                ),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Back",
                    style = com.overclocked.launcher.ui.components.redesignTitle(20f, 700, Color(0xFF161116)),
                    modifier = Modifier
                        .background(accent, RoundedCornerShape(com.overclocked.launcher.ui.components.canvasPx(8f)))
                        .clickable(onClick = onBack)
                        .padding(horizontal = com.overclocked.launcher.ui.components.canvasPx(18f), vertical = com.overclocked.launcher.ui.components.canvasPx(10f)),
                )
                Spacer(Modifier.width(com.overclocked.launcher.ui.components.canvasPx(18f)))
                Box(
                    Modifier
                        .width(1.dp)
                        .height(com.overclocked.launcher.ui.components.canvasPx(36f))
                        .background(Color.White.copy(alpha = 0.13f)),
                )
                Spacer(Modifier.width(com.overclocked.launcher.ui.components.canvasPx(18f)))
                Column(Modifier.weight(1f)) {
                    Text("Game artwork", style = com.overclocked.launcher.ui.components.redesignTitle(42f, 700))
                    Text("Scrape and pick box art for each game.", style = com.overclocked.launcher.ui.components.redesignBody(16f, 500, com.overclocked.launcher.ui.components.RedesignMuted))
                }
                Text(
                    if (scraping) "Scraping" else "Scrape artwork",
                    style = com.overclocked.launcher.ui.components.redesignTitle(22f, 700, Color.White),
                    modifier = Modifier
                        .background(accent, RoundedCornerShape(com.overclocked.launcher.ui.components.canvasPx(8f)))
                        .clickable(enabled = !scraping, onClick = onScrapeAll)
                        .padding(horizontal = com.overclocked.launcher.ui.components.canvasPx(22f), vertical = com.overclocked.launcher.ui.components.canvasPx(14f)),
                )
            }
            Spacer(Modifier.height(com.overclocked.launcher.ui.components.canvasPx(18f)))
            BasicTextField(
                value = searchQuery,
                onValueChange = onSearch,
                singleLine = true,
                textStyle = com.overclocked.launcher.ui.components.redesignTitle(28f, 500),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { }),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = com.overclocked.launcher.ui.components.canvasPx(8f))
                    .drawBehind {
                        drawLine(
                            Color.White.copy(alpha = 0.18f),
                            Offset(0f, size.height),
                            Offset(size.width, size.height),
                            2f,
                        )
                    },
                decorationBox = { inner ->
                    Box(Modifier.fillMaxWidth().padding(vertical = com.overclocked.launcher.ui.components.canvasPx(10f))) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                "Search games",
                                style = com.overclocked.launcher.ui.components.redesignTitle(28f, 500, com.overclocked.launcher.ui.components.RedesignMuted),
                            )
                        }
                        inner()
                    }
                },
            )
            if (!scrapeStatus.isNullOrBlank()) {
                Text(scrapeStatus, style = com.overclocked.launcher.ui.components.redesignBody(14f, 500, com.overclocked.launcher.ui.components.RedesignMuted), modifier = Modifier.padding(top = com.overclocked.launcher.ui.components.canvasPx(8f)))
            }
            Spacer(Modifier.height(com.overclocked.launcher.ui.components.canvasPx(16f)))
            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                horizontalArrangement = Arrangement.spacedBy(com.overclocked.launcher.ui.components.canvasPx(22f)),
                verticalArrangement = Arrangement.spacedBy(com.overclocked.launcher.ui.components.canvasPx(22f)),
                modifier = Modifier.weight(1f),
            ) {
                items(shown, key = { it.id }) { game ->
                    val art = rememberArtworkBitmap(LocalContext.current, gameArtwork[game.id], 512)
                    val first = game.id == shown.firstOrNull()?.id
                    Column(
                        Modifier
                            .then(if (first) Modifier.focusRequester(firstCardFocus) else Modifier)
                            .clickable { onBrowse(game) },
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(com.overclocked.launcher.ui.components.canvasPx(10f)))
                                .background(Color(0xFF1C1B21)),
                        ) {
                            if (art != null) Image(art, game.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                        Spacer(Modifier.height(com.overclocked.launcher.ui.components.canvasPx(8f)))
                        Text(game.title, style = com.overclocked.launcher.ui.components.redesignTitle(22f, 600), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(game.system.label, style = com.overclocked.launcher.ui.components.redesignBody(17f, 500, com.overclocked.launcher.ui.components.RedesignMuted), maxLines = 1)
                        Text(
                            if (outcomes[game.id] != null) "Scraped" else "Scrape",
                            style = com.overclocked.launcher.ui.components.redesignTitle(18f, 600, accent),
                            modifier = Modifier.clickable { onScrape(game) }.padding(top = com.overclocked.launcher.ui.components.canvasPx(4f)),
                        )
                    }
                }
            }
            com.overclocked.launcher.ui.components.FilledModalHints(
                listOf(
                    com.overclocked.launcher.ui.components.ControllerHint("D-pad", "Move"),
                    com.overclocked.launcher.ui.components.ControllerHint("A", "Browse"),
                    com.overclocked.launcher.ui.components.ControllerHint("B", "Back"),
                ),
            )
        }
    }
}
