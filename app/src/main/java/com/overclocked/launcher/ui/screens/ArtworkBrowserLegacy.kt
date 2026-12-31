package com.overclocked.launcher.ui.screens

import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.foundation.focusable
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import com.overclocked.launcher.ui.components.modalOverlay
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.overclocked.launcher.ui.theme.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overclocked.launcher.data.SteamGridDb
import com.overclocked.launcher.data.ArtworkSlot
import com.overclocked.launcher.ui.components.rememberArtworkBitmap
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.readableOn
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * SteamGridDB artwork browser (v0.1.8, item 7): browse the grid
 * images SteamGridDB has for a game or console and pick one directly,
 * instead of only auto-picking (scrape) or picking a file. A search
 * field re-queries under a different name. The chosen image downloads
 * to the same place scrapes go (the launcher data folder when one is
 * picked, else the internal artwork cache) — the "pick image" file
 * browser and the auto "scrape artwork" options stay alongside this,
 * they are not replaced.
 *
 * v0.2.0, item 7 — rebuilt to match the mockup
 * (`#v-artbrowser` in the launcher mockups): the sub-screen title
 * ("Artwork — <name>") with its one-line sub, the search row (card
 * input, 11dp corners, pill Search button), a 3-column grid of
 * Cocoon-style pick cards — artwork on top, then the name in
 * extrabold 11.5sp and a muted 10sp kind line underneath — and the
 * footer pill row (Scrape artwork / Upload image / Close). Cards
 * carry a 1.5dp hairline border; the one being downloaded gets the
 * accent border instead, like the mockup's selected state.
 *
 * v0.2.2, bug 32 — rebuilt again from the Cocoon FE "Folder artwork"
 * reference (`design-reference/cocoon-folder-artwork.png`, notes in
 * `steamgrid-artwork-0.2.2.md`): layout and feel only, our own
 * Overclocked identity. Two panes: a left rail lists the art sources
 * (Built-in icons, SteamGridDB highlighted with a soft accent glow,
 * Upload icon), the right pane is the browser itself. Icon / Hero /
 * Logo tabs up top with search and a confirm (✓) button; the selected
 * image shows large in a preview at the top of the right pane with a
 * row of color-tint swatches underneath it; the result grid sits
 * below with a small "N images found" count line; expand and delete
 * sit beside the preview. Tap a card to select it (it fills the
 * preview); the confirm button downloads and applies it.
 *
 * The tabs filter the grid results by the shape of the art: SteamGridDB
 * only exposes grid search here (no heroes/logos endpoint, and
 * [SteamGridDb.GridImage] carries no dimensions), so the shape is
 * measured from each thumbnail once it loads — Icon is portrait /
 * square art, Hero is wide art, Logo is very wide banner-style art.
 * Images whose thumbnail hasn't loaded yet count as matching, so cards
 * never pop out of the grid while it is still loading.
 *
 * The tint swatches only tint the preview background (a preview aid —
 * how the art reads on different backgrounds); no tint is stored.
 *
 * The footer buttons for Scrape artwork and Upload image are wired
 * through [onScrapeArtwork] / [onUploadImage], which are optional:
 * they default to null and the button is hidden when no callback is
 * supplied, so the existing call site (which passes neither) keeps
 * compiling unchanged. The parent can wire them to the same scrape /
 * file-pick actions the Artwork screen already offers. Close always
 * shows and calls [onClose]. [currentArtworkPath] and
 * [onRemoveArtwork] are likewise optional: the preview starts on the
 * current artwork when the caller passes it, and the delete button
 * beside the preview removes it when the caller wires the callback.
 */
private enum class LegacyArtSource(val label: String, val icon: ImageVector) {
    BUILT_IN("Built-in icons", Icons.Filled.Star),
    STEAMGRIDDB("SteamGridDB", Icons.Filled.Search),
    // B76: the metadata sources that carry images, each its own searchable source.
    SCREENSCRAPER("ScreenScraper", Icons.Filled.Search),
    THEGAMESDB("TheGamesDB", Icons.Filled.Search),
    IGDB("IGDB", Icons.Filled.Search),
    UPLOAD("Upload icon", Icons.Filled.Add);

    /** A source you search and browse (SteamGridDB and the metadata sources). */
    val searchable: Boolean get() = this != BUILT_IN && this != UPLOAD
}

/** Art-type tabs. v0.2.3, bug 41: each tab is its own artwork slot
 * with its own SteamGridDB endpoint — no longer a shape filter. Card
 * aspect per slot: Icon 1:1, Hero 1920:620, Logo 2:1. */
private enum class LegacyArtType(val label: String, val slot: ArtworkSlot, val cardAspect: Float, val gamesOnly: Boolean = false) {
    // B76: Box art (portrait cover) and Spine are game categories; Icon no longer doubles as the cover.
    BOX("Box art", ArtworkSlot.BOX, 2f / 3f, gamesOnly = true),
    ICON("Icon", ArtworkSlot.ICON, 1f),
    HERO("Hero", ArtworkSlot.HERO, 1920f / 620f),
    LOGO("Logo", ArtworkSlot.LOGO, 2f),
    SPINE("Spine", ArtworkSlot.SPINE, 0.28f, gamesOnly = true)
}

