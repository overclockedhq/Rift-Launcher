package com.overclocked.launcher.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.data.ReforgeCatalog
import com.overclocked.launcher.data.ReforgeEntry
import com.overclocked.launcher.data.ReforgeScan
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import java.io.File
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Synthetic package id for the in-Rift ReFORGE entry (not a real APK). */
const val REFORGE_PACKAGE_ID = "rift.internal.reforge"

private const val SCAN_PREFS = "reforge_scan"
private const val SCAN_ROOT_KEY = "root_uri"

/** F-115 tall-clean hammer (site reforge-icon.svg), drawn as vector strokes. */
@Composable
fun ReforgeHammerIcon(modifier: Modifier = Modifier, color: Color = LocalAccentColor.current) {
    Canvas(modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        fun path(vararg pts: Pair<Float, Float>, close: Boolean = false): Path =
            Path().apply {
                moveTo(pts[0].first * sx, pts[0].second * sy)
                pts.drop(1).forEach { lineTo(it.first * sx, it.second * sy) }
                if (close) close()
            }
        val stroke = Stroke(width = 1.7f * sx)
        drawPath(path(8.92f to 0.70f, 22.64f to 7.09f, 19.51f to 13.80f, 5.80f to 7.40f, close = true), color, style = stroke)
        drawPath(path(11.29f to 9.96f, 7.66f to 17.76f, 10.38f to 19.03f, 14.02f to 11.23f), color, style = stroke)
        drawPath(path(8.53f to 15.88f, 11.26f to 17.16f), color, style = stroke)
        drawPath(path(7.23f to 17.56f, 10.81f to 19.23f, 10.01f to 20.94f, 6.43f to 19.27f, close = true), color, style = stroke)
    }
}

/** Box art loader: disk-cached bitmap, no new dependency. */
@Composable
fun rememberReforgeArt(ctx: Context, art: String): ImageBitmap? {
    if (art.isBlank()) return null
    val url = if (art.startsWith("http")) art else "https://overclockedhq.com" + if (art.startsWith("/")) art else "/$art"
    val state = produceState<ImageBitmap?>(null, url) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(ctx.cacheDir, "reforge-art").apply { mkdirs() }
                val file = File(dir, url.hashCode().toString() + ".img")
                val bytes = if (file.exists()) file.readBytes()
                    else URL(url).readBytes().also { file.writeBytes(it) }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
    }
    return state.value
}

private sealed interface ScanState {
    data object NeedsGrant : ScanState
    data class Scanning(val filesSeen: Int) : ScanState
    data class Done(val matched: Int, val filesSeen: Int, val rootsFailed: Int, val truncated: Boolean) : ScanState
    data class Failed(val message: String) : ScanState
}

