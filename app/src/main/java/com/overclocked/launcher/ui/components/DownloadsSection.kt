package com.overclocked.launcher.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.AppUpdate
import com.overclocked.launcher.data.DRIVERS_PAGE_URL
import com.overclocked.launcher.data.DetectedGpu
import com.overclocked.launcher.data.DownloadsHub
import com.overclocked.launcher.data.DriverAsset
import com.overclocked.launcher.data.DriverEntry
import com.overclocked.launcher.data.DriversCache
import com.overclocked.launcher.data.EmulatorCatalog
import com.overclocked.launcher.data.EmulatorEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.GpuChip
import com.overclocked.launcher.data.GpuDetect
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.TileBorder
import com.overclocked.launcher.ui.theme.focusOutline
import kotlinx.coroutines.launch

/** Opens a web link (Play Store, official site, GitHub) outside Rift. */
fun openExternalUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No app can open $url", Toast.LENGTH_SHORT).show()
    }
}

internal fun formatDownloadAgo(fetchedAtMs: Long, now: Long = System.currentTimeMillis()): String {
    if (fetchedAtMs <= 0L) return "never"
    val mins = (now - fetchedAtMs) / 60_000
    return when {
        mins < 1 -> "just now"
        mins < 60 -> "$mins min ago"
        mins < 60 * 24 -> "${mins / 60} h ago"
        else -> "${mins / (60 * 24)} d ago"
    }
}

internal fun formatDriverSize(bytes: Long?): String {
    if (bytes == null || bytes <= 0) return ""
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1) String.format(java.util.Locale.US, "%.1f MB", mb)
    else String.format(java.util.Locale.US, "%d KB", (bytes / 1024).coerceAtLeast(1))
}

private fun isInstalled(pm: PackageManager, pkg: String?): Boolean =
    pkg != null && runCatching { pm.getPackageInfo(pkg, 0); true }.getOrDefault(false)

/** Driver ids that any console recommends ("Site recommended" badge). */
private val RECOMMENDED_DRIVER_IDS: Set<String> by lazy {
    GameSystem.entries.flatMap { DownloadsHub.recommendedDrivers(it) }.map { it.driverId }.toSet()
}

/**
 * Settings → Downloads: emulators (direct GitHub APKs, Play Store or
 * official-site links) and curated GPU drivers from overclockedhq.com.
 */
