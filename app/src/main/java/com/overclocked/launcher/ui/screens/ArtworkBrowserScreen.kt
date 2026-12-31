package com.overclocked.launcher.ui.screens

import androidx.compose.ui.draw.alpha
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clipToBounds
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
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
private enum class ArtSource(val label: String, val icon: ImageVector) {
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
private enum class ArtType(val label: String, val slot: ArtworkSlot, val cardAspect: Float, val gamesOnly: Boolean = false) {
    // B76: Box art (portrait cover) and Spine are game categories; Icon no longer doubles as the cover.
    BOX("Box art", ArtworkSlot.BOX, 2f / 3f, gamesOnly = true),
    ICON("Icon", ArtworkSlot.ICON, 1f),
    HERO("Hero", ArtworkSlot.HERO, 1920f / 620f),
    LOGO("Logo", ArtworkSlot.LOGO, 2f),
    SPINE("Spine", ArtworkSlot.SPINE, 0.28f, gamesOnly = true)
}

/** Preview-background tints (v0.2.2, bug 32): the reference's swatch
 * row under the preview. Null = no tint (the plain dark preview). */
private val PREVIEW_TINTS: List<Pair<String, Int?>> = listOf(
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
fun ArtworkBrowserScreen(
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
    if (!com.overclocked.launcher.ui.theme.isGlassTheme()) {
        ArtworkBrowserScreenLegacy(
            title = title,
            initialQuery = initialQuery,
            targetKey = targetKey,
            apiKey = apiKey,
            region = region,
            metadataCreds = metadataCreds,
            currentMetadata = currentMetadata,
            onFetchMetadata = onFetchMetadata,
            isGame = isGame,
            gameSystem = gameSystem,
            dataFolderUri = dataFolderUri,
            onArtworkChosen = onArtworkChosen,
            onOpenSettings = onOpenSettings,
            onClose = onClose,
            onScrapeArtwork = onScrapeArtwork,
            onUploadImage = onUploadImage,
            currentArtworkPath = currentArtworkPath,
            onRemoveArtwork = onRemoveArtwork,
            currentSlotArtworkPaths = currentSlotArtworkPaths,
            onArtworkChosenForSlot = onArtworkChosenForSlot,
            onRemoveSlotArtwork = onRemoveSlotArtwork,
            previewImages = previewImages,
            previewFirstIndex = previewFirstIndex,
            modifier = modifier,
        )
        return
    }
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val scope = rememberCoroutineScope()
    var source by remember { mutableStateOf(ArtSource.STEAMGRIDDB) }
    // Dec 10: the Spine category only exists when ScreenScraper has
    // credentials (shared or the user's own) — otherwise it would
    // show an empty grid. metadataCreds is a remember key so the
    // tab appears/disappears when credentials change.
    val artTypes = remember(isGame, metadataCreds) {
        ArtType.entries.filter { isGame || !it.gamesOnly }
            .filter { it != ArtType.SPINE || metadataCreds.hasScreenScraper }
    }
    var artType by remember(isGame) { mutableStateOf(if (isGame) ArtType.BOX else ArtType.ICON) }
    // Big PR: Metadata is a category of its own in per-game Browse
    // (not an image slot) — it shows the stored record and offers
    // a ScreenScraper-primary fetch.
    var showMetadata by remember { mutableStateOf(false) }
    // Big PR: Spine is ScreenScraper-only. Selecting it while the
    // source is SteamGridDB used to show an empty grid that read
    // as "spines are broken" — auto-route to ScreenScraper.
    LaunchedEffect(artType, source) {
        if (artType == ArtType.SPINE && source.searchable && source != ArtSource.SCREENSCRAPER) {
            source = ArtSource.SCREENSCRAPER
        }
    }
    /** Whether the source has its key or login set (SteamGridDB key, or the source's settings entry). */
    fun configured(src: ArtSource): Boolean = when (src) {
        ArtSource.STEAMGRIDDB -> apiKey.isNotBlank()
        ArtSource.SCREENSCRAPER -> metadataCreds.hasScreenScraper
        ArtSource.THEGAMESDB -> metadataCreds.hasTheGamesDb
        ArtSource.IGDB -> metadataCreds.hasIgdb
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
    var applyPulse by remember { mutableStateOf(0) }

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
                ArtSource.STEAMGRIDDB -> SteamGridDb.searchArtwork(apiKey, term, region, slot)
                else -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.overclocked.launcher.data.MetadataAggregator.searchImages(
                        when (src) { ArtSource.SCREENSCRAPER -> "ss"; ArtSource.THEGAMESDB -> "tgdb"; else -> "igdb" },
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
                source == ArtSource.STEAMGRIDDB -> SteamGridDb.saveArtworkImage(context, url, targetKey + suffix, dataFolderUri)
                else -> saveSourceImage(context, url, targetKey + suffix, source, slot)
            }
            downloadingUrl = null
            if (path == null) {
                downloadError = "Couldn't download that image. Try another."
            } else {
                applyPulse += 1
                if (onArtworkChosenForSlot != null) {
                    onArtworkChosenForSlot(slot, path)
                } else if (slot == ArtworkSlot.ICON || slot == ArtworkSlot.BOX) {
                    onArtworkChosen(path)
                }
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
    BackHandler(enabled = true) {
        if (viewingFull != null) viewingFull = null else onClose()
    }

    val found = result as? SteamGridDb.GridSearchResult.Found
    val allImages = found?.images.orEmpty()
    // v0.2.3, bug 41: no shape filter — results come from the slot's
    // own endpoint.
    val shownImages = allImages
    val selectedImage = allImages.firstOrNull { it.url == selectedUrl }
    val selectedThumb = selectedImage?.let { rememberRemoteBitmap(it.thumbUrl ?: it.url) }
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
    val tabLabels = artTypes.map { if (it == ArtType.BOX) "Boxart" else it.label } +
        if (isGame && onFetchMetadata != null) listOf("Metadata") else emptyList()
    val tabIndex = if (showMetadata) tabLabels.lastIndex else artTypes.indexOf(artType).coerceAtLeast(0)
    val columns = if (artType == ArtType.HERO || artType == ArtType.LOGO) 2 else 4
    val reduce = com.overclocked.launcher.ui.theme.LocalReduceEffects.current
    val shimmerTransition = androidx.compose.animation.core.rememberInfiniteTransition(label = "art-shimmer")
    val shimmer by shimmerTransition.animateFloat(
        initialValue = 0.15f,
        targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(1350),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "art-shimmer-value",
    )
    val scan by shimmerTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(1200, easing = androidx.compose.animation.core.CubicBezierEasing(0.42f, 0f, 0.58f, 1f)),
            androidx.compose.animation.core.RepeatMode.Restart,
        ),
        label = "art-scan",
    )
    val applyScale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (applyPulse > 0 && !reduce) 1.04f else 1f,
        animationSpec = androidx.compose.animation.core.tween(if (reduce) 0 else 600, easing = com.overclocked.launcher.ui.components.RedesignEase),
        label = "apply-pop",
    )
    androidx.compose.runtime.LaunchedEffect(applyPulse) {
        if (applyPulse > 0) {
            kotlinx.coroutines.delay(600)
        }
    }
    val canvasScale = com.overclocked.launcher.ui.components.rememberFit()
    val focusManager = LocalFocusManager.current
    fun chooseArtworkTab(index: Int) {
        if (tabLabels.isEmpty()) return
        val next = index.mod(tabLabels.size)
        val label = tabLabels[next]
        if (label == "Metadata") showMetadata = true else {
            showMetadata = false
            artTypes.firstOrNull { (if (it == ArtType.BOX) "Boxart" else it.label) == label }?.let { artType = it }
        }
    }
    val tabIndexLatest = androidx.compose.runtime.rememberUpdatedState(tabIndex)
    androidx.compose.runtime.DisposableEffect(tabLabels) {
        com.overclocked.launcher.ArtworkShoulderBus.ownsShoulders = true
        com.overclocked.launcher.ArtworkShoulderBus.onShoulder = { step ->
            chooseArtworkTab(tabIndexLatest.value + step)
        }
        onDispose {
            com.overclocked.launcher.ArtworkShoulderBus.onShoulder = null
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(com.overclocked.launcher.ui.components.LocalCanvasScale provides canvasScale) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .modalOverlay(enterTarget = firstSourceFocus)
            .onFocusChanged { browserHasFocus = it.hasFocus }
            .background(Color(0xFF121116))
            .onPreviewKeyEvent { event ->
                val code = event.nativeKeyEvent.keyCode
                val l1 = code == android.view.KeyEvent.KEYCODE_BUTTON_L1 || event.key == androidx.compose.ui.input.key.Key.ButtonL1
                val r1 = code == android.view.KeyEvent.KEYCODE_BUTTON_R1 || event.key == androidx.compose.ui.input.key.Key.ButtonR1
                if (l1 || r1) {
                    if (event.type == androidx.compose.ui.input.key.KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) {
                        chooseArtworkTab(tabIndex + if (r1) 1 else -1)
                    }
                    return@onPreviewKeyEvent true
                }
                val down = event.type == androidx.compose.ui.input.key.KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0
                if (!down) return@onPreviewKeyEvent false
                when (event.key) {
                    androidx.compose.ui.input.key.Key.ButtonX -> { applySelection(); true }
                    androidx.compose.ui.input.key.Key.ButtonY -> { showPreview = !showPreview; true }
                    androidx.compose.ui.input.key.Key.DirectionLeft -> { focusManager.moveFocus(FocusDirection.Left); true }
                    androidx.compose.ui.input.key.Key.DirectionRight -> { focusManager.moveFocus(FocusDirection.Right); true }
                    androidx.compose.ui.input.key.Key.DirectionUp -> { focusManager.moveFocus(FocusDirection.Up); true }
                    androidx.compose.ui.input.key.Key.DirectionDown -> { focusManager.moveFocus(FocusDirection.Down); true }
                    else -> false
                }
            }
            .padding(start = com.overclocked.launcher.ui.components.canvasPx(48f), end = com.overclocked.launcher.ui.components.canvasPx(48f), top = com.overclocked.launcher.ui.components.canvasPx(72f), bottom = com.overclocked.launcher.ui.components.canvasPx(72f))
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Back",
                style = com.overclocked.launcher.ui.components.redesignTitle(20f, 700, Color(0xFF161116)),
                modifier = Modifier
                    .background(accent, RoundedCornerShape(com.overclocked.launcher.ui.components.canvasPx(8f)))
                    .clickable(onClick = onClose)
                    .padding(horizontal = com.overclocked.launcher.ui.components.canvasPx(16f), vertical = com.overclocked.launcher.ui.components.canvasPx(8f)),
            )
            Spacer(Modifier.width(com.overclocked.launcher.ui.components.canvasPx(16f)))
            Text("Artwork: $title", style = com.overclocked.launcher.ui.components.redesignTitle(32f, 700), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text("LB", style = com.overclocked.launcher.ui.components.redesignMono(12f))
            Spacer(Modifier.width(com.overclocked.launcher.ui.components.canvasPx(10f)))
            com.overclocked.launcher.ui.components.RedesignUnderlineTabs(
                labels = tabLabels,
                selected = tabIndex,
                onSelect = { index -> chooseArtworkTab(index) },
                fontPx = 26f,
                underlinePx = 2f,
            )
            Spacer(Modifier.width(com.overclocked.launcher.ui.components.canvasPx(10f)))
            Text("RB", style = com.overclocked.launcher.ui.components.redesignMono(14f))
            Spacer(Modifier.width(com.overclocked.launcher.ui.components.canvasPx(18f)))
            Text(
                "Apply",
                style = com.overclocked.launcher.ui.components.redesignTitle(20f, 700, if (selectedUrl != null) accent else Color(0xFF9A98A6)),
                modifier = Modifier.clickable { if (selectedUrl != null && downloadingUrl == null) applySelection() },
            )
        }
        Spacer(Modifier.height(com.overclocked.launcher.ui.components.canvasPx(8f)))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.08f)))
        Spacer(Modifier.height(com.overclocked.launcher.ui.components.canvasPx(12f)))
        Row(Modifier.weight(1f)) {
            Column(Modifier.width(com.overclocked.launcher.ui.components.canvasPx(328f)).fillMaxHeight()) {
                Text("SOURCES", style = com.overclocked.launcher.ui.components.redesignMono(13f))
                Spacer(Modifier.height(com.overclocked.launcher.ui.components.canvasPx(8f)))
                Column(Modifier.weight(1f).fillMaxWidth()) {
                ArtSource.entries.forEachIndexed { index, entry ->
                    androidx.compose.runtime.key(entry) {
                    val selected = source == entry
                    var focused by remember { mutableStateOf(false) }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .then(if (entry == ArtSource.STEAMGRIDDB) Modifier.focusRequester(firstSourceFocus) else Modifier)
                            .onFocusChanged { focused = it.isFocused }
                            .background(if (focused) accent.copy(alpha = 0.12f) else Color.Transparent)
                            .clickable {
                                if (entry == ArtSource.UPLOAD) onUploadImage?.invoke() else source = entry
                            }
                            .padding(horizontal = com.overclocked.launcher.ui.components.canvasPx(8f)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (selected) Box(Modifier.width(com.overclocked.launcher.ui.components.canvasPx(3f)).height(com.overclocked.launcher.ui.components.canvasPx(28f)).background(accent))
                        Spacer(Modifier.width(com.overclocked.launcher.ui.components.canvasPx(10f)))
                        Text("%02d".format(index + 1), style = com.overclocked.launcher.ui.components.redesignMono(15f, 700, accent))
                        Spacer(Modifier.width(com.overclocked.launcher.ui.components.canvasPx(10f)))
                        Text(
                            if (entry == ArtSource.UPLOAD) "+ Upload icon" else entry.label,
                            style = com.overclocked.launcher.ui.components.redesignTitle(28f, 600, if (selected) Color(0xFFF2F0F5) else Color(0xFF9A98A6)),
                            maxLines = 1,
                        )
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.08f)))
                    }
                }
                }
                Spacer(Modifier.height(com.overclocked.launcher.ui.components.canvasPx(10f)))
                Text(
                    when (source) {
                        ArtSource.BUILT_IN -> "The launcher bundles no built-in art. The image above is the one currently set."
                        ArtSource.STEAMGRIDDB -> "Grids from SteamGridDB, in your preferred region's language first."
                        ArtSource.SCREENSCRAPER -> "Box art, spines, heroes and logos from ScreenScraper, region by region."
                        ArtSource.THEGAMESDB -> "Front box art, fan art and logos from TheGamesDB."
                        ArtSource.IGDB -> "Covers and artwork from IGDB."
                        ArtSource.UPLOAD -> "Pick any image file on the device."
                    },
                    style = com.overclocked.launcher.ui.components.redesignBody(15f, 500, Color(0xFF9A98A6)),
                )
                val count = shownImages.size
                Text(
                    if (count == 1) "1 IMAGE FOUND" else "$count IMAGES FOUND",
                    style = com.overclocked.launcher.ui.components.redesignMono(13f),
                )
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(Color.White.copy(alpha = 0.08f)))
            Column(Modifier.weight(1f).padding(horizontal = com.overclocked.launcher.ui.components.canvasPx(20f))) {
                if (showMetadata) {
                    Text("Metadata", style = com.overclocked.launcher.ui.components.redesignTitle(22f, 700))
                    val md = currentMetadata
                    if (md == null) Text("No metadata fetched for this game yet.", style = com.overclocked.launcher.ui.components.redesignBody(15f, 500, Color(0xFF9A98A6)))
                    else {
                        md.description?.let { Text(it, style = com.overclocked.launcher.ui.components.redesignBody(15f, 500), maxLines = 6, overflow = TextOverflow.Ellipsis) }
                    }
                    Text(if (md == null) "Fetch metadata" else "Refresh metadata", style = com.overclocked.launcher.ui.components.redesignTitle(16f, 700, accent), modifier = Modifier.clickable { onFetchMetadata?.invoke() })
                } else {
                    Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.foundation.text.BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = com.overclocked.launcher.ui.components.redesignTitle(28f, 600),
                            modifier = Modifier.weight(1f).padding(bottom = 6.dp).drawBehind {
                                drawLine(Color.White.copy(alpha = 0.18f), androidx.compose.ui.geometry.Offset(0f, size.height), androidx.compose.ui.geometry.Offset(size.width, size.height), 2f)
                            },
                        )
                        Spacer(Modifier.width(com.overclocked.launcher.ui.components.canvasPx(12f)))
                        Text(if (searching) "Searching" else "Search", style = com.overclocked.launcher.ui.components.redesignTitle(18f, 700, accent), modifier = Modifier.clickable { runSearch(query) })
                        Spacer(Modifier.width(com.overclocked.launcher.ui.components.canvasPx(12f)))
                        Text(if (showPreview) "Hide preview" else "Show preview", style = com.overclocked.launcher.ui.components.redesignTitle(18f, 600), modifier = Modifier.clickable { showPreview = !showPreview })
                    }
                    if (searching && !reduce) {
                        val scanDensity = androidx.compose.ui.platform.LocalDensity.current
                        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().height(2.dp).clipToBounds()) {
                            val bar = maxWidth * 0.35f
                            val travel = with(scanDensity) { (maxWidth * (-0.35f + scan * 1.40f)).toPx() }
                            Box(
                                Modifier
                                    .width(bar)
                                    .height(2.dp)
                                    .graphicsLayer { translationX = travel }
                                    .background(
                                        androidx.compose.ui.graphics.Brush.horizontalGradient(
                                            listOf(Color.Transparent, accent, Color.Transparent),
                                        ),
                                    ),
                            )
                        }
                    }
                    }
                    Spacer(Modifier.height(com.overclocked.launcher.ui.components.canvasPx(12f)))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (artType == ArtType.BOX) "Boxart options" else "${artType.label} options", style = com.overclocked.launcher.ui.components.redesignTitle(22f, 700))
                        Text(if (!configured(source)) "NOT SET UP" else source.label.uppercase(), style = com.overclocked.launcher.ui.components.redesignMono(12f))
                    }
                    Spacer(Modifier.height(com.overclocked.launcher.ui.components.canvasPx(12f)))
                    when {
                        !configured(source) && source.searchable -> {
                            Text(
                                when (source) {
                                    ArtSource.STEAMGRIDDB -> "Add your SteamGridDB API key first. Browsing needs it, just like scraping."
                                    ArtSource.SCREENSCRAPER -> "ScreenScraper is not set up yet. This build has no shared credentials, add your own dev ID and password in Settings, Artwork, ScreenScraper."
                                    ArtSource.THEGAMESDB -> "TheGamesDB is not set up yet. Add its API key in Settings, Artwork, TheGamesDB API key."
                                    else -> "IGDB is not set up yet. Add the Twitch client ID and secret in Settings, Artwork, IGDB."
                                },
                                style = com.overclocked.launcher.ui.components.redesignBody(15f, 500, Color(0xFF9A98A6)),
                            )
                            Text("Open Settings", style = com.overclocked.launcher.ui.components.redesignTitle(16f, 700, accent), modifier = Modifier.clickable(onClick = onOpenSettings))
                        }
                        searching -> {
                            Text("Searching ${source.label}…", style = com.overclocked.launcher.ui.components.redesignBody(15f, 500, Color(0xFF9A98A6)))
                            LazyVerticalGrid(columns = GridCells.Fixed(columns), horizontalArrangement = Arrangement.spacedBy(com.overclocked.launcher.ui.components.canvasPx(24f)), verticalArrangement = Arrangement.spacedBy(com.overclocked.launcher.ui.components.canvasPx(16f)), modifier = Modifier.weight(1f)) {
                                items(8) {
                                    Box(Modifier.fillMaxWidth().aspectRatio(artType.cardAspect).background(Color.White.copy(alpha = 0.06f + 0.08f * shimmer)))
                                }
                            }
                        }
                        source == ArtSource.BUILT_IN -> {
                            Text(
                                if (currentBitmap != null) "This is the artwork currently set for “$title”." else "No artwork set for “$title” yet.",
                                style = com.overclocked.launcher.ui.components.redesignBody(15f, 500, Color(0xFF9A98A6)),
                            )
                        }
                        else -> when (val r = result) {
                            is SteamGridDb.GridSearchResult.Found -> {
                                if (shownImages.isEmpty()) Text("No ${artType.label.lowercase()} art in these results. Try another tab.", style = com.overclocked.launcher.ui.components.redesignBody(15f, 500, Color(0xFF9A98A6)))
                                else LazyVerticalGrid(columns = GridCells.Fixed(columns), horizontalArrangement = Arrangement.spacedBy(com.overclocked.launcher.ui.components.canvasPx(24f)), verticalArrangement = Arrangement.spacedBy(com.overclocked.launcher.ui.components.canvasPx(16f)), modifier = Modifier.weight(1f)) {
                                    items(shownImages, key = { it.url }) { image ->
                                        val thumb = rememberRemoteBitmap(image.thumbUrl ?: image.url)
                                        var focused by remember { mutableStateOf(false) }
                                        val lift by androidx.compose.animation.core.animateFloatAsState(if (focused && !reduce) 7f else 0f, androidx.compose.animation.core.tween(if (reduce) 0 else 280), label = "art-lift")
                                        Column(
                                            Modifier
                                                .onFocusChanged { focused = it.isFocused }
                                                .graphicsLayer { translationY = -lift; scaleX = if (focused && !reduce) 1.035f else 1f; scaleY = scaleX }
                                                .focusOutline(focused = focused)
                                                .clickable { selectedUrl = image.url },
                                        ) {
                                            Box(Modifier.fillMaxWidth().aspectRatio(artType.cardAspect).background(Color(0xFF1C1B21))) {
                                                if (thumb != null) Image(thumb, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                                            }
                                            Text(r.gameName, style = com.overclocked.launcher.ui.components.redesignBody(14f, 600), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(if (image.thumbUrl != null) "Cover" else "Art", style = com.overclocked.launcher.ui.components.redesignMono(11f))
                                        }
                                    }
                                }
                            }
                            SteamGridDb.GridSearchResult.NoMatch -> Text("No match on SteamGridDB for “$query”. Try a different name.", style = com.overclocked.launcher.ui.components.redesignBody(15f, 500, Color(0xFF9A98A6)))
                            SteamGridDb.GridSearchResult.NoImage -> Text("SteamGridDB knows this game but has no grid images for it.", style = com.overclocked.launcher.ui.components.redesignBody(15f, 500, Color(0xFF9A98A6)))
                            SteamGridDb.GridSearchResult.AuthFailed -> Text("The API key was rejected. Check the key in Settings.", style = com.overclocked.launcher.ui.components.redesignBody(15f, 500, Color(0xFF9A98A6)))
                            SteamGridDb.GridSearchResult.NetworkError -> Text("Couldn't reach SteamGridDB. Check the connection and try again.", style = com.overclocked.launcher.ui.components.redesignBody(15f, 500, Color(0xFF9A98A6)))
                            is SteamGridDb.GridSearchResult.HttpError -> Text("SteamGridDB error ${r.code}.", style = com.overclocked.launcher.ui.components.redesignBody(15f, 500, Color(0xFF9A98A6)))
                            null -> Text("Search to load artwork.", style = com.overclocked.launcher.ui.components.redesignBody(15f, 500, Color(0xFF9A98A6)))
                        }
                    }
                    downloadError?.let { Text(it, style = com.overclocked.launcher.ui.components.redesignBody(14f, 500, Color(0xFFE05C5C))) }
                }
            }
            if (showPreview) {
                Box(Modifier.width(1.dp).fillMaxHeight().background(Color.White.copy(alpha = 0.08f)))
                Column(Modifier.width(com.overclocked.launcher.ui.components.canvasPx(420f)).padding(start = com.overclocked.launcher.ui.components.canvasPx(16f))) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (artType == ArtType.BOX) "Current box art" else "Current ${artType.label.lowercase()}", style = com.overclocked.launcher.ui.components.redesignTitle(20f, 700))
                        Text(if (currentArtworkPath != null || currentSlotArtworkPaths.values.any { it != null }) "SET" else "NOT SET", style = com.overclocked.launcher.ui.components.redesignMono(12f, 700, accent))
                    }
                    Spacer(Modifier.height(com.overclocked.launcher.ui.components.canvasPx(10f)))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(if (artType == ArtType.ICON) 1f else artType.cardAspect)
                            .graphicsLayer { scaleX = applyScale; scaleY = applyScale }
                            .background(previewTint?.let { Color(it) } ?: Color(0xFF1C1B21)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (previewBitmap != null) Image(previewBitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    }
                    Spacer(Modifier.height(com.overclocked.launcher.ui.components.canvasPx(10f)))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(title, style = com.overclocked.launcher.ui.components.redesignTitle(18f, 700), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text("Expand", style = com.overclocked.launcher.ui.components.redesignTitle(15f, 600, accent), modifier = Modifier.clickable { if (previewBitmap != null) viewingFull = selectedUrl ?: "current" })
                        Spacer(Modifier.width(com.overclocked.launcher.ui.components.canvasPx(12f)))
                        Text("Delete", style = com.overclocked.launcher.ui.components.redesignTitle(15f, 600, accent), modifier = Modifier.clickable {
                            if (selectedUrl != null) selectedUrl = null else removeActive?.invoke()
                        })
                    }
                    Spacer(Modifier.height(com.overclocked.launcher.ui.components.canvasPx(12f)))
                    Text("PREVIEW BACKGROUND", style = com.overclocked.launcher.ui.components.redesignMono(12f))
                    Spacer(Modifier.height(com.overclocked.launcher.ui.components.canvasPx(8f)))
                    Row(horizontalArrangement = Arrangement.spacedBy(com.overclocked.launcher.ui.components.canvasPx(6f))) {
                        PREVIEW_TINTS.forEach { (_, argb) ->
                            Box(
                                Modifier
                                    .size(com.overclocked.launcher.ui.components.canvasPx(23f))
                                    .clip(CircleShape)
                                    .background(argb?.let { Color(it) } ?: Color(0xFF1C1B21))
                                    .clickable { previewTint = argb },
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(com.overclocked.launcher.ui.components.canvasPx(8f)))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.08f)))
        Row(Modifier.fillMaxWidth().padding(top = com.overclocked.launcher.ui.components.canvasPx(10f)), verticalAlignment = Alignment.CenterVertically) {
            Text(
                artTypes.joinToString("  ·  ") { type ->
                    val name = if (type == ArtType.BOX) "Box art" else type.label
                    name + if ((if (slotMode) currentSlotArtworkPaths[type.slot] else if (type == artType) currentArtworkPath else null) != null) " ✓ set" else " Not set"
                },
                style = com.overclocked.launcher.ui.components.redesignMono(14f),
                modifier = Modifier.weight(1f),
            )
            if (onScrapeArtwork != null) {
                Text(
                    "Scrape artwork",
                    style = com.overclocked.launcher.ui.components.redesignTitle(16f, 700, Color.White),
                    modifier = Modifier.background(accent, RoundedCornerShape(com.overclocked.launcher.ui.components.canvasPx(8f))).clickable(onClick = onScrapeArtwork).padding(horizontal = com.overclocked.launcher.ui.components.canvasPx(16f), vertical = com.overclocked.launcher.ui.components.canvasPx(10f)),
                )
            }
        }
        com.overclocked.launcher.ui.components.FilledModalHints(
            listOf(
                com.overclocked.launcher.ui.components.ControllerHint("A", "Select"),
                com.overclocked.launcher.ui.components.ControllerHint("B", "Back to game artwork"),
                com.overclocked.launcher.ui.components.ControllerHint("LB RB", "Artwork type"),
                com.overclocked.launcher.ui.components.ControllerHint("X", "Apply"),
                com.overclocked.launcher.ui.components.ControllerHint("Y", "Hide preview"),
            ),
        )
    }
    }

    // Full-size viewer for the preview (v0.2.2, bug 32): the selected
    // grid image at full resolution, or the current artwork.
    viewingFull?.let { key ->
        val fullBitmap = if (key == "current") {
            currentBitmap
        } else {
            rememberFullRemoteBitmap(key)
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
private fun BrowserSegmentedPill(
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
private fun ArtPreviewCard(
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
                PREVIEW_TINTS.forEach { (name, argb) ->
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
private object ThumbCache {
    val bitmaps = mutableMapOf<String, ImageBitmap>()
}

/** A SteamGridDB thumbnail, downsampled — null while it loads or on failure. */
@Composable
private fun rememberRemoteBitmap(url: String): ImageBitmap? {
    val context = androidx.compose.ui.platform.LocalContext.current
    // Render-test hook: a canned image instead of the network.
    com.overclocked.launcher.ui.components.LocalPreviewArtwork.current.values.firstOrNull()?.let { return it }
    var bitmap by remember(url) { mutableStateOf(ThumbCache.bitmaps[url]) }
    LaunchedEffect(url) {
        if (bitmap != null) return@LaunchedEffect
        bitmap = withContext(Dispatchers.IO) {
            // View-only: decode into the in-memory preview cache, never Rift artwork storage.
            runCatching {
                ArtworkPreviewCache.bitmap(url, 400)?.asImageBitmap()
            }.getOrNull()?.also {
                if (ThumbCache.bitmaps.size > 60) ThumbCache.bitmaps.clear()
                ThumbCache.bitmaps[url] = it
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
private fun rememberFullRemoteBitmap(url: String): ImageBitmap? {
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
private suspend fun saveSourceImage(
    context: android.content.Context, url: String, key: String, source: ArtSource, slot: ArtworkSlot
): String? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
    val folder = when {
        slot == ArtworkSlot.SPINE -> com.overclocked.launcher.data.RiftStorage.Folder.SCREENSCRAPER_SPINES
        source == ArtSource.SCREENSCRAPER -> com.overclocked.launcher.data.RiftStorage.Folder.SCREENSCRAPER
        else -> com.overclocked.launcher.data.RiftStorage.Folder.METADATA
    }
    val fileName = key.replace(Regex("[^A-Za-z0-9._-]"), "_") + "-" + source.name.lowercase() + ".jpg"
    val staged = com.overclocked.launcher.data.RiftStorage.stagingFile(context, fileName)
    if (!com.overclocked.launcher.data.RiftDownload.toFile(url, staged)) { staged.delete(); return@withContext null }
    val stored = com.overclocked.launcher.data.RiftStorage.commit(context, folder, fileName, staged)
    stored?.let { com.overclocked.launcher.ui.components.ArtworkCache.evict(it) }
    stored
}
