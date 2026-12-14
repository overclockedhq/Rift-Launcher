package com.overclocked.launcher.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.overclocked.launcher.BuildConfig
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.data.AppUpdate
import com.overclocked.launcher.data.LauncherRepository
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.TileBorder
import com.overclocked.launcher.ui.theme.clickable
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * v0.4.2 Updates section (Settings > About): current version, the
 * daily-check toggle, a manual "Check for updates" button, the last
 * check time, and — when a newer build is available — the new version
 * with a Download button. The download happens inside the launcher
 * (with progress shown here) and opens the system installer when it
 * finishes; the install itself stays manual, Android makes the user
 * confirm. [autoDownload] is set when the user tapped "Download" on
 * the update notification — the download starts as soon as the
 * section opens, and the flag is consumed exactly once.
 */
@Composable
fun UpdatesCard(
    repository: LauncherRepository,
    modifier: Modifier = Modifier,
    autoDownload: Boolean = false,
    onAutoDownloadConsumed: () -> Unit = {},
    // 0.5.2: a manual check that finds a newer build also pops the
    // full-screen prompt (the user asked, so snooze doesn't apply).
    onUpdateAvailable: (tag: String, versionCode: Int?) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = LocalAccentColor.current
    val state by repository.updateState.collectAsState(initial = AppUpdate.UpdateState())
    // Locals: smart casts don't work on state.latestTag directly
    // (state is a delegated property), so capture them once here.
    val latestTag = state.latestTag
    val latestVersionCode = state.latestVersionCode
    var checking by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf<Float?>(null) }
    var errorKind by remember { mutableStateOf<AppUpdate.UpdateErrorKind?>(null) }

    val notificationsDenied = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED

    fun checkNow() {
        if (checking) return
        checking = true
        errorKind = null
        scope.launch {
            val result = runCatching {
                AppUpdate.checkForUpdate(context, repository, manual = true)
            }.getOrNull()
            checking = false
            errorKind = result?.errorKind
                ?: if (result == null) AppUpdate.UpdateErrorKind.Offline else null
            if (result != null && result.available && result.latestTag != null) {
                onUpdateAvailable(result.latestTag, result.latestVersionCode)
            }
        }
    }

    fun downloadAndInstall() {
        if (downloading) return
        downloading = true
        downloadProgress = 0f
        errorKind = null
        scope.launch {
            var file: String? = if (state.apkCached && latestTag != null) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    AppUpdate.cachedApkLocation(context, latestTag)
                }
            } else {
                null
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
                AppUpdate.InstallResult.Started -> Unit
                AppUpdate.InstallResult.NeedsUnknownSources -> Toast.makeText(
                    context,
                    "Allow installing from Rift, then tap Download again",
                    Toast.LENGTH_LONG
                ).show()
                AppUpdate.InstallResult.Failed -> errorKind = AppUpdate.UpdateErrorKind.DownloadFailed
            }
        }
    }

    // Notification "Download" action: the update is already known
    // (the worker only notifies when one is available), so start the
    // download as soon as this section opens. If the stored state
    // hasn't loaded yet (never checked), check first — this effect
    // re-fires when the result lands.
    LaunchedEffect(autoDownload, state.lastCheckedAt, state.available) {
        if (!autoDownload) return@LaunchedEffect
        if (state.lastCheckedAt == 0L) {
            checkNow()
            return@LaunchedEffect
        }
        onAutoDownloadConsumed()
        if (state.available) downloadAndInstall()
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = GlassFill),
        border = TileBorder,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("UPDATES", style = sans(11f, 800, accent))
            Spacer(Modifier.height(4.dp))
            Text(
                "Current version ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                style = riftTitle(16f, 800, OverclockedColors.TextPrimary)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Checks GitHub for new builds and tells you when one is out. Installing is still up to you.",
                style = sans(13.5f, 600, OverclockedColors.TextMuted)
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Check for updates automatically",
                        style = sans(14f, 800, OverclockedColors.TextPrimary)
                    )
                    Text(
                        "On launch, on wake, and daily in the background",
                        style = sans(12.5f, 600, OverclockedColors.TextMuted)
                    )
                }
                Switch(
                    checked = state.autoCheckEnabled,
                    onCheckedChange = { enabled ->
                        scope.launch { AppUpdate.setAutoCheck(context, repository, enabled) }
                    }
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (state.lastCheckedAt > 0) "Last checked: ${formatCheckedAt(state.lastCheckedAt)}"
                else "Never checked yet",
                style = sans(12.5f, 600, OverclockedColors.TextMuted)
            )
            Spacer(Modifier.height(12.dp))
            if (state.available && latestTag != null) {
                Text(
                    "Version ${AppUpdate.displayTag(latestTag)}" +
                        (latestVersionCode?.let { " (build $it)" } ?: "") + " is available",
                    style = sans(14f, 800, OverclockedColors.TextPrimary)
                )
                if (notificationsDenied) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Notifications are off, so updates only show here.",
                        style = sans(12.5f, 600, OverclockedColors.TextMuted)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = ::downloadAndInstall,
                    enabled = !downloading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = OverclockedColors.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (downloading) "Downloading…" else "Download update",
                        style = sans(14f, 800, OverclockedColors.TextPrimary)
                    )
                }
                if (downloading) {
                    Spacer(Modifier.height(10.dp))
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
                            "${(progress * 100).toInt()}%",
                            style = sans(12.5f, 600, OverclockedColors.TextMuted)
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = accent,
                            trackColor = OverclockedColors.CardElevated
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "View on GitHub",
                    style = sans(13.5f, 800, accent),
                    modifier = Modifier
                        .clickable { latestTag?.let { AppUpdate.openReleasePage(context, it) } }
                        .padding(top = 4.dp, bottom = 2.dp)
                )
            } else {
                Text(
                    "You're up to date.",
                    style = sans(14f, 800, OverclockedColors.TextPrimary)
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = ::checkNow,
                    enabled = !checking,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = OverclockedColors.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (checking) "Checking…" else "Check for updates",
                        style = sans(14f, 800, OverclockedColors.TextPrimary)
                    )
                }
            }
            errorKind?.let { kind ->
                Spacer(Modifier.height(8.dp))
                Text(
                    when (kind) {
                        is AppUpdate.UpdateErrorKind.RateLimited ->
                            "GitHub's hourly limit is used up — checks resume at " +
                                formatCheckedAt(kind.resetAtMs).substringAfter(", ") +
                                ". Nothing's wrong with your connection."
                        AppUpdate.UpdateErrorKind.Offline ->
                            "Couldn't reach GitHub — check your connection and try again."
                        is AppUpdate.UpdateErrorKind.Http ->
                            "GitHub answered with an error (HTTP ${kind.code}) — try again in a bit."
                        AppUpdate.UpdateErrorKind.Parse ->
                            "GitHub's reply couldn't be read — try again."
                        AppUpdate.UpdateErrorKind.NoApk ->
                            "The latest release has no APK to download yet."
                        AppUpdate.UpdateErrorKind.Truncated ->
                            "The download came down incomplete — tap Download to retry."
                        AppUpdate.UpdateErrorKind.DownloadFailed ->
                            "The download didn't finish — tap Download to retry."
                    },
                    style = sans(12.5f, 600, OverclockedColors.TextMuted)
                )
            }
        }
    }
}

private fun formatCheckedAt(epochMs: Long): String =
    SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(epochMs))
