package com.overclocked.launcher.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.DialogProperties
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameMetadata
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.TileBorder
import com.overclocked.launcher.ui.theme.focusOutline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

/**
 * Full game detail screen (B72, Chris's Dec 6 design): big artwork on the
 * left with the gameplay video under it; facts, HowLongToBeat, the
 * RetroAchievements set, screenshots and sources on the right. Opened from
 * Cover Flow, the long-press "Game details" entry, and the Y sheet's
 * "Full details" button. It never launches on open; Play does.
 */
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
    /** RetroAchievements block (filled in by the RA integration); null shows the sign-in hint. */
    retroAchievements: (@Composable () -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    var editOpen by remember { mutableStateOf(false) }
    val displayArt = artworkPath ?: heroArtworkPath
    val art = rememberArtworkBitmap(context, displayArt, maxDim = 720)
    val playFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { playFocus.requestFocus() } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(OverclockedColors.Background.copy(alpha = 0.97f))
                .padding(horizontal = 28.dp, vertical = 22.dp)
        ) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                // LEFT: artwork + video
                Column(Modifier.weight(0.42f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(OverclockedColors.Card)
                            .border(TileBorder, RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (art != null) {
                            Image(art, contentDescription = game.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            Text(game.title, style = sans(20f, 800, OverclockedColors.TextMuted), modifier = Modifier.padding(16.dp))
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    SectionTitle("GAMEPLAY VIDEO")
                    val video = metadata?.videoUrl
                    val isYouTube = video != null && ("youtube.com" in video || "youtu.be" in video)
                    when {
                        video == null -> Text(
                            "No video yet. Add a ScreenScraper or EmuMovies login in Settings → Artwork & SteamGridDB → " +
                                "Metadata sources to fetch gameplay video.",
                            style = sans(12f, 600, OverclockedColors.TextMuted)
                        )
                        isYouTube -> PillButton("▶ Watch trailer on YouTube") { openExternalUrl(context, video) }
                        else -> VideoSnap(
                            url = video,
                            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(14.dp))
                        )
                    }
                }

                // RIGHT: details
                Column(Modifier.weight(0.58f).fillMaxHeight()) {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        SectionTitle("GAME DETAILS")
                        Text(game.title, style = sans(26f, 800, OverclockedColors.TextPrimary))
                        val systemLabel = if (game.id.startsWith("app:")) "Android app" else game.system.label
                        Text(
                            systemLabel + if (emulatorLabel.isNotBlank()) " · via $emulatorLabel" else "",
                            style = sans(13f, 700, accent)
                        )
                        Spacer(Modifier.height(12.dp))
                        if (metadata == null || !metadata.hasAnything) {
                            Text("No metadata yet.", style = sans(13f, 700, OverclockedColors.TextMuted))
                            Spacer(Modifier.height(6.dp))
                            PillButton("Fetch metadata", onClick = onFetchMetadata)
                        } else {
                            Text(
                                metadata.description ?: "No description yet for this game.",
                                style = sans(13.5f, 500, OverclockedColors.TextPrimary, lineHeight = 19f)
                            )
                            Spacer(Modifier.height(12.dp))
                            Fact("Released", metadata.releaseDate ?: metadata.releaseYear?.toString())
                            Fact("Developer", metadata.developer)
                            Fact("Publisher", metadata.publisher)
                            Fact("Genres", metadata.displayGenres.joinToString(", ").ifBlank { null })
                            Fact("Players", metadata.players)
                            Fact(
                                "Rating",
                                metadata.rating?.let {
                                    String.format(Locale.US, "%.1f / 10", it) + (metadata.ratingSource?.let { s -> " · $s" } ?: "")
                                }
                            )
                        }
                        Fact("Played", playtime?.takeIf { it.totalMinutes > 0 }?.let { formatPlaytime(it.totalMinutes) })

                        if (metadata?.hltbMainHours != null || metadata?.hltbExtraHours != null || metadata?.hltbCompletionistHours != null) {
                            Spacer(Modifier.height(14.dp))
                            SectionTitle("HOWLONGTOBEAT")
                            val parts = listOfNotNull(
                                metadata.hltbMainHours?.let { "Main ~${fmtHours(it)}" },
                                metadata.hltbExtraHours?.let { "+Extras ~${fmtHours(it)}" },
                                metadata.hltbCompletionistHours?.let { "100% ~${fmtHours(it)}" },
                            )
                            Text(
                                parts.joinToString(" · ") + (metadata.hltbReviewScore?.let { " · Score $it/100" } ?: ""),
                                style = sans(13f, 700, OverclockedColors.TextPrimary)
                            )
                        }

                        Spacer(Modifier.height(14.dp))
                        SectionTitle("RETROACHIEVEMENTS")
                        if (retroAchievements != null) retroAchievements()
                        else Text(
                            "Sign in to RetroAchievements in Settings → Accounts to see this game's set.",
                            style = sans(12.5f, 600, OverclockedColors.TextMuted)
                        )

                        val shots = metadata?.screenshots.orEmpty()
                        if (shots.isNotEmpty()) {
                            Spacer(Modifier.height(14.dp))
                            SectionTitle("SCREENSHOTS")
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(shots) { url ->
                                    val bmp = rememberRemoteBitmap(url)
                                    Box(
                                        Modifier
                                            .height(110.dp)
                                            .aspectRatio(16f / 10f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(OverclockedColors.Card)
                                    ) {
                                        if (bmp != null) Image(bmp, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    }
                                }
                            }
                        }
                        metadata?.sources?.takeIf { it.isNotEmpty() }?.let {
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "Sources: " + it.joinToString(", ") + if (metadata.userEdited) " · Hand-edited" else "",
                                style = sans(11f, 600, OverclockedColors.TextMuted)
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        PillButton("Play", filled = true, modifier = Modifier.focusRequester(playFocus), onClick = onPlay)
                        PillButton("Edit metadata") { editOpen = true }
                        metadata?.manualUrl?.let { url -> PillButton("Open manual") { openExternalUrl(context, url) } }
                        PillButton("Close", onClick = onDismiss)
                    }
                }
            }
        }
    }

    if (editOpen) {
        EditMetadataDialog(
            metadata = metadata,
            onSave = { onSaveMetadata(it); editOpen = false },
            onDismiss = { editOpen = false }
        )
    }
}