/**
 * ReFORGE, Sally redesign (Jan 1): Milestones-page aesthetic — flat
 * hairlines, quiet text tabs with a coral underline, no cards/pills,
 * official front box art at each console's true packaging aspect
 * (catalog `box.aspect`), never cropped or zoomed.
 *
 * Embedded in the Games tab (Games · ReFORGE · Milestones ·
 * Achievements); Grid/Cover Flow switchers live in the Games top bar
 * and fade in/out with the section, exactly like the Games views.
 * [embedded]=false keeps a standalone header for the legacy
 * Screen.REFORGE route.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReforgeScreen(
    ctx: Context,
    onBack: () -> Unit,
    embedded: Boolean = false,
    view: String = "Grid",
    onViewChange: (String) -> Unit = {},
    scanRoots: List<String> = emptyList(),
    onRegisterEntryClaim: ((() -> Boolean)?) -> Unit = {},
) {
    BackHandler(enabled = !embedded) { onBack() }
    val accent = LocalAccentColor.current
    val reduce = LocalReduceEffects.current
    val scope = rememberCoroutineScope()

    var entries by remember { mutableStateOf<List<ReforgeEntry>>(emptyList()) }
    var loadFailed by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf("All") }
    var selected by remember { mutableStateOf<ReforgeEntry?>(null) }
    var owned by remember { mutableStateOf<Set<String>>(emptySet()) }
    var scanState by remember { mutableStateOf<ScanState>(ScanState.NeedsGrant) }
    var pickedRoot by remember {
        mutableStateOf(ctx.getSharedPreferences(SCAN_PREFS, Context.MODE_PRIVATE).getString(SCAN_ROOT_KEY, null))
    }
    val firstTabFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        entries = withContext(Dispatchers.IO) { runCatching { ReforgeCatalog.load(ctx) }.getOrDefault(emptyList()) }
        loadFailed = entries.isEmpty()
    }
    LaunchedEffect(firstTabFocus) {
        onRegisterEntryClaim { runCatching { firstTabFocus.requestFocus(); true }.getOrDefault(false) }
    }

    fun runScan(extraRoot: String? = null) {
        val roots = (scanRoots + listOfNotNull(extraRoot ?: pickedRoot)).distinct().filter { it.isNotBlank() }
        if (roots.isEmpty()) {
            scanState = ScanState.NeedsGrant
            return
        }
        scanState = ScanState.Scanning(0)
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    ReforgeScan.scan(ctx, roots) { seen ->
                        scope.launch { if (scanState is ScanState.Scanning) scanState = ScanState.Scanning(seen) }
                    }
                }
            }
            result.onSuccess { r ->
                owned = ReforgeCatalog.detect(entries, r.fileNames)
                scanState = if (r.rootsScanned == 0) {
                    ScanState.Failed("Couldn't read the granted folder — grant it again.")
                } else {
                    ScanState.Done(owned.size, r.fileNames.size, r.rootsFailed, r.truncated)
                }
            }.onFailure {
                scanState = ScanState.Failed("Scan failed — try again or pick the folder again.")
            }
        }
    }

    // Auto-scan once the catalog is in, but only over roots Rift already
    // holds a grant for (ROM folders / a previously picked ReFORGE root).
    // No grant -> NeedsGrant with a real picker, never a stuck spinner.
    LaunchedEffect(entries.isNotEmpty()) {
        if (entries.isNotEmpty() && scanState is ScanState.NeedsGrant) runScan()
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            pickedRoot = uri.toString()
            ctx.getSharedPreferences(SCAN_PREFS, Context.MODE_PRIVATE)
                .edit().putString(SCAN_ROOT_KEY, pickedRoot).apply()
            runScan(pickedRoot)
        }
    }

    val shown = entries.filter { e ->
        when (filter) {
            "ROM Hacks" -> e.category.contains("rom", ignoreCase = true)
            "Pokémon" -> e.title.contains("Pokémon") || e.tags.any { it.equals("pokemon", true) }
            "Recomps" -> !e.category.contains("rom", ignoreCase = true)
            "Installed" -> e.id in owned
            "Updates" -> false // installed-version tracking not wired yet; honest empty state below
            else -> true
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(RedesignBg)
            .padding(
                start = canvasPx(64f), end = canvasPx(64f),
                top = if (embedded) canvasPx(174f) else canvasPx(48f),
                bottom = canvasPx(24f),
            )
    ) {
        if (!embedded) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ReforgeHammerIcon(Modifier.size(canvasPx(44f)))
                Spacer(Modifier.width(canvasPx(14f)))
                Text("ReFORGE", style = redesignTitle(56f, 700), maxLines = 1)
                Spacer(Modifier.width(canvasPx(16f)))
                Text(
                    "Recomp downloads · own copy required",
                    style = redesignBody(19f, 500, RedesignMuted),
                    modifier = Modifier.padding(top = canvasPx(14f)),
                )
                Spacer(Modifier.weight(1f))
                listOf("Grid", "Cover Flow").forEach { v ->
                    ReforgeTextTab(v, view == v, accent) { onViewChange(v) }
                    Spacer(Modifier.width(canvasPx(28f)))
                }
            }
            Spacer(Modifier.height(canvasPx(10f)))
            Box(Modifier.fillMaxWidth().height(1.dp).background(RedesignLine))
        }

        // Milestones-style stat strip: big number, quiet label, hairlines.
        Row(
            Modifier.fillMaxWidth().padding(vertical = canvasPx(18f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ReforgeStat("${entries.size}", "titles")
            ReforgeStatDivider()
            ReforgeStat("${owned.size}", "you have this")
            ReforgeStatDivider()
            ReforgeStat("${entries.count { it.category.contains("rom", true) }}", "ROM hack patches")
            Spacer(Modifier.weight(1f))
            ScanStatusLine(
                state = scanState,
                accent = accent,
                onAllow = { picker.launch(null) },
                onRescan = { runScan() },
                onChangeFolder = { picker.launch(null) },
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(RedesignLine))

        // Filter text tabs — same underline language as the top bar.
        Row(
            Modifier.padding(top = canvasPx(14f), bottom = canvasPx(6f)),
            horizontalArrangement = Arrangement.spacedBy(canvasPx(30f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf("All", "Recomps", "ROM Hacks", "Pokémon", "Installed", "Updates").forEachIndexed { i, f ->
                ReforgeTextTab(
                    label = f,
                    selected = filter == f,
                    accent = accent,
                    focusRequester = if (i == 0) firstTabFocus else null,
                ) { filter = f }
            }
        }

        when {
            loadFailed -> ReforgeEmpty("Couldn't load the catalog. Check your connection and reopen ReFORGE.")
            entries.isEmpty() -> ReforgeEmpty("Loading the catalog…")
            shown.isEmpty() -> ReforgeEmpty(
                when (filter) {
                    "Installed" -> "Nothing matched yet — allow a scan of your game folders and matches land here."
                    "Updates" -> "Update checks arrive with installed tracking. Nothing to update yet."
                    else -> "Nothing here under $filter yet."
                }
            )
            else -> AnimatedContent(
                targetState = view,
                transitionSpec = {
                    (fadeIn(tween(if (reduce) 0 else 280, easing = RedesignEase)) +
                        slideInHorizontally(tween(if (reduce) 0 else 280, easing = RedesignEase)) { it / 12 })
                        .togetherWith(fadeOut(tween(if (reduce) 0 else 180)))
                },
                label = "reforge-view",
            ) { v ->
                if (v == "Grid") {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(6),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = canvasPx(16f)),
                        horizontalArrangement = Arrangement.spacedBy(canvasPx(28f)),
                        verticalArrangement = Arrangement.spacedBy(canvasPx(30f)),
                    ) {
                        items(shown, key = { it.id }) { e ->
                            ReforgeBox(ctx, e, e.id in owned, accent) { selected = e }
                        }
                    }
                } else {
                    val pager = rememberPagerState { shown.size }
                    Column(Modifier.fillMaxSize()) {
                        HorizontalPager(
                            state = pager,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = canvasPx(420f)),
                            pageSpacing = canvasPx(40f),
                        ) { i ->
                            val e = shown[i]
                            Box(
                                Modifier.fillMaxSize().graphicsLayer {
                                    val o = (pager.currentPage - i).toFloat() +
                                        pager.currentPageOffsetFraction
                                    rotationY = o * 28f
                                    val s = 1f - kotlin.math.abs(o).coerceAtMost(1f) * 0.12f
                                    scaleX = s
                                    scaleY = s
                                    alpha = 1f - kotlin.math.abs(o).coerceAtMost(1f) * 0.35f
                                },
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                ReforgeCover(ctx, e, e.id in owned, accent, large = true) { selected = e }
                            }
                        }
                        shown.getOrNull(pager.currentPage)?.let { e ->
                            Column(
                                Modifier.fillMaxWidth().padding(vertical = canvasPx(14f)),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(e.title, style = redesignTitle(34f, 600), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${e.console} · ${e.version}" + if (e.id in owned) " · YOU HAVE THIS" else "",
                                    style = redesignMono(18f, 600, if (e.id in owned) RedesignOk else RedesignMuted),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    selected?.let { e -> ReforgeDetail(e, accent) { selected = null } }
}

@Composable
private fun ReforgeStat(value: String, label: String) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(value, style = redesignTitle(44f, 700), maxLines = 1)
        Spacer(Modifier.width(canvasPx(10f)))
        Text(label, style = redesignBody(19f, 500, RedesignMuted), modifier = Modifier.padding(bottom = canvasPx(6f)))
    }
}

@Composable
private fun ReforgeStatDivider() {
    Box(
        Modifier
            .padding(horizontal = canvasPx(28f))
            .width(1.dp)
            .height(canvasPx(44f))
            .background(RedesignLine)
    )
}

@Composable
private fun ScanStatusLine(
    state: ScanState,
    accent: Color,
    onAllow: () -> Unit,
    onRescan: () -> Unit,
    onChangeFolder: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(canvasPx(18f))) {
        when (state) {
            is ScanState.NeedsGrant -> {
                Text("See which recomps match games you already have", style = redesignBody(19f, 500, RedesignMuted))
                ReforgeTextTab("Allow scan", selected = true, accent = accent, onClick = onAllow)
            }
            is ScanState.Scanning ->
                Text("Scanning your granted folders… ${state.filesSeen} files", style = redesignBody(19f, 500, accent))
            is ScanState.Done -> {
                Text(
                    buildString {
                        append(if (state.matched > 0) "We see you have this — ${state.matched} ready to reforge"
                               else "No matches in ${state.filesSeen} files scanned")
                        if (state.rootsFailed > 0) append(" · ${state.rootsFailed} folder(s) unreadable")
                        if (state.truncated) append(" · scan capped")
                    },
                    // Bigger, matching Rescan/Change (24 title) — Chris
                    // Jan 1 10:35 PM PT; buttons themselves unchanged.
                    style = redesignTitle(24f, 600, if (state.matched > 0) RedesignOk else RedesignMuted),
                )
                ReforgeTextTab("Rescan", selected = false, accent = accent, onClick = onRescan)
                ReforgeTextTab("Change folder", selected = false, accent = accent, onClick = onChangeFolder)
            }
            is ScanState.Failed -> {
                Text(state.message, style = redesignBody(19f, 500, accent))
                ReforgeTextTab("Pick folder", selected = true, accent = accent, onClick = onChangeFolder)
            }
        }
    }
}

/** Quiet text tab with the coral underline — HeaderTab's language. */
@Composable
private fun ReforgeTextTab(
    label: String,
    selected: Boolean,
    accent: Color,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            label,
            style = redesignTitle(24f, 600, if (selected || focused) RedesignText else RedesignTabIdle),
            maxLines = 1,
            modifier = Modifier
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .onFocusChanged { focused = it.isFocused }
                .clickable { onClick() }
                .padding(bottom = canvasPx(6f)),
        )
        Box(
            Modifier
                .width(canvasPx(44f))
                .height(canvasPx(3.5f))
                .background(if (selected || focused) accent else Color.Transparent, RoundedCornerShape(canvasPx(3f)))
        )
    }
}

