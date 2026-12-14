package com.overclocked.launcher.ui.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.overclocked.launcher.BuildConfig
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.data.AppUpdate
import com.overclocked.launcher.data.LauncherRepository
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 0.5.2 full-screen "update available" prompt (Chris, Dec 11): not a
 * toast — when the daily check finds a newer build, Rift takes over
 * the screen with a proper menu. "Download now" downloads the release
 * APK in-launcher (progress shown here) and opens the system
 * installer; "Later" (or B) snoozes the prompt for 24h — see
 * [AppUpdate.shouldPrompt]. It only ever shows while Rift is in the
 * foreground: the background worker still posts the system
 * notification, and this prompt appears when Rift comes back to the
 * front, so it never interrupts a game.
 *
 * Focus follows the panel lessons (PR #25): a Dialog window so focus
 * can't escape to the content behind, the key handler on the root
 * Box so B works from every focus state, and scrim/card tap handling
 * via detectTapGestures — never the theme clickable, which is
 * focusable and drew the giant ring. Focus lands on "Download now".
 *
 * The what's-new notes scroll three ways (Chris, Dec 11): touch drag
 * and the right stick (StickNav's wheel scroll, via the shared Dialog
 * wrapper) through verticalScroll, and D-pad / left stick by focusing
 * the notes box (up from the buttons) and pressing up/down — at the
 * bottom edge, down hands focus back to the buttons, which stay
 * pinned below the scroll area and always visible.
 */
@Composable
fun UpdatePrompt(
    repository: LauncherRepository,
    tag: String,
    versionCode: Int?,
    onLater: () -> Unit,
    onInstallStarted: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = LocalAccentColor.current
    var notes by remember(tag) { mutableStateOf<String?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf<Float?>(null) }
    var errorKind by remember { mutableStateOf<AppUpdate.UpdateErrorKind?>(null) }
    val downloadFocus = remember { FocusRequester() }
    val notesScroll = rememberScrollState()
    var notesFocused by remember { mutableStateOf(false) }
    val notesStepPx = with(LocalDensity.current) { 140.dp.toPx() }

    // What's-new excerpt, best-effort — the prompt shows immediately
    // and the notes fill in when they land (or never, offline).
    LaunchedEffect(tag) {
        notes = AppUpdate.fetchReleaseNotesExcerpt(context, repository)
    }

    // Land focus on "Download now" — retry once after the window
    // settles, same as the panels' focus placement.
    LaunchedEffect(Unit) {
        if (!runCatching { downloadFocus.requestFocus(); true }.getOrDefault(false)) {
            delay(120)
            runCatching { downloadFocus.requestFocus() }
        }
    }

    fun downloadAndInstall() {
        if (downloading) return
        downloading = true
        downloadProgress = 0f
        errorKind = null
        scope.launch {
            var file: String? = withContext(Dispatchers.IO) {
                AppUpdate.cachedApkLocation(context, tag)
            }
            if (file == null) {
                when (val result = AppUpdate.downloadUpdateApk(context, repository) { downloaded, total ->
                    downloadProgress = if (total > 0) {
                        (downloaded.toFloat() / total).coerceIn(0f, 1f)
                    } else {
                        null
                    }
                }) {
                    is AppUpdate.DownloadResult.Ok -> file = result.location
                    is AppUpdate.DownloadResult.Failed -> errorKind = result.kind
                }
            }
            downloading = false
            downloadProgress = null
            if (file == null) {
                if (errorKind == null) errorKind = AppUpdate.UpdateErrorKind.DownloadFailed
                return@launch
            }
            when (AppUpdate.installLocation(context, file)) {
                AppUpdate.InstallResult.Started -> onInstallStarted()
                AppUpdate.InstallResult.NeedsUnknownSources -> Toast.makeText(
                    context,
                    "Allow installing from Rift, then tap Download now again",
                    Toast.LENGTH_LONG
                ).show()
                AppUpdate.InstallResult.Failed -> errorKind = AppUpdate.UpdateErrorKind.DownloadFailed
            }
        }
    }

    Dialog(
        onDismissRequest = onLater,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            Modifier.fillMaxSize()
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (e.key) {
                        // B / Back / Escape = Later. Ignored mid-download
                        // so a stray press can't orphan the install.
                        Key.ButtonB, Key.Back, Key.Escape -> {
                            if (!downloading) onLater()
                            true
                        }
                        else -> false
                    }
                }
        ) {
            // Scrim: tap outside the card = Later. detectTapGestures,
            // NOT the theme clickable (focusable — giant ring, PR #25).
            Box(
                Modifier.fillMaxSize()
                    .background(Color(0xCC080710))
                    .pointerInput(downloading) {
                        detectTapGestures { if (!downloading) onLater() }
                    }
            )
            Column(
                Modifier
                    .align(Alignment.Center)
                    .width(760.dp)
                    .heightIn(max = 830.dp)
                    .background(OverclockedColors.Card, RoundedCornerShape(24.dp))
                    .border(1.dp, accent.copy(alpha = 0.38f), RoundedCornerShape(24.dp))
                    // Tap absorber only — not focusable, no ring.
                    .pointerInput(Unit) { detectTapGestures { } }
                    .padding(horizontal = 36.dp, vertical = 28.dp)
            ) {
                Text("RIFT UPDATE", style = sans(12f, 800, accent))
                Spacer(Modifier.height(6.dp))
                Text(
                    "A new Rift is ready",
                    style = riftTitle(34f, 800, OverclockedColors.TextPrimary)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Version ${AppUpdate.displayTag(tag)}" + (versionCode?.let { " (build $it)" } ?: "") + " is out — " +
                        "you're on ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}). " +
                        "Grab it now and stay current.",
                    style = sans(15f, 600, OverclockedColors.TextMuted)
                )
                notes?.let { excerpt ->
                    Spacer(Modifier.height(14.dp))
                    Text("WHAT'S NEW", style = sans(11f, 800, accent))
                    Spacer(Modifier.height(4.dp))
                    // Scrollable notes: touch drag and the right stick
                    // (wheel scroll from StickNav) ride verticalScroll;
                    // D-pad / left stick focus this box (up from the
                    // buttons) and step it with up/down. At either edge
                    // the key is left unconsumed so focus moves on —
                    // down at the bottom lands back on the buttons.
                    Box(Modifier.weight(1f, fill = false)) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (notesFocused) accent.copy(alpha = 0.55f)
                                    else Color.Transparent,
                                    RoundedCornerShape(12.dp)
                                )
                                .onFocusChanged { notesFocused = it.isFocused }
                                .onPreviewKeyEvent { e ->
                                    if (e.type != KeyEventType.KeyDown) {
                                        return@onPreviewKeyEvent false
                                    }
                                    when (e.key) {
                                        Key.DirectionDown -> {
                                            if (!notesScroll.canScrollForward) {
                                                false
                                            } else {
                                                scope.launch {
                                                    notesScroll.scrollBy(notesStepPx)
                                                }
                                                true
                                            }
                                        }
                                        Key.DirectionUp -> {
                                            if (!notesScroll.canScrollBackward) {
                                                false
                                            } else {
                                                scope.launch {
                                                    notesScroll.scrollBy(-notesStepPx)
                                                }
                                                true
                                            }
                                        }
                                        else -> false
                                    }
                                }
                                .focusable()
                                .verticalScroll(notesScroll)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                excerpt,
                                style = sans(
                                    13.5f, 600, OverclockedColors.TextPrimary, 1.35f
                                )
                            )
                        }
                        if (notesScroll.canScrollForward) {
                            Text(
                                "Scroll for more",
                                style = sans(11f, 700, OverclockedColors.TextMuted),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .background(
                                        OverclockedColors.Card.copy(alpha = 0.88f),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                if (downloading) {
                    Spacer(Modifier.height(16.dp))
                    val progress = downloadProgress
                    if (progress != null) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                            color = accent,
                            trackColor = OverclockedColors.CardElevated
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Downloading… ${(progress * 100).toInt()}%",
                            style = sans(12.5f, 600, OverclockedColors.TextMuted)
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = accent,
                            trackColor = OverclockedColors.CardElevated
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Downloading…",
                            style = sans(12.5f, 600, OverclockedColors.TextMuted)
                        )
                    }
                }
                errorKind?.let { kind ->
                    Spacer(Modifier.height(12.dp))
                    Text(
                        when (kind) {
                            is AppUpdate.UpdateErrorKind.RateLimited ->
                                "GitHub's hourly limit is used up — downloads resume at " +
                                    java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault())
                                        .format(java.util.Date(kind.resetAtMs)) + "."
                            AppUpdate.UpdateErrorKind.Truncated ->
                                "The download came down incomplete — tap Download now to retry."
                            AppUpdate.UpdateErrorKind.Offline ->
                                "Couldn't reach GitHub — check your connection and try again."
                            else -> "Couldn't download the update — try again in a bit."
                        },
                        style = sans(13f, 600, OverclockedColors.TextMuted)
                    )
                }
                Spacer(Modifier.height(18.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Button(
                        onClick = ::downloadAndInstall,
                        enabled = !downloading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = OverclockedColors.TextPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .focusRequester(downloadFocus)
                    ) {
                        Text(
                            if (downloading) "Downloading…" else "Download now",
                            style = riftTitle(16f, 800, OverclockedColors.TextPrimary)
                        )
                    }
                    OutlinedButton(
                        onClick = onLater,
                        enabled = !downloading,
                        modifier = Modifier
                            .width(180.dp)
                            .height(54.dp)
                    ) {
                        Text(
                            "Later",
                            style = riftTitle(16f, 800, OverclockedColors.TextPrimary)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Later snoozes this for a day. You can also update anytime in Settings → About.",
                    style = sans(12f, 600, OverclockedColors.TextMuted)
                )
            }
        }
    }
}