private fun fmtHours(h: Double): String =
    if (h % 1.0 == 0.0) "${h.toInt()}h" else String.format(Locale.US, "%.1fh", h)

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = sans(11f, 800, OverclockedColors.TextMuted), modifier = Modifier.padding(bottom = 6.dp))
}

@Composable
private fun Fact(label: String, value: String?) {
    if (value.isNullOrBlank()) return
    Row(Modifier.padding(vertical = 2.dp)) {
        Text(label, style = sans(12.5f, 700, OverclockedColors.TextMuted), modifier = Modifier.width(96.dp))
        Text(value, style = sans(12.5f, 700, OverclockedColors.TextPrimary))
    }
}

@Composable
private fun PillButton(label: String, filled: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val accent = LocalAccentColor.current
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(if (filled) accent else Color(0x14FFFFFF))
            .border(1.dp, if (filled) accent else Color(0x22FFFFFF), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .focusOutline()
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Text(label, style = sans(13f, 800, if (filled) Color.White else OverclockedColors.TextPrimary))
    }
}

/** Muted, looping inline player for mp4 snaps. */
@Composable
private fun VideoSnap(url: String, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier.background(Color.Black),
        factory = { ctx ->
            VideoView(ctx).apply {
                setOnPreparedListener { mp ->
                    mp.isLooping = true
                    mp.setVolume(0f, 0f)
                    start()
                }
                setOnErrorListener { _, _, _ -> true }
                setVideoURI(Uri.parse(url))
            }
        },
        onRelease = { it.stopPlayback() }
    )
}

/** Downloads a remote image once into filesDir/metadata-cache and decodes it downsampled. */
@Composable
private fun rememberRemoteBitmap(url: String, maxDim: Int = 480): ImageBitmap? {
    val context = LocalContext.current
    val bmp by produceState<ImageBitmap?>(initialValue = null, url) {
        value = withContext(Dispatchers.IO) { loadRemoteBitmap(context, url, maxDim) }
    }
    return bmp
}