@Composable
private fun ReforgeEmpty(message: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(message, style = redesignBody(22f, 500, RedesignMuted), textAlign = TextAlign.Center)
    }
}

/** Grid cell: full official box, bottom-aligned on a shared shelf line. */
@Composable
private fun ReforgeBox(ctx: Context, e: ReforgeEntry, owned: Boolean, accent: Color, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.03f else 1f, tween(180, easing = RedesignEase), label = "box-scale")
    Column(
        Modifier
            .onFocusChanged { focused = it.isFocused }
            .clickable { onClick() }
            .graphicsLayer { scaleX = scale; scaleY = scale }
    ) {
        Box(
            Modifier.fillMaxWidth().height(canvasPx(300f)),
            contentAlignment = Alignment.BottomCenter,
        ) {
            ReforgeCoverArt(ctx, e, accent, focused, Modifier.fillMaxHeight())
        }
        Spacer(Modifier.height(canvasPx(10f)))
        Box(
            Modifier.fillMaxWidth().height(1.dp)
                .background(if (focused) accent else RedesignLine)
        )
        Spacer(Modifier.height(canvasPx(10f)))
        Text(
            e.console.uppercase() + if (e.category.contains("rom", true)) " · ROM HACK" else "",
            style = redesignMono(15f, 700, accent),
            maxLines = 1,
        )
        Text(e.title, style = redesignTitle(23f, 600), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
            e.version + if (owned) " · YOU HAVE THIS" else "",
            style = redesignBody(18f, 500, if (owned) RedesignOk else RedesignMuted),
            maxLines = 1,
        )
    }
}