@Composable
fun DownloadsSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = LocalAccentColor.current
    val emuStates by DownloadsHub.emulatorStates(context).collectAsState(initial = emptyMap())
    val driversCache by DownloadsHub.drivers(context)
        .collectAsState(initial = DriversCache(emptyList(), null, 0L, false))
    val gpuFilterKey by DownloadsHub.gpuFilter(context).collectAsState(initial = GpuChip.THIS_DEVICE.key)
    val detectedGpu by produceState<DetectedGpu?>(initialValue = null) { value = GpuDetect.detect() }
    var refreshing by remember { mutableStateOf(false) }
    var downloadingEmuId by remember { mutableStateOf<String?>(null) }
    var emuProgress by remember { mutableStateOf(0f) }
    var driverDetail by remember { mutableStateOf<DriverEntry?>(null) }
    var installPromptFor by remember { mutableStateOf<String?>(null) }
    // Re-read installed packages whenever the section recomposes after a refresh.
    var installedTick by remember { mutableStateOf(0) }
    val installedPkgs = remember(installedTick) {
        val pm = context.packageManager
        EmulatorCatalog.entries.filter { isInstalled(pm, it.packageName) || isInstalled(pm, it.altPackageName) }
            .map { it.id }.toSet()
    }

    LaunchedEffect(Unit) {
        refreshing = true
        DownloadsHub.refreshIfStale(context)
        refreshing = false
    }

    val chip = GpuChip.fromKey(gpuFilterKey)
    val gen: String? = when (chip) {
        GpuChip.ALL -> null
        GpuChip.THIS_DEVICE -> detectedGpu?.gen
        else -> chip.gen
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            "Tap an emulator to download its APK straight from GitHub. The system installer opens when it's done. " +
                "Play Store and official-site rows open in your browser instead. Drivers open a versions list; " +
                "zips save to Downloads/Rift for your emulator to import.",
            style = sans(12f, 600, OverclockedColors.TextMuted),
            modifier = Modifier.padding(bottom = 12.dp)
        )

        // GPU filter chips
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GpuChip.entries.forEach { c ->
                val label = if (c == GpuChip.THIS_DEVICE) {
                    "This device · " + (detectedGpu?.label ?: "detecting…")
                } else c.label
                FilterPill(label = label, selected = c == chip) {
                    scope.launch { DownloadsHub.setGpuFilter(context, c.key) }
                }
            }
        }

        SectionLabel("EMULATORS")
        val visible = EmulatorCatalog.entries.filter { DownloadsHub.emulatorVisibleForGpu(it, gen) }
        val hidden = EmulatorCatalog.entries.size - visible.size
        visible.forEach { entry ->
            val state = emuStates[entry.id]
            val installed = entry.id in installedPkgs
            DownloadRow(
                logoRes = entry.logoRes,
                title = entry.name + if (entry.pcOnly) " · PC only" else "",
                subtitle = listOfNotNull(entry.systems, entry.note).joinToString(" · "),
                trailing = when {
                    downloadingEmuId == entry.id -> "${(emuProgress * 100).toInt()}%"
                    installed -> "✓ Installed"
                    entry.githubRepo != null && state?.apkUrl != null -> "Download ${state.tag.orEmpty()}".trim()
                    entry.githubRepo != null && refreshing -> "Checking GitHub…"
                    entry.isPlayStore -> "Play Store"
                    else -> "Official site"
                },
                progress = if (downloadingEmuId == entry.id) emuProgress else null,
                onClick = {
                    when {
                        downloadingEmuId != null -> Unit
                        entry.githubRepo != null && state?.apkUrl != null ->
                            scope.launch {
                                downloadingEmuId = entry.id
                                emuProgress = 0f
                                val file = DownloadsHub.downloadEmulatorApk(context, entry) { done, total ->
                                    if (total > 0) emuProgress = (done.toFloat() / total).coerceIn(0f, 1f)
                                }
                                downloadingEmuId = null
                                if (file == null) {
                                    Toast.makeText(context, "Download failed. Check the connection and try again", Toast.LENGTH_LONG).show()
                                } else {
                                    when (DownloadsHub.installEmulatorApk(context, file)) {
                                        AppUpdate.InstallResult.NeedsUnknownSources -> installPromptFor = entry.name
                                        AppUpdate.InstallResult.Failed -> Toast.makeText(
                                            context, "Couldn't open the installer for ${entry.name}", Toast.LENGTH_LONG
                                        ).show()
                                        AppUpdate.InstallResult.Started -> installedTick++
                                    }
                                }
                            }
                        else -> openExternalUrl(context, entry.fallbackUrl)
                    }
                }
            )
        }
        if (hidden > 0) {
            Text(
                "$hidden PC-only emulators hidden by this GPU filter",
                style = sans(11.5f, 600, OverclockedColors.TextMuted),
                modifier = Modifier.padding(vertical = 6.dp)
            )
        }

        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.weight(1f)) { SectionLabel("DRIVERS") }
            TextButton(onClick = { openExternalUrl(context, DRIVERS_PAGE_URL) }) {
                Text("overclockedhq.com/drivers", color = accent)
            }
            TextButton(enabled = !refreshing, onClick = {
                scope.launch {
                    refreshing = true
                    DownloadsHub.refreshAll(context, force = true)
                    installedTick++
                    refreshing = false
                }
            }) { Text(if (refreshing) "Refreshing…" else "Refresh", color = accent) }
        }
        val status = buildString {
            if (driversCache.fromGitHub) append("From GitHub (site unreachable)")
            else driversCache.checked?.let { append("Site data checked $it") }
            if (driversCache.fetchedAt > 0) append(" · Versions updated ${formatDownloadAgo(driversCache.fetchedAt)}")
        }
        if (status.isNotEmpty()) {
            Text(status, style = sans(11.5f, 600, OverclockedColors.TextMuted), modifier = Modifier.padding(bottom = 6.dp))
        }
        Text(
            "Driver zips download to Downloads/Rift. Import the zip in your emulator (Settings → GPU driver manager). " +
                "Rift never rehosts driver files.",
            style = sans(11.5f, 600, OverclockedColors.TextMuted),
            modifier = Modifier.padding(bottom = 8.dp)
        )
        when {
            driversCache.drivers.isEmpty() && refreshing ->
                Text("Loading driver list…", style = sans(13f, 700, OverclockedColors.TextMuted))
            driversCache.drivers.isEmpty() && driversCache.error ->
                Text(
                    "Couldn't reach GitHub or overclockedhq.com. Check the connection, then tap Refresh.",
                    style = sans(13f, 700, OverclockedColors.Bad)
                )
            driversCache.drivers.isEmpty() ->
                Text(
                    "Couldn't load the driver list. Check the connection, then tap Refresh.",
                    style = sans(13f, 700, OverclockedColors.TextMuted)
                )
            else -> {
                val shown = driversCache.drivers.filter { DownloadsHub.driverMatchesGpu(it, gen) }
                val skipped = driversCache.drivers.size - shown.size
                shown.forEach { driver ->
                    val newest = driver.versions.firstOrNull()
                    DownloadRow(
                        logoRes = null,
                        title = driver.name + if (driver.id in RECOMMENDED_DRIVER_IDS) " · Site recommended" else "",
                        subtitle = listOfNotNull(driver.maintainer, driver.type, newest?.name).joinToString(" · "),
                        trailing = "${driver.versions.size} versions",
                        progress = null,
                        onClick = { driverDetail = driver }
                    )
                }
                if (skipped > 0) {
                    Text(
                        "$skipped drivers don't list this GPU",
                        style = sans(11.5f, 600, OverclockedColors.TextMuted),
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
            }
        }
        if (driversCache.error && driversCache.drivers.isNotEmpty()) {
            Text(
                "Couldn't refresh the driver list. Showing the cached copy.",
                style = sans(11.5f, 600, OverclockedColors.Warn),
                modifier = Modifier.padding(vertical = 6.dp)
            )
        }
    }

    driverDetail?.let { driver ->
        DriverVersionsDialog(driver = driver, gpuGen = gen, onDismiss = { driverDetail = null })
    }

    installPromptFor?.let { name ->
        AlertDialog(
            onDismissRequest = { installPromptFor = null },
            containerColor = OverclockedColors.CardElevated,
            title = { Text("Allow installs", color = OverclockedColors.TextPrimary) },
            text = {
                Text(
                    "Allow Rift to install apps (system Settings), then tap $name again.",
                    color = OverclockedColors.TextMuted
                )
            },
            confirmButton = { TextButton(onClick = { installPromptFor = null }) { Text("OK", color = accent) } }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = sans(11f, 800, OverclockedColors.TextMuted),
        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
    )
}

@Composable
private fun FilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val accent = LocalAccentColor.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) accent else Color(0x14FFFFFF))
            .border(1.dp, if (selected) accent else Color(0x22FFFFFF), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .focusOutline()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(label, style = sans(12.5f, 800, if (selected) Color.White else OverclockedColors.TextPrimary))
    }
}