private fun loadRemoteBitmap(context: Context, url: String, maxDim: Int): ImageBitmap? = runCatching {
    val dir = File(context.filesDir, "metadata-cache").apply { mkdirs() }
    val name = MessageDigest.getInstance("SHA-1").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }
    val file = File(dir, name)
    if (!file.exists() || file.length() == 0L) {
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000; readTimeout = 30_000
            setRequestProperty("User-Agent", "RiftLauncher/0.4.5 (https://overclockedhq.com)")
        }
        try {
            if (c.responseCode != 200) return null
            val tmp = File(dir, "$name.part")
            c.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
            tmp.renameTo(file)
        } finally {
            c.disconnect()
        }
    }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= maxDim && bounds.outHeight / (sample * 2) >= maxDim) sample *= 2
    BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
}.getOrNull()

/** Hand-edit dialog; saving flags the record userEdited so a re-scrape only fills blanks. */
@Composable
private fun EditMetadataDialog(metadata: GameMetadata?, onSave: (GameMetadata) -> Unit, onDismiss: () -> Unit) {
    val accent = LocalAccentColor.current
    val base = metadata ?: GameMetadata()
    var description by remember { mutableStateOf(base.description.orEmpty()) }
    var releaseYear by remember { mutableStateOf(base.releaseYear?.toString().orEmpty()) }
    var developer by remember { mutableStateOf(base.developer.orEmpty()) }
    var publisher by remember { mutableStateOf(base.publisher.orEmpty()) }
    var genres by remember { mutableStateOf(base.displayGenres.joinToString(", ")) }
    var players by remember { mutableStateOf(base.players.orEmpty()) }
    var rating by remember { mutableStateOf(base.rating?.let { String.format(Locale.US, "%.1f", it) }.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OverclockedColors.CardElevated,
        title = { Text("Edit metadata", color = OverclockedColors.TextPrimary) },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                Text(
                    "Your edits stick. A later scrape only fills in fields you left blank.",
                    style = sans(11.5f, 600, OverclockedColors.TextMuted),
                    modifier = Modifier.fillMaxWidth()
                )
                EditField("Description", description, singleLine = false) { description = it }
                EditField("Release year", releaseYear) { releaseYear = it.filter(Char::isDigit).take(4) }
                EditField("Developer", developer) { developer = it }
                EditField("Publisher", publisher) { publisher = it }
                EditField("Genres (comma separated)", genres) { genres = it }
                EditField("Players", players) { players = it }
                EditField("Rating (0-10)", rating) { rating = it.filter { c -> c.isDigit() || c == '.' }.take(4) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val genreList = genres.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                onSave(
                    base.copy(
                        description = description.trim().ifBlank { null },
                        releaseYear = releaseYear.toIntOrNull(),
                        developer = developer.trim().ifBlank { null },
                        publisher = publisher.trim().ifBlank { null },
                        genres = genreList,
                        genre = if (genreList.isEmpty()) null else base.genre,
                        players = players.trim().ifBlank { null },
                        rating = rating.toDoubleOrNull()?.coerceIn(0.0, 10.0),
                        ratingSource = if (rating.toDoubleOrNull() != base.rating) "Hand-edited" else base.ratingSource,
                        userEdited = true,
                        fetchedEpochMs = if (base.fetchedEpochMs == 0L) System.currentTimeMillis() else base.fetchedEpochMs,
                    )
                )
            }) { Text("Save", color = accent) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = OverclockedColors.TextMuted) } }
    )
}

@Composable
private fun EditField(label: String, value: String, singleLine: Boolean = true, onChange: (String) -> Unit) {
    val accent = LocalAccentColor.current
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, color = OverclockedColors.TextMuted) },
        singleLine = singleLine,
        maxLines = if (singleLine) 1 else 6,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = OverclockedColors.TextPrimary,
            unfocusedTextColor = OverclockedColors.TextPrimary,
            focusedBorderColor = accent,
            cursorColor = accent,
        )
    )
}