/** Cover Flow centerpiece: the whole box at its console's aspect. */
@Composable
private fun ReforgeCover(ctx: Context, e: ReforgeEntry, owned: Boolean, accent: Color, large: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier
            .fillMaxHeight(if (large) 0.92f else 1f)
            .onFocusChanged { focused = it.isFocused }
            .clickable { onClick() },
        contentAlignment = Alignment.BottomCenter,
    ) {
        ReforgeCoverArt(ctx, e, accent, focused, Modifier.fillMaxHeight())
    }
}

@Composable
private fun ReforgeCoverArt(ctx: Context, e: ReforgeEntry, accent: Color, focused: Boolean, modifier: Modifier) {
    val art = rememberReforgeArt(ctx, e.art)
    Box(
        modifier
            .aspectRatio(e.boxAspect.coerceIn(0.45f, 1.6f))
            .clip(RoundedCornerShape(canvasPx(6f)))
            .background(Color(0xFF1A1A22))
            .border(
                if (focused) 2.dp else 1.dp,
                if (focused) accent else Color.White.copy(alpha = 0.08f),
                RoundedCornerShape(canvasPx(6f)),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (art != null) {
            // Fit, never Crop: the full official box, logo and all.
            Image(art, contentDescription = e.title, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        } else {
            Column(
                Modifier.padding(canvasPx(14f)),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ReforgeHammerIcon(Modifier.size(canvasPx(36f)), accent)
                Spacer(Modifier.height(canvasPx(8f)))
                Text(e.title, style = redesignTitle(20f, 600), textAlign = TextAlign.Center, maxLines = 3)
                Text(e.console, style = redesignMono(14f, 600, RedesignMuted))
            }
        }
    }
}

@Composable
private fun ReforgeDetail(e: ReforgeEntry, accent: Color, onClose: () -> Unit) {
    val uri = LocalUriHandler.current
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = RedesignBg,
        title = { Text(e.title, style = redesignTitle(32f, 700)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("${e.console} · ${e.version}", style = redesignMono(17f, 600, accent))
                Spacer(Modifier.height(canvasPx(12f)))
                Box(Modifier.fillMaxWidth().height(1.dp).background(RedesignLine))
                Spacer(Modifier.height(canvasPx(12f)))
                if (e.notes.isNotBlank()) Text(e.notes, style = redesignBody(20f, 500, RedesignSecondary))
                Spacer(Modifier.height(canvasPx(12f)))
                Text("Own copy: ${e.ownCopySource}", style = redesignBody(19f, 500, RedesignMuted))
                if (e.guideVersion.isNotBlank() || e.guideFiles.isNotBlank()) {
                    Text("Required: ${e.guideVersion} ${e.guideFiles}".trim(), style = redesignBody(19f, 500, RedesignMuted))
                }
                e.setupSteps.forEachIndexed { i, s ->
                    Text("${i + 1}. $s", style = redesignBody(19f, 500, RedesignSecondary))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (e.downloadUrl.isNotBlank()) uri.openUri(e.downloadUrl) }) {
                Text(
                    if (e.category.contains("rom", true)) "Get official patch" else "Download",
                    style = redesignTitle(22f, 700, accent),
                )
            }
        },
        dismissButton = {
            Row {
                if (e.sourceRepo.isNotBlank()) {
                    TextButton(onClick = { uri.openUri(e.sourceRepo) }) {
                        Text("Source", style = redesignBody(20f, 600, RedesignMuted))
                    }
                }
                if (e.article.isNotBlank()) {
                    TextButton(onClick = { uri.openUri("https://overclockedhq.com" + e.article) }) {
                        Text("Coverage", style = redesignBody(20f, 600, RedesignMuted))
                    }
                }
                TextButton(onClick = onClose) {
                    Text("Close", style = redesignBody(20f, 600, RedesignMuted))
                }
            }
        },
    )
}