@Composable
private fun DownloadRow(
    logoRes: Int?,
    title: String,
    subtitle: String,
    trailing: String,
    progress: Float?,
    onClick: () -> Unit,
) {
    val accent = LocalAccentColor.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(GlassFill)
            .border(TileBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .focusOutline()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (logoRes != null) {
                Image(
                    painter = painterResource(logoRes),
                    contentDescription = null,
                    modifier = Modifier.size(36.dp).clip(RoundedCornerShape(9.dp))
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = sans(14.5f, 800, OverclockedColors.TextPrimary))
                if (subtitle.isNotBlank()) Text(subtitle, style = sans(11.5f, 600, OverclockedColors.TextMuted))
            }
            Text(
                trailing,
                style = OverclockedTypography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = if (trailing.startsWith("✓")) OverclockedColors.Ok else accent,
                modifier = Modifier.padding(start = 12.dp)
            )
        }
        if (progress != null) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                color = accent,
                trackColor = Color(0x22FFFFFF),
                modifier = Modifier.fillMaxWidth().height(3.dp)
            )
        }
    }
}

/** Versions of one driver; each zip downloads to Downloads/Rift. */
@Composable
private fun DriverVersionsDialog(driver: DriverEntry, gpuGen: String?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = LocalAccentColor.current
    var downloadingAsset by remember { mutableStateOf<String?>(null) }
    var assetProgress by remember { mutableStateOf(0f) }
    val done = remember { mutableStateMapOf<String, Boolean>() }
    val recommended = remember(driver, gpuGen) { DownloadsHub.resolveRecommendedAsset(driver, gpuGen) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OverclockedColors.CardElevated,
        title = { Text(driver.name, color = OverclockedColors.TextPrimary) },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                Text(
                    "Tapping a driver shows its versions. Pick the build for your GPU. Rift can't set another app's driver; " +
                        "import the zip in your emulator's driver manager.",
                    style = sans(11.5f, 600, OverclockedColors.TextMuted)
                )
                driver.notes?.takeIf { it.isNotBlank() }?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it.replace(" — ", ". ").replace("—", ", "), style = sans(11.5f, 600, OverclockedColors.TextMuted))
                }
                if (driver.versions.isEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("No versions fetched yet.", style = sans(13f, 700, OverclockedColors.TextMuted))
                }
                driver.versions.forEach { release ->
                    Spacer(Modifier.height(12.dp))
                    Text(
                        release.name.ifBlank { release.tag } + (release.date?.let { " · $it" } ?: ""),
                        style = sans(13.5f, 800, OverclockedColors.TextPrimary)
                    )
                    release.zips.forEach { asset ->
                        val isPick = recommended?.second?.url == asset.url
                        val already = done[asset.name] ?: remember(asset.name) {
                            DownloadsHub.isDriverAssetDownloaded(context, asset.name)
                        }
                        ZipRow(
                            asset = asset,
                            isPick = isPick,
                            label = when {
                                downloadingAsset == asset.name -> "${(assetProgress * 100).toInt()}%"
                                already -> "Saved"
                                else -> "Download"
                            },
                            onClick = {
                                if (downloadingAsset != null) return@ZipRow
                                scope.launch {
                                    downloadingAsset = asset.name
                                    assetProgress = 0f
                                    val ok = DownloadsHub.downloadDriverAsset(context, asset) { d, t ->
                                        if (t > 0) assetProgress = (d.toFloat() / t).coerceIn(0f, 1f)
                                    }
                                    downloadingAsset = null
                                    if (ok) {
                                        done[asset.name] = true
                                        Toast.makeText(
                                            context,
                                            "Saved ${asset.name} to Downloads/Rift. Import it in your emulator's driver manager",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    } else {
                                        Toast.makeText(context, "Download failed. Check the connection and try again", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = accent) } },
        dismissButton = driver.url?.let { url ->
            { TextButton(onClick = { openExternalUrl(context, url) }) { Text("Open", color = OverclockedColors.TextMuted) } }
        }
    )
}

@Composable
private fun ZipRow(asset: DriverAsset, isPick: Boolean, label: String, onClick: () -> Unit) {
    val accent = LocalAccentColor.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x10FFFFFF))
            .clickable(onClick = onClick)
            .focusOutline()
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(asset.name, style = sans(12.5f, 700, OverclockedColors.TextPrimary))
            val meta = listOfNotNull(
                formatDriverSize(asset.size).ifBlank { null },
                if (isPick) "Recommended for this GPU" else null
            ).joinToString(" · ")
            if (meta.isNotEmpty()) Text(meta, style = sans(11f, 600, if (isPick) accent else OverclockedColors.TextMuted))
        }
        Text(label, style = sans(12.5f, 800, accent), modifier = Modifier.padding(start = 10.dp))
    }
}