/** Preview-background tints (v0.2.2, bug 32): the reference's swatch
 * row under the preview. Null = no tint (the plain dark preview). */
private val LEGACY_PREVIEW_TINTS: List<Pair<String, Int?>> = listOf(
    "None" to null,
    "Violet" to 0xFF7B61FF.toInt(),
    "Blue" to 0xFF5B8DEF.toInt(),
    "Red" to 0xFFE05C5C.toInt(),
    "Gray" to 0xFF8A93A6.toInt(),
    "Orange" to 0xFFE08A4C.toInt(),
    "Yellow" to 0xFFE0C34C.toInt(),
    "Green" to 0xFF4CAF7D.toInt(),
    "Indigo" to 0xFF5B5BD6.toInt(),
    "Pink" to 0xFFC258A0.toInt(),
    "Light" to 0xFFF2F0F5.toInt(),
    "Dark" to 0xFF121116.toInt()
)

@Composable
fun ArtworkBrowserScreenLegacy(
    title: String,
    initialQuery: String,
    targetKey: String,
    apiKey: String,
    region: SteamGridDb.ArtworkRegion,
    /** B76: the per-source logins for ScreenScraper, TheGamesDB and IGDB. */
    metadataCreds: com.overclocked.launcher.data.MetadataCredentials = com.overclocked.launcher.data.MetadataCredentials(),
    /** Big PR: the game's current metadata record, shown in the Metadata category (games only). */
    currentMetadata: com.overclocked.launcher.data.GameMetadata? = null,
    /** Big PR: fetch/refresh this game's metadata (ScreenScraper-primary aggregator). */
    onFetchMetadata: (() -> Unit)? = null,
    /** B76: a game target gets the Box art and Spine categories; apps and consoles keep Icon, Hero, Logo. */
    isGame: Boolean = false,
    gameSystem: com.overclocked.launcher.data.GameSystem? = null,
    dataFolderUri: String?,
    onArtworkChosen: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
    // Mockup footer actions (v0.2.0, item 7): optional — the button
    // only shows when a callback is supplied.
    onScrapeArtwork: (() -> Unit)? = null,
    onUploadImage: (() -> Unit)? = null,
    // v0.2.2, bug 32: the artwork currently set on the target (when
    // the caller passes it) — the preview starts on it, and the
    // Built-in rail shows it. [onRemoveArtwork] removes it; the
    // delete button beside the preview is hidden without it.
    currentArtworkPath: String? = null,
    onRemoveArtwork: (() -> Unit)? = null,
    // v0.2.3, bug 41: three separate slots. When the caller wires
    // these, each tab shows/assigns/deletes its own slot; a pick does
    // not close the browser (tabs are for picking all three at once).
    currentSlotArtworkPaths: Map<ArtworkSlot, String?> = emptyMap(),
    onArtworkChosenForSlot: ((ArtworkSlot, String) -> Unit)? = null,
    onRemoveSlotArtwork: ((ArtworkSlot) -> Unit)? = null,
    /** Render-test hooks: canned results, and which grid item to start scrolled to. */
    previewImages: List<SteamGridDb.GridImage>? = null,
    previewFirstIndex: Int = 0,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val scope = rememberCoroutineScope()
    var source by remember { mutableStateOf(LegacyArtSource.STEAMGRIDDB) }
    // Dec 10: the Spine category only exists when ScreenScraper has
    // credentials (shared or the user's own) — otherwise it would
    // show an empty grid. metadataCreds is a remember key so the
    // tab appears/disappears when credentials change.
    val artTypes = remember(isGame, metadataCreds) {
        LegacyArtType.entries.filter { isGame || !it.gamesOnly }
            .filter { it != LegacyArtType.SPINE || metadataCreds.hasScreenScraper }
    }
    var artType by remember(isGame) { mutableStateOf(if (isGame) LegacyArtType.BOX else LegacyArtType.ICON) }
    // Big PR: Metadata is a category of its own in per-game Browse
    // (not an image slot) — it shows the stored record and offers
    // a ScreenScraper-primary fetch.
    var showMetadata by remember { mutableStateOf(false) }
    // Big PR: Spine is ScreenScraper-only. Selecting it while the
    // source is SteamGridDB used to show an empty grid that read
    // as "spines are broken" — auto-route to ScreenScraper.
    LaunchedEffect(artType, source) {
        if (artType == LegacyArtType.SPINE && source.searchable && source != LegacyArtSource.SCREENSCRAPER) {
            source = LegacyArtSource.SCREENSCRAPER
        }
    }
    /** Whether the source has its key or login set (SteamGridDB key, or the source's settings entry). */
    fun configured(src: LegacyArtSource): Boolean = when (src) {
        LegacyArtSource.STEAMGRIDDB -> apiKey.isNotBlank()
        LegacyArtSource.SCREENSCRAPER -> metadataCreds.hasScreenScraper
        LegacyArtSource.THEGAMESDB -> metadataCreds.hasTheGamesDb
        LegacyArtSource.IGDB -> metadataCreds.hasIgdb
        else -> true
    }
    // v0.2.3, bug 40: per-game browse can hide the preview.
    var showPreview by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf(initialQuery) }
    var result by remember { mutableStateOf<SteamGridDb.GridSearchResult?>(previewImages?.let { SteamGridDb.GridSearchResult.Found(title, it) }) }
    var searching by remember { mutableStateOf(false) }
    var selectedUrl by remember { mutableStateOf<String?>(null) }
    var downloadingUrl by remember { mutableStateOf<String?>(null) }
    var downloadError by remember { mutableStateOf<String?>(null) }
    // Preview tint (v0.2.2, bug 32): preview-only, never stored.
    var previewTint by remember { mutableStateOf<Int?>(null) }
    // Measured thumbnail aspect ratios, by image URL (v0.2.2,
    // bug 32): drives the Icon / Hero / Logo shape filter.
    val aspects = remember { mutableStateMapOf<String, Float>() }
    // Full-size viewer (v0.2.2, bug 32): the selected grid URL, or
    // "current" for the artwork already set on the target.
    var viewingFull by remember { mutableStateOf<String?>(null) }

    fun runSearch(term: String) {
        if (!configured(source) || searching) return
        searching = true
        result = null
        downloadError = null
        selectedUrl = null
        scope.launch {
            val src = source
            val slot = artType.slot
            result = when (src) {
                LegacyArtSource.STEAMGRIDDB -> SteamGridDb.searchArtwork(apiKey, term, region, slot)
                else -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.overclocked.launcher.data.MetadataAggregator.searchImages(
                        when (src) { LegacyArtSource.SCREENSCRAPER -> "ss"; LegacyArtSource.THEGAMESDB -> "tgdb"; else -> "igdb" },
                        metadataCreds, term, slot, gameSystem
                    )
                }
            }
            searching = false
        }
    }

    fun applySelection() {
        val url = selectedUrl ?: return
        if (downloadingUrl != null) return
        downloadingUrl = url
        downloadError = null
        scope.launch {
            // v0.2.3, bug 41: slot-suffixed file names (Icon = plain
            // key, Hero = "<key>-hero", Logo = "<key>-logo") so the
            // three slots never overwrite each other.
            val slot = artType.slot
            // B76: a game's Icon is its own file ("-icon"), never the cover's file name.
            val suffix = if (isGame && slot == ArtworkSlot.ICON) "-icon" else slot.keySuffix
            val path = when {
                source == LegacyArtSource.STEAMGRIDDB -> SteamGridDb.saveArtworkImage(context, url, targetKey + suffix, dataFolderUri)
                else -> saveLegacySourceImage(context, url, targetKey + suffix, source, slot)
            }
            downloadingUrl = null
            if (path == null) {
                downloadError = "Couldn't download that image. Try another."
            } else if (onArtworkChosenForSlot != null) {
                onArtworkChosenForSlot(slot, path)
            } else if (slot == ArtworkSlot.ICON || slot == ArtworkSlot.BOX) {
                onArtworkChosen(path)
            }
        }
    }

    // v0.2.3, bug 41: each tab searches its own endpoint, so a tab
    // switch re-searches (a switch mid-search can show stale results
    // until the next search — see the handover's uncertainties).
    LaunchedEffect(artType, source) {
        if (source.searchable && configured(source) && previewImages == null) {
            searching = false
            runSearch(query.ifBlank { initialQuery })
        }
    }
    BackHandler(enabled = true) { onClose() }

    val found = result as? SteamGridDb.GridSearchResult.Found
    val allImages = found?.images.orEmpty()
    // v0.2.3, bug 41: no shape filter — results come from the slot's
    // own endpoint.
    val shownImages = allImages
    val selectedImage = allImages.firstOrNull { it.url == selectedUrl }
    val selectedThumb = selectedImage?.let { rememberLegacyRemoteBitmap(it.thumbUrl ?: it.url) }
    // v0.2.3, bug 41: the preview's "current" is the active slot's art.
    val slotMode = onArtworkChosenForSlot != null
    val activeCurrentPath = if (slotMode) currentSlotArtworkPaths[artType.slot] else currentArtworkPath
    val removeActive: (() -> Unit)? = if (slotMode) {
        onRemoveSlotArtwork?.let { remove -> { remove(artType.slot) } }
    } else onRemoveArtwork
    val currentBitmap = rememberArtworkBitmap(context, activeCurrentPath)
    val previewBitmap = selectedThumb ?: currentBitmap

    // B77: the browser is an in-window overlay, so it must swallow every touch
    // (taps between thumbnails used to reach the library behind it) and keep
    // gamepad focus inside itself.
    val firstSourceFocus = remember { FocusRequester() }
    var browserHasFocus by remember { mutableStateOf(false) }
    val browserHasFocusState = androidx.compose.runtime.rememberUpdatedState(browserHasFocus)
    LaunchedEffect(Unit) {
        repeat(20) {
            if (browserHasFocusState.value) return@LaunchedEffect
            runCatching { firstSourceFocus.requestFocus() }
            kotlinx.coroutines.delay(60L)
        }
    }
    // Mockup sub-screen padding: 14dp top, 16dp sides, 12dp bottom.
    Column(
        modifier = modifier
            .fillMaxSize()
            .modalOverlay(enterTarget = firstSourceFocus)
            .onFocusChanged { browserHasFocus = it.hasFocus }
            .background(OverclockedColors.Background)
            // v0.3.0: the redesign's soft accent wash, still opaque.
            .background(
                androidx.compose.ui.graphics.Brush.radialGradient(
                    listOf(com.overclocked.launcher.ui.theme.LocalAccentColor.current.copy(alpha = 0.10f), androidx.compose.ui.graphics.Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(0f, 0f),
                    radius = 1400f
                )
            )
            .onPreviewKeyEvent { event ->
                val code = event.nativeKeyEvent.keyCode
                val shoulder = code == android.view.KeyEvent.KEYCODE_BUTTON_L1 ||
                    code == android.view.KeyEvent.KEYCODE_BUTTON_R1
                shoulder
            }
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp)
    ) {
        // ---- Top bar: back, title, art-type tabs, confirm. ----
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "‹ Back",
                style = OverclockedTypography.titleMedium,
                color = accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .focusOutline()
                    .clickable(onClick = onClose)
                    .padding(4.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Artwork: $title",
                style = OverclockedTypography.titleLarge.copy(
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = OverclockedColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (source.searchable) {
                Spacer(modifier = Modifier.width(12.dp))
                LegacyBrowserSegmentedPill(
                    options = artTypes.map { it.label } +
                        if (isGame && onFetchMetadata != null) listOf("Metadata") else emptyList(),
                    selected = if (showMetadata) "Metadata" else artType.label,
                    onSelect = { label ->
                        if (label == "Metadata") {
                            showMetadata = true
                        } else {
                            showMetadata = false
                            artTypes.firstOrNull { it.label == label }?.let { artType = it }
                        }
                    }
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = ::applySelection,
                    enabled = selectedUrl != null && downloadingUrl == null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        disabledContainerColor = OverclockedColors.CardElevated
                    ),
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                    modifier = Modifier.focusOutline()
                ) {
                    Text(
                        "✓ Apply",
                        style = OverclockedTypography.bodyMedium.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = if (selectedUrl != null) accent.readableOn()
                        else OverclockedColors.TextMuted
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        // ---- Two panes: sources rail + browser. ----
        Row(modifier = Modifier.weight(1f)) {
            // Left rail: art sources. SteamGridDB is the default and
            // glows with the accent when selected; Upload fires the
            // file picker (it is an action, not a pane).
            Column(
                modifier = Modifier
                    .width(260.dp)
                    .fillMaxSize()
                    .padding(end = 12.dp)
            ) {
                LegacyArtSource.entries.forEach { entry ->
                    val selected = source == entry
                    val isUpload = entry == LegacyArtSource.UPLOAD
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (selected) accent.copy(alpha = 0.12f) else Color.Transparent
                            )
                            .then(
                                if (selected) Modifier.border(
                                    1.5.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp)
                                ) else Modifier
                            )
                            .then(
                                if (selected) Modifier.focusRequester(firstSourceFocus) else Modifier
                            )
                            .focusOutline()
                            .clickable {
                                if (isUpload) onUploadImage?.invoke()
                                else source = entry
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            entry.icon,
                            contentDescription = null,
                            tint = if (selected) accent else OverclockedColors.TextMuted,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                entry.label,
                                style = OverclockedTypography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) accent else OverclockedColors.TextPrimary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    when (source) {
                        LegacyArtSource.BUILT_IN -> "The launcher bundles no built-in art. The image above is the one currently set."
                        LegacyArtSource.STEAMGRIDDB -> "Grids from SteamGridDB, in your preferred region's language first."
                        LegacyArtSource.SCREENSCRAPER -> "Box art, spines, heroes and logos from ScreenScraper, region by region."
                        LegacyArtSource.THEGAMESDB -> "Front box art, fan art and logos from TheGamesDB."
                        LegacyArtSource.IGDB -> "Covers and artwork from IGDB."
                        LegacyArtSource.UPLOAD -> "Pick any image file on the device."
                    },
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted
                )
            }

            // Right pane.
            Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                if (showMetadata) {
                    // Big PR: Metadata category — the stored record
                    // (ScreenScraper-primary aggregator) plus a
                    // fetch/refresh action. Fetching also lands the
                    // spine file via setGameMetadata.
                    val md = currentMetadata
                    Column(
                        modifier = Modifier.fillMaxSize()
                            .background(OverclockedColors.Card, RoundedCornerShape(14.dp))
                            .border(1.dp, OverclockedColors.CardElevated, RoundedCornerShape(14.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("Metadata", style = OverclockedTypography.titleMedium, color = OverclockedColors.TextPrimary)
                        Text(
                            "Game info from ScreenScraper first; other sources only fill gaps it leaves.",
                            style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextMuted,
                        )
                        if (md == null) {
                            Text("No metadata fetched for this game yet.", style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextMuted)
                        } else {
                            md.description?.let { Text(it, style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextPrimary, maxLines = 4, overflow = TextOverflow.Ellipsis) }
                            val facts = listOfNotNull(
                                md.releaseDate?.let { "Released $it" } ?: md.releaseYear?.let { "Released $it" },
                                md.developer?.let { "Developer $it" },
                                md.publisher?.let { "Publisher $it" },
                                (md.genres.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: md.genre)?.let { "Genres $it" },
                                md.players?.let { "Players $it" },
                                md.rating?.let { "Rating ${"%.1f".format(it)}${md.ratingSource?.let { src -> " ($src)" } ?: ""}" },
                                if (md.spineUrl != null) "Spine: ScreenScraper box-2D-side" else "Spine: none from ScreenScraper yet (drawn from box art edge)",
                            )
                            facts.forEach { Text(it, style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextMuted) }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { onFetchMetadata?.invoke() },
                            colors = ButtonDefaults.buttonColors(containerColor = accent),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.focusOutline(),
                        ) { Text(if (md == null) "Fetch metadata" else "Refresh metadata") }
                    }
                } else if (source == LegacyArtSource.BUILT_IN) {
                    LegacyArtPreviewCard(
                        bitmap = currentBitmap,
                        tintArgb = previewTint,
                        onTintSelected = { previewTint = it },
                        expandEnabled = currentBitmap != null,
                        onExpand = { viewingFull = "current" },
                        deleteEnabled = removeActive != null && currentBitmap != null,
                        onDelete = { removeActive?.invoke() }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        if (currentBitmap != null) {
                            "This is the artwork currently set for “$title”. Pick from SteamGridDB or upload your own to change it."
                        } else {
                            "No artwork set for “$title” yet. Pick from SteamGridDB or upload your own."
                        },
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextMuted
                    )
                } else {
                    // Search row (mockup .art-search): card input
                    // with 11dp corners, 13sp semibold text, and a
                    // pill Search button.
                    // v0.3.1: the whole right pane is ONE scrolling grid now
                    // (search, preview and results), so the artwork can be
                    // scrolled into view with touch, the D-pad, the sticks.
                    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState(initialFirstVisibleItemIndex = previewFirstIndex)
                    val wide = artType.cardAspect > 1.3f
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(if (wide) 2 else if (artType.cardAspect < 0.4f) 5 else 3),
                        state = gridState,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                    @Suppress("LocalVariableName")
                    fun fullSpan(content: @Composable () -> Unit) =
                        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) { content() }
                    fullSpan { Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            textStyle = OverclockedTypography.bodyMedium, // v0.2.3, bug 42
                            placeholder = {
                                Text(
                                    "Search ${source.label}",
                                    style = OverclockedTypography.bodyMedium.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = OverclockedColors.TextMuted
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { runSearch(query) }),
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
                            onClick = { runSearch(query) },
                            enabled = query.isNotBlank() && !searching,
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
                                if (searching) "Searching…" else "Search",
                                style = OverclockedTypography.bodyMedium.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    // Big preview of the selected image (or the
                    // current artwork until one is picked), with the
                    // tint swatches underneath and expand / delete
                    // beside it.
                    // v0.2.3, bug 40: the preview can be hidden so the
                    // image grid gets the whole right pane.
                    androidx.compose.material3.TextButton(
                        onClick = { showPreview = !showPreview },
                        modifier = Modifier.focusOutline()
                    ) {
                        Text(
                            if (showPreview) "Hide preview" else "Show preview",
                            style = OverclockedTypography.labelMedium,
                            color = OverclockedColors.TextMuted
                        )
                    }
                    if (showPreview) {
                        LegacyArtPreviewCard(
                            bitmap = previewBitmap,
                            tintArgb = previewTint,
                            onTintSelected = { previewTint = it },
                            expandEnabled = previewBitmap != null,
                            onExpand = { viewingFull = selectedUrl ?: "current" },
                            deleteEnabled = selectedUrl != null ||
                                (removeActive != null && currentBitmap != null),
                            onDelete = {
                                if (selectedUrl != null) selectedUrl = null
                                else removeActive?.invoke()
                            }
                        )
                        // v0.2.3, bug 41: which slots are set.
                        if (slotMode) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                artTypes.map { it.slot }.joinToString("  ·  ") { slot ->
                                    slot.label + if (currentSlotArtworkPaths[slot] != null) " ✓ set" else ". Not set"
                                },
                                style = OverclockedTypography.labelSmall,
                                color = OverclockedColors.TextMuted
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    } }
                    // Results area — fills the space above the footer.
                    run {
                        if (!configured(source)) {
                            fullSpan {
Column {
                                Text(
                                    when (source) {
                                        LegacyArtSource.STEAMGRIDDB -> "Add your SteamGridDB API key first. Browsing needs it, just like scraping."
                                        LegacyArtSource.SCREENSCRAPER -> "ScreenScraper is not set up yet. This build has no shared credentials, add your own dev ID and password in Settings, Artwork, ScreenScraper."
                                        LegacyArtSource.THEGAMESDB -> "TheGamesDB is not set up yet. Add its API key in Settings, Artwork, TheGamesDB API key."
                                        else -> "IGDB is not set up yet. Add the Twitch client ID and secret in Settings, Artwork, IGDB."
                                    },
                                    style = OverclockedTypography.bodyMedium,
                                    color = OverclockedColors.TextMuted
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = onOpenSettings,
                                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                                    modifier = Modifier.focusOutline()
                                ) {
                                    Text("Open Settings", color = accent.readableOn(), style = OverclockedTypography.labelLarge)
                                }
                            }
}
                        } else if (searching) {
                            fullSpan {
Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(color = accent, modifier = Modifier.size(24.dp))
                                Spacer(modifier = Modifier.size(12.dp))
                                Text(
                                    "Searching ${source.label}…",
                                    style = OverclockedTypography.bodyMedium,
                                    color = OverclockedColors.TextMuted
                                )
                            }
}
                        } else {
                            when (val r = result) {
                                is SteamGridDb.GridSearchResult.Found -> {
                                    if (shownImages.isEmpty()) {
                                        fullSpan {
Text(
                                            "No ${artType.label.lowercase()} art in these results. Try another tab.",
                                            style = OverclockedTypography.bodyMedium,
                                            color = OverclockedColors.TextMuted
                                        )
}
                                    } else {
                                        
                                            items(shownImages, key = { it.url }) { image ->
                                                val thumb = rememberLegacyRemoteBitmap(image.thumbUrl ?: image.url)
                                                // Measure the shape for the
                                                // Icon / Hero / Logo filter.
                                                LaunchedEffect(thumb) {
                                                    if (thumb != null) {
                                                        aspects[image.url] =
                                                            thumb.width.toFloat() / thumb.height.toFloat()
                                                    }
                                                }
                                                val isSelected = selectedUrl == image.url
                                                val downloading = downloadingUrl == image.url
                                                Card(
                                                    onClick = { selectedUrl = image.url },
                                                    modifier = Modifier.focusOutline(),
                                                    shape = RoundedCornerShape(12.dp),
                                                    colors = CardDefaults.cardColors(
                                                        containerColor = OverclockedColors.Card
                                                    ),
                                                    border = BorderStroke(
                                                        1.5.dp,
                                                        if (isSelected || downloading) accent
                                                        else Color.White.copy(alpha = 0.08f)
                                                    )
                                                ) {
                                                    Column {
                                                        // Artwork (grid-image
                                                        // shape, 460×215) with
                                                        // a spinner overlay
                                                        // while it downloads.
                                                        // Crisp, no matte
                                                        // overlay — the art
                                                        // shines (v0.2.2,
                                                        // bug 32).
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .aspectRatio(artType.cardAspect) // v0.2.3, bug 41
                                                                .background(OverclockedColors.CardElevated),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            if (thumb != null) {
                                                                Image(
                                                                    bitmap = thumb,
                                                                    contentDescription = null,
                                                                    contentScale = ContentScale.Crop,
                                                                    modifier = Modifier.fillMaxSize()
                                                                )
                                                            }
                                                            if (downloading) {
                                                                Box(
                                                                    modifier = Modifier
                                                                        .fillMaxSize()
                                                                        .background(
                                                                            Color.Black.copy(alpha = 0.5f)
                                                                        ),
                                                                    contentAlignment = Alignment.Center
                                                                ) {
                                                                    CircularProgressIndicator(
                                                                        color = Color.White,
                                                                        modifier = Modifier.size(28.dp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        // Mockup .ap-meta:
                                                        // name in extrabold
                                                        // 11.5sp, kind in
                                                        // muted semibold 10sp.
                                                        Column(
                                                            modifier = Modifier.padding(
                                                                horizontal = 8.dp,
                                                                vertical = 6.dp
                                                            )
                                                        ) {
                                                            Text(
                                                                text = r.gameName,
                                                                style = OverclockedTypography.bodyMedium.copy(
                                                                    fontSize = 11.5.sp,
                                                                    fontWeight = FontWeight.ExtraBold
                                                                ),
                                                                color = OverclockedColors.TextPrimary,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            Text(
                                                                text = if (image.language.isNotBlank()) {
                                                                    "${source.label} · ${image.language.uppercase()}"
                                                                } else {
                                                                    source.label
                                                                },
                                                                style = OverclockedTypography.bodyMedium.copy(
                                                                    fontSize = 10.sp,
                                                                    fontWeight = FontWeight.SemiBold
                                                                ),
                                                                color = if (isSelected) accent
                                                                else OverclockedColors.TextMuted,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        
                                    }
                                }
                                SteamGridDb.GridSearchResult.NoMatch ->
                                    fullSpan {
Text(
                                        "No match on SteamGridDB for “$query”. Try a different name.",
                                        style = OverclockedTypography.bodyMedium,
                                        color = OverclockedColors.TextMuted
                                    )
}
                                SteamGridDb.GridSearchResult.NoImage ->
                                    fullSpan {
Text(
                                        "SteamGridDB knows this game but has no grid images for it.",
                                        style = OverclockedTypography.bodyMedium,
                                        color = OverclockedColors.TextMuted
                                    )
}
                                SteamGridDb.GridSearchResult.AuthFailed ->
                                    fullSpan {
Text(
                                        "The API key was rejected. Check the key in Settings.",
                                        style = OverclockedTypography.bodyMedium,
                                        color = OverclockedColors.TextMuted
                                    )
}
                                SteamGridDb.GridSearchResult.NetworkError ->
                                    fullSpan {
Text(
                                        "Couldn't reach SteamGridDB. Check the connection and try again.",
                                        style = OverclockedTypography.bodyMedium,
                                        color = OverclockedColors.TextMuted
                                    )
}
                                is SteamGridDb.GridSearchResult.HttpError ->
                                    fullSpan {
Text(
                                        "SteamGridDB error ${r.code}.",
                                        style = OverclockedTypography.bodyMedium,
                                        color = OverclockedColors.TextMuted
                                    )
}
                                null -> Unit
                            }
                        }
                    }

                    fullSpan {
downloadError?.let { error ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(error, style = OverclockedTypography.bodyMedium, color = OverclockedColors.Bad)
                    }
}
                    } // end grid
                }
            }
        }

        // Footer (mockup .art-browser-foot): the count line on the
        // left, pill buttons on the right. Upload lives in the rail
        // now; Scrape / Close stay here.
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (source.searchable && found != null) {
                Text(
                    if (shownImages.size < allImages.size) {
                        "${shownImages.size} of ${allImages.size} images found"
                    } else {
                        "${allImages.size} images found"
                    },
                    style = OverclockedTypography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = OverclockedColors.TextMuted,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
            if (onScrapeArtwork != null) {
                Button(
                    onClick = onScrapeArtwork,
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 13.dp, vertical = 7.dp),
                    modifier = Modifier.focusOutline()
                ) {
                    Text(
                        "Scrape artwork",
                        style = OverclockedTypography.bodyMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = accent.readableOn()
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
            }
            Button(
                onClick = onClose,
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

    // Full-size viewer for the preview (v0.2.2, bug 32): the selected
    // grid image at full resolution, or the current artwork.
    viewingFull?.let { key ->
        val fullBitmap = if (key == "current") {
            currentBitmap
        } else {
            rememberLegacyFullRemoteBitmap(key)
        }
        com.overclocked.launcher.ui.components.AlertDialog(
            onDismissRequest = { viewingFull = null },
            title = { Text("Artwork", color = OverclockedColors.TextPrimary, style = OverclockedTypography.headlineSmall) },
            text = {
                if (fullBitmap != null) {
                    Image(
                        bitmap = fullBitmap,
                        contentDescription = "Artwork preview",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(
                        "Could not load that image.",
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextMuted
                    )
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { viewingFull = null }) {
                    Text("Close", color = accent, style = OverclockedTypography.labelLarge)
                }
            },
            containerColor = com.overclocked.launcher.ui.components.SheetGlass,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
        tonalElevation = 0.dp
        )
    }
}

/** Segmented pill toggle (v0.2.2, bug 32): the Icon / Hero / Logo
 * switcher — one pill, active choice filled, inactive muted. */
@Composable
private fun LegacyBrowserSegmentedPill(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    val accent = LocalAccentColor.current
    Row(
        modifier = Modifier
            .background(OverclockedColors.CardElevated, RoundedCornerShape(999.dp))
            .padding(4.dp)
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (isSelected) accent else Color.Transparent)
                    .focusOutline()
                    .clickable { onSelect(option) }
                    .padding(horizontal = 13.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    option,
                    style = OverclockedTypography.bodyMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    ),
                    color = if (isSelected) accent.readableOn() else OverclockedColors.TextMuted
                )
            }
        }
    }
}

/**
 * The big preview (v0.2.2, bug 32): the selected image shown large
 * with a tinted background, expand / delete buttons beside it, and
 * the row of color-tint swatches underneath — the reference's preview
 * block. The image is shown whole (Fit) so the tint reads behind it.
 */
@Composable
private fun LegacyArtPreviewCard(
    bitmap: ImageBitmap?,
    tintArgb: Int?,
    onTintSelected: (Int?) -> Unit,
    expandEnabled: Boolean,
    onExpand: () -> Unit,
    deleteEnabled: Boolean,
    onDelete: () -> Unit
) {
    val accent = LocalAccentColor.current
    Card(
        colors = CardDefaults.cardColors(containerColor = com.overclocked.launcher.ui.theme.tileCardColor()),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.08f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(96.dp) // v0.2.3, bug 40: was 170dp
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            tintArgb?.let { Color(it) } ?: OverclockedColors.CardElevated
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            "?",
                            style = OverclockedTypography.titleLarge,
                            color = OverclockedColors.TextMuted
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onExpand,
                        enabled = expandEnabled,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = OverclockedColors.CardElevated,
                            contentColor = OverclockedColors.TextPrimary,
                            disabledContainerColor = OverclockedColors.CardElevated,
                            disabledContentColor = OverclockedColors.TextMuted
                        ),
                        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.08f)),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.focusOutline()
                    ) {
                        Text(
                            "Expand",
                            style = OverclockedTypography.bodyMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                    Button(
                        onClick = onDelete,
                        enabled = deleteEnabled,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = OverclockedColors.CardElevated,
                            contentColor = OverclockedColors.TextPrimary,
                            disabledContainerColor = OverclockedColors.CardElevated,
                            disabledContentColor = OverclockedColors.TextMuted
                        ),
                        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.08f)),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.focusOutline()
                    ) {
                        Text(
                            "Delete",
                            style = OverclockedTypography.bodyMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            // Tint swatches under the preview: one row, a check on
            // the active one. Preview-only — no tint is stored.
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LEGACY_PREVIEW_TINTS.forEach { (name, argb) ->
                    val selected = tintArgb == argb
                    val color = argb?.let { Color(it) } ?: OverclockedColors.CardElevated
                    Box(
                        modifier = Modifier
                            .size(22.dp) // v0.2.3, bug 40: was 28dp
                            .clip(CircleShape)
                            .background(color)
                            .then(
                                if (selected) Modifier.border(2.dp, Color.White, CircleShape)
                                else Modifier.border(
                                    1.dp,
                                    Color.White.copy(alpha = 0.15f),
                                    CircleShape
                                )
                            )
                            .focusOutline()
                            .clickable { onTintSelected(argb) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = "$name tint selected",
                                tint = if (argb == null || Color(argb).luminance() < 0.6f) {
                                    Color.White
                                } else {
                                    Color(0xFF121116)
                                },
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** In-memory thumbnail cache so scrolling the grid doesn't re-download. */
private object LegacyThumbCache {
    val bitmaps = mutableMapOf<String, ImageBitmap>()
}

/** A SteamGridDB thumbnail, downsampled — null while it loads or on failure. */
@Composable
private fun rememberLegacyRemoteBitmap(url: String): ImageBitmap? {
    val context = androidx.compose.ui.platform.LocalContext.current
    // Render-test hook: a canned image instead of the network.
    com.overclocked.launcher.ui.components.LocalPreviewArtwork.current.values.firstOrNull()?.let { return it }
    var bitmap by remember(url) { mutableStateOf(LegacyThumbCache.bitmaps[url]) }
    LaunchedEffect(url) {
        if (bitmap != null) return@LaunchedEffect
        bitmap = withContext(Dispatchers.IO) {
            // View-only: decode into the in-memory preview cache, never Rift artwork storage.
            runCatching {
                ArtworkPreviewCache.bitmap(url, 400)?.asImageBitmap()
            }.getOrNull()?.also {
                if (LegacyThumbCache.bitmaps.size > 60) LegacyThumbCache.bitmaps.clear()
                LegacyThumbCache.bitmaps[url] = it
            }
        }
    }
    return bitmap
}

/**
 * A remote image at near-full resolution for the expand viewer
 * (v0.2.2, bug 32): same fetch as the thumbnail, but only sampled
 * down to a 1600px long edge so the fullscreen view stays crisp.
 */
@Composable
private fun rememberLegacyFullRemoteBitmap(url: String): ImageBitmap? {
    val context = androidx.compose.ui.platform.LocalContext.current
    var bitmap by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url) {
        bitmap = withContext(Dispatchers.IO) {
            // View-only expand preview: memory cache only, never written to disk.
            runCatching {
                ArtworkPreviewCache.bitmap(url, 1600)?.asImageBitmap()
            }.getOrNull()
        }
    }
    return bitmap
}


/**
 * B76: save a browser pick from ScreenScraper / TheGamesDB / IGDB into the folder of the
 * source it came from (Rift Launcher/ScreenScraperDB, ScreenScraperDB/Spines for spines,
 * Metadata for TheGamesDB and IGDB), via a staging file, like every other download.
 */
private suspend fun saveLegacySourceImage(
    context: android.content.Context, url: String, key: String, source: LegacyArtSource, slot: ArtworkSlot
): String? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
    val folder = when {
        slot == ArtworkSlot.SPINE -> com.overclocked.launcher.data.RiftStorage.Folder.SCREENSCRAPER_SPINES
        source == LegacyArtSource.SCREENSCRAPER -> com.overclocked.launcher.data.RiftStorage.Folder.SCREENSCRAPER
        else -> com.overclocked.launcher.data.RiftStorage.Folder.METADATA
    }
    val fileName = key.replace(Regex("[^A-Za-z0-9._-]"), "_") + "-" + source.name.lowercase() + ".jpg"
    val staged = com.overclocked.launcher.data.RiftStorage.stagingFile(context, fileName)
    if (!com.overclocked.launcher.data.RiftDownload.toFile(url, staged)) { staged.delete(); return@withContext null }
    val stored = com.overclocked.launcher.data.RiftStorage.commit(context, folder, fileName, staged)
    stored?.let { com.overclocked.launcher.ui.components.ArtworkCache.evict(it) }
    stored
}
