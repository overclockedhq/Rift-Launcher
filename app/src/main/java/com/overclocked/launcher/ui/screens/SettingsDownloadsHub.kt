package com.overclocked.launcher.ui.screens

import android.content.pm.PackageManager
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.overclocked.launcher.data.DownloadManager
import com.overclocked.launcher.data.DownloadsHub
import com.overclocked.launcher.data.DriverEntry
import com.overclocked.launcher.data.DriversCache
import com.overclocked.launcher.data.EmulatorCatalog
import com.overclocked.launcher.data.EmulatorEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.EmulatorLiveState
import com.overclocked.launcher.data.GitHubBudget
import com.overclocked.launcher.data.GpuChip
import com.overclocked.launcher.data.GpuDetect
import com.overclocked.launcher.data.UpdateAlerts
import com.overclocked.launcher.data.emulatorHasUpdate
import com.overclocked.launcher.data.latestComparableVersion
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.focusOutline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class DownloadsHubTab { EMULATORS, DRIVERS, UPDATES }

internal val SYSTEM_TYPE_FILTERS = listOf("All", "Nintendo", "Sony", "Sega", "Atari", "Arcade", "PC", "Xbox", "Multi-system")

internal fun sortEmulatorsAz(entries: List<EmulatorEntry>): List<EmulatorEntry> =
    entries.sortedBy { it.name.lowercase() }

internal fun emulatorSystemType(entry: EmulatorEntry): String {
    val systems = entry.systems.lowercase()
    return when {
        "multi-system" in systems -> "Multi-system"
        "xbox" in systems -> "Xbox"
        entry.pcOnly || "steam" in systems || "dos" in systems || "pc" in systems && "ps3" !in systems && "ps4" !in systems && "ps5" !in systems -> "PC"
        "atari" in systems || "7800" in systems || "lynx" in systems || "jaguar" in systems -> "Atari"
        "arcade" in systems || "neo geo" in systems -> "Arcade"
        "sega" in systems || "genesis" in systems || "dreamcast" in systems || "saturn" in systems || "master system" in systems -> "Sega"
        "nintendo" in systems || "3ds" in systems || "switch" in systems || "wii" in systems ||
            "n64" in systems || "snes" in systems || "gba" in systems || "gamecube" in systems ||
            "virtual boy" in systems || "pokemon mini" in systems || "pokémon mini" in systems ||
            systems == "nintendo ds" || " ds" in systems -> "Nintendo"
        "mac" in systems -> "PC"
        "ps" in systems || "psp" in systems || "vita" in systems || "playstation" in systems -> "Sony"
        else -> "Multi-system"
    }
}

/** First-frame driver catalog for Paparazzi renders. Null in the real app. */
internal object SettingsDownloadsPreview {
    var drivers: DriversCache? = null
    var ringPreview: SettingsDownloadPreview? = null
    var scrollToEnd: Boolean = false
}

internal fun downloadsPreviewFallback(page: SettingsPage, downloadsTab: String): SettingsDownloadPreview? {
    if (page != SettingsPage.DOWNLOADS) return null
    if (downloadsTab == "drv") {
        val driver = SettingsDownloadsPreview.drivers?.drivers?.firstOrNull()
        return SettingsDownloadPreview(
            name = driver?.name ?: "GPU drivers",
            subtitle = driver?.let { "GPU driver · ${it.maintainer}" } ?: "GPU driver",
            logoRes = null,
            driver = true,
            progress = 0f,
            installed = false,
            downloading = false,
            stepInstall = "Save to driver folder",
        )
    }
    val entry = EmulatorCatalog.entries.firstOrNull() ?: EmulatorCatalog.bundled.firstOrNull() ?: return null
    return SettingsDownloadPreview(
        name = entry.name,
        subtitle = entry.systems,
        logoRes = entry.logoRes,
        emulatorId = entry.id,
        logoUrl = entry.logoUrl,
        driver = false,
        progress = 0f,
        installed = false,
        downloading = false,
        stepInstall = "Install with the system installer",
    )
}

@Composable
internal fun SettingsDownloadsHubPage(
    initialConsole: GameSystem? = null,
    tab: DownloadsHubTab,
    onTabChange: (DownloadsHubTab) -> Unit,
    versionName: String,
    updateUpToDate: Boolean,
    onPreview: (SettingsDownloadPreview?) -> Unit,
    updatesContent: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val m = LocalSettingsMetrics.current
    val accent = LocalAccentColor.current
    val emuStates by DownloadsHub.emulatorStates(context).collectAsState(initial = emptyMap())
    val catalog by DownloadsHub.emulatorCatalog(context).collectAsState(initial = EmulatorCatalog.entries)
    val liveDriversCache by DownloadsHub.drivers(context).collectAsState(initial = SettingsDownloadsPreview.drivers ?: DriversCache(null, null, 0L, false))
    val driversCache = SettingsDownloadsPreview.drivers ?: liveDriversCache
    val gpuFilterKey by DownloadsHub.gpuFilter(context).collectAsState(initial = GpuChip.THIS_DEVICE.key)
    val downloadTasks by DownloadManager.tasks.collectAsState()
    val updateAlertEntries by UpdateAlerts.entries(context).collectAsState(initial = emptyList())
    val githubBudget by GitHubBudget.stateFlow(context).collectAsState(initial = GitHubBudget.BudgetState())
    var detectedGpu by remember { mutableStateOf<com.overclocked.launcher.data.DetectedGpu?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    var typePick by remember { mutableStateOf(0) }
    var installedPkgs by remember { mutableStateOf<Set<String>>(emptySet()) }
    var installedVersions by remember { mutableStateOf<Map<String, com.overclocked.launcher.data.InstalledEmulatorVersion>>(emptyMap()) }
    var driverDetail by remember { mutableStateOf<DriverEntry?>(null) }
    var focusedEmu by remember { mutableStateOf<EmulatorEntry?>(null) }
    var focusedDriver by remember { mutableStateOf<DriverEntry?>(null) }
    val justInstalled = remember { mutableStateMapOf<String, Boolean>() }

    fun refreshInstalled() {
        scope.launch {
            val found = withContext(Dispatchers.IO) {
                catalog.flatMap { listOfNotNull(it.packageName, it.altPackageName) }.mapNotNull { pkg ->
                    runCatching {
                        val info = context.packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                        pkg to com.overclocked.launcher.data.InstalledEmulatorVersion(
                            versionName = info.versionName,
                            versionCode = info.longVersionCode,
                            lastUpdateTime = info.lastUpdateTime,
                        )
                    }.getOrNull()
                }.toMap()
            }
            installedVersions = found
            installedPkgs = found.keys
        }
    }

    LaunchedEffect(Unit) {
        detectedGpu = GpuDetect.detect()
        DownloadsHub.refreshIfStale(context)
        UpdateAlerts.markSeen(context)
        UpdateAlerts.check(context)
    }
    LaunchedEffect(catalog) {
        refreshInstalled()
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshInstalled()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val activeGen: String? = when (gpuFilterKey) {
        GpuChip.ALL.key -> null
        GpuChip.THIS_DEVICE.key -> detectedGpu?.gen
        else -> GpuChip.entries.firstOrNull { it.key == gpuFilterKey }?.gen
    }
    val thisDeviceLabel = when {
        detectedGpu == null -> "This device"
        else -> "This device · ${detectedGpu?.label?.replace(" (TM)", "")}"
    }
    val visibleEmus = catalog.filter { DownloadsHub.emulatorVisibleForGpu(it, activeGen) }
    val consoleFiltered = if (initialConsole == null) visibleEmus else visibleEmus.filter { entry ->
        com.overclocked.launcher.data.DefaultEmulators.catalogForSystem(initialConsole, listOf(entry)).isNotEmpty()
    }
    val typedEmus = consoleFiltered
        .filter { typePick == 0 || emulatorSystemType(it) == SYSTEM_TYPE_FILTERS[typePick] }
        .let(::sortEmulatorsAz)
    val installedCount = visibleEmus.count { entry ->
        (entry.packageName != null && entry.packageName in installedPkgs) ||
            (entry.altPackageName != null && entry.altPackageName in installedPkgs)
    }
    val allDrivers = driversCache.drivers.orEmpty()
    val visibleDrivers = allDrivers.filter { DownloadsHub.driverMatchesGpu(it, activeGen) }
    val lastFetchAt = maxOf(emuStates.values.maxOfOrNull { it.fetchedAt } ?: 0L, driversCache.fetchedAt)
    val statusText = when {
        refreshing -> "Checking GitHub…"
        githubBudget.exhausted() ->
            "GitHub rate limit reached. Versions refresh at ${formatClockTime(githubBudget.resetAtMs)}. Showing cached versions."
        emuStates.isEmpty() && driversCache.drivers == null ->
            if (driversCache.error) "Couldn't reach GitHub or overclockedhq.com. Check the connection, then tap Refresh."
            else "No versions fetched yet."
        else -> "Versions updated ${formatDownloadAgo(lastFetchAt)}" +
            (if (emuStates.values.any { it.error } || driversCache.error) " · some cached" else "") +
            (driversCache.checked?.let { " · site data checked $it" } ?: "")
    }

    fun emuInstalled(entry: EmulatorEntry): Boolean =
        (entry.packageName != null && entry.packageName in installedPkgs) ||
            (entry.altPackageName != null && entry.altPackageName in installedPkgs)

    fun emuVersion(entry: EmulatorEntry): String? =
        listOfNotNull(entry.packageName, entry.altPackageName).firstNotNullOfOrNull { installedVersions[it]?.versionName }

    fun emuHasUpdate(entry: EmulatorEntry): Boolean {
        val state = emuStates[entry.id] ?: return false
        if (!entry.hasDirectDownload || state.error || state.tag.isBlank()) return false
        val installed = listOfNotNull(entry.packageName, entry.altPackageName).firstNotNullOfOrNull { installedVersions[it] } ?: return false
        val alert = updateAlertEntries.filter { it.kind == "emulator" && it.key == "emu:${entry.id}" }.maxByOrNull { it.atMs }
        return emulatorHasUpdate(installed, state, alert?.tag)
    }

    // Same idea as the pre-redesign "Newest updates" group: installed
    // emulators with a newer version sit above the type filter so they
    // are not buried in the full grid. Hidden when nothing needs an update.
    val updatedEmus = sortEmulatorsAz(visibleEmus.filter { emuHasUpdate(it) })

    fun installDownloaded(taskId: String, name: String, location: String) {
        when (DownloadsHub.installApk(context, location)) {
            com.overclocked.launcher.data.AppUpdate.InstallResult.Started -> DownloadManager.dismiss(taskId)
            com.overclocked.launcher.data.AppUpdate.InstallResult.NeedsUnknownSources ->
                Toast.makeText(context, "Allow Rift to install apps (system Settings), then tap $name again", Toast.LENGTH_LONG).show()
            com.overclocked.launcher.data.AppUpdate.InstallResult.Failed ->
                Toast.makeText(context, "Couldn't open the installer for $name", Toast.LENGTH_LONG).show()
        }
    }

    fun onEmulatorTap(entry: EmulatorEntry) {
        focusedEmu = entry
        val task = downloadTasks[DownloadManager.emulatorTaskId(entry.id)]
        if (!entry.hasDirectDownload) {
            com.overclocked.launcher.ui.components.openExternalUrl(context, entry.fallbackUrl)
            return
        }
        when (task?.status) {
            DownloadManager.Status.QUEUED, DownloadManager.Status.DOWNLOADING -> DownloadManager.cancel(task.id)
            DownloadManager.Status.DONE -> task.resultLocation?.let { installDownloaded(task.id, entry.name, it) }
            else -> DownloadManager.enqueueEmulator(context, entry)
        }
    }

    val previewEmu = focusedEmu ?: typedEmus.firstOrNull { downloadTasks[DownloadManager.emulatorTaskId(it.id)]?.isActive == true }
        ?: typedEmus.firstOrNull()
    val previewDriver = focusedDriver ?: visibleDrivers.firstOrNull()
    val previewDriverAsset = previewDriver?.latest?.firstOrNull()?.zips?.firstOrNull()?.name
    var previewDriverSaved by remember { mutableStateOf(false) }
    LaunchedEffect(previewDriverAsset) {
        previewDriverSaved = previewDriverAsset?.let { name ->
            withContext(Dispatchers.IO) { DownloadsHub.isDriverAssetDownloaded(context, name) }
        } == true
    }
    androidx.compose.runtime.SideEffect {
        onPreview(
            SettingsDownloadsPreview.ringPreview ?: when (tab) {
                DownloadsHubTab.DRIVERS -> previewDriver?.let { driver ->
                    val latest = driver.latest.firstOrNull()?.zips?.firstOrNull()
                    val task = latest?.let { downloadTasks[DownloadManager.driverTaskId(it.url)] }
                    val saved = previewDriverSaved
                    SettingsDownloadPreview(
                        name = driver.name,
                        subtitle = "GPU driver · ${driver.maintainer}",
                        logoRes = null,
                        driver = true,
                        progress = task?.progress?.coerceAtLeast(0f) ?: if (saved) 1f else 0f,
                        installed = false,
                        downloading = task?.isActive == true,
                        stepInstall = "Save to driver folder",
                    )
                }
                DownloadsHubTab.EMULATORS -> previewEmu?.let { entry ->
                    val task = downloadTasks[DownloadManager.emulatorTaskId(entry.id)]
                    val installed = emuInstalled(entry)
                    SettingsDownloadPreview(
                        name = entry.name,
                        subtitle = entry.systems + (emuVersion(entry)?.let { " · $it" } ?: ""),
                        logoRes = entry.logoRes,
                        emulatorId = entry.id,
                        logoUrl = entry.logoUrl,
                        driver = false,
                        progress = when {
                            installed -> 1f
                            task?.status == DownloadManager.Status.DOWNLOADING -> task.progress.coerceAtLeast(0f)
                            task?.status == DownloadManager.Status.DONE -> 1f
                            else -> 0f
                        },
                        installed = installed,
                        downloading = task?.isActive == true,
                        stepInstall = "Install with the system installer",
                    )
                }
                DownloadsHubTab.UPDATES -> null
            },
        )
    }

    Column(Modifier.fillMaxSize()) {
        SettingsRedesignHeader(
            title = settingsPageTitle(SettingsPage.DOWNLOADS),
            subtitle = settingsPageSubtitle(SettingsPage.DOWNLOADS),
            trailing = {
                Text(
                    "Rift $versionName · ${if (updateUpToDate) "up to date" else "update available"}",
                    style = settingsBody(17f, 600, SettingsSec),
                )
            },
        )
        val tabLabels = listOf("Emulators", "GPU drivers", "Updates & alerts")
        val tabCounts = listOf(visibleEmus.size.toString(), visibleDrivers.size.toString(), "")
        val selectedTab = when (tab) {
            DownloadsHubTab.EMULATORS -> "Emulators"
            DownloadsHubTab.DRIVERS -> "GPU drivers"
            DownloadsHubTab.UPDATES -> "Updates & alerts"
        }
        val selectedTabIndex = tabLabels.indexOf(selectedTab).coerceAtLeast(0)
        val density = LocalDensity.current
        val tabPad = with(density) { m.px(16f).toPx() }
        val tabGap = with(density) { m.px(6f).toPx() }
        val countGap = with(density) { m.px(8f).toPx() }
        val countStyle = settingsMono(13f, 600, SettingsMuted)
        val measurer = rememberTextMeasurer()
        val tabExtras = tabCounts.map { count ->
            if (count.isEmpty()) 0f else countGap + measurer.measure(count, countStyle, maxLines = 1).size.width.toFloat()
        }
        val (tabUnderlineWidth, tabUnderlineX) = rememberSettingsLabelUnderline(
            labels = tabLabels,
            selectedIndex = selectedTabIndex,
            style = settingsTitle(20f, 600, SettingsText),
            padPx = tabPad,
            gapPx = tabGap,
            extras = tabExtras,
        )
        Box(Modifier.fillMaxWidth().padding(top = m.px(22f))) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(m.px(6f)),
        ) {
            tabLabels.forEachIndexed { index, label ->
                val on = label == selectedTab
                Row(
                    Modifier
                        .focusOutline()
                        .clickable {
                            onTabChange(
                                when (index) {
                                    1 -> DownloadsHubTab.DRIVERS
                                    2 -> DownloadsHubTab.UPDATES
                                    else -> DownloadsHubTab.EMULATORS
                                },
                            )
                        }
                        .padding(start = m.px(16f), end = m.px(16f), top = m.px(10f), bottom = m.px(16f)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, style = settingsTitle(20f, 600, if (on) SettingsText else SettingsMuted))
                    if (tabCounts[index].isNotEmpty()) {
                        Text(tabCounts[index], style = settingsMono(13f, 600, SettingsMuted), modifier = Modifier.padding(start = m.px(8f)))
                    }
                }
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .offset(x = with(density) { tabUnderlineX.toDp() })
                .width(with(density) { tabUnderlineWidth.toDp() })
                .height(m.px(3f))
                .clip(RoundedCornerShape(m.px(3f)))
                .background(accent),
        )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(SettingsLine))

        val hubScroll = rememberScrollState(
            initial = if (SettingsDownloadsPreview.scrollToEnd) Int.MAX_VALUE else 0,
        )
        LaunchedEffect(hubScroll.maxValue, tab) {
            if (SettingsDownloadsPreview.scrollToEnd && hubScroll.maxValue > 0) {
                hubScroll.scrollTo(hubScroll.maxValue)
            }
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(hubScroll)
                .padding(bottom = m.px(30f)),
        ) {
            when (tab) {
                DownloadsHubTab.EMULATORS -> {
                    if (updatedEmus.isNotEmpty()) {
                        Text(
                            "UPDATES AVAILABLE",
                            style = settingsMono(12f, 600, SettingsMuted),
                            modifier = Modifier.padding(top = m.px(18f)),
                        )
                        EmulatorTileGrid(
                            entries = updatedEmus,
                            emuStates = emuStates,
                            downloadTasks = downloadTasks,
                            emuInstalled = ::emuInstalled,
                            emuVersion = ::emuVersion,
                            emuHasUpdate = ::emuHasUpdate,
                            justInstalled = justInstalled,
                            onFocus = { focusedEmu = it },
                            onClick = { onEmulatorTap(it) },
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(top = m.px(18f)),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text("SYSTEM TYPE", style = settingsMono(12f, 600, SettingsMuted))
                            SettingsOpenSegmented(SYSTEM_TYPE_FILTERS, SYSTEM_TYPE_FILTERS[typePick], { label ->
                                typePick = SYSTEM_TYPE_FILTERS.indexOf(label).coerceAtLeast(0)
                            })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(m.px(18f))) {
                            Text("$installedCount installed", style = settingsBody(17f, 600, SettingsSec))
                            RefreshAction(refreshing) {
                                if (!refreshing) scope.launch {
                                    refreshing = true
                                    DownloadsHub.refreshAll(context, force = true)
                                    refreshing = false
                                }
                            }
                        }
                    }
                    if (typedEmus.isEmpty()) {
                        Text("No emulators of this type.", style = settingsBody(18f, 500, SettingsMuted), modifier = Modifier.padding(top = m.px(40f)))
                    } else {
                        EmulatorTileGrid(
                            entries = typedEmus,
                            emuStates = emuStates,
                            downloadTasks = downloadTasks,
                            emuInstalled = ::emuInstalled,
                            emuVersion = ::emuVersion,
                            emuHasUpdate = ::emuHasUpdate,
                            justInstalled = justInstalled,
                            onFocus = { focusedEmu = it },
                            onClick = { onEmulatorTap(it) },
                        )
                    }
                    Text(
                        "Tap an emulator to download its APK straight from its official source. Up to three download at once and extras queue. Tap a downloading item again to cancel it.",
                        style = settingsBody(15f, 500, SettingsMuted),
                        modifier = Modifier.padding(top = m.px(18f)),
                    )
                    if (visibleEmus.size < catalog.size) {
                        Text(
                            "${catalog.size - visibleEmus.size} PC-only emulators hidden by this GPU filter",
                            style = settingsBody(14f, 500, SettingsMuted),
                            modifier = Modifier.padding(top = m.px(8f)),
                        )
                    }
                }
                DownloadsHubTab.DRIVERS -> {
                    Row(
                        Modifier.fillMaxWidth().padding(top = m.px(18f)),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("DEVICE / GPU", style = settingsMono(12f, 600, SettingsMuted))
                            val gpuChips = listOf(GpuChip.THIS_DEVICE) + GpuChip.entries.filter { it != GpuChip.THIS_DEVICE }
                            val gpuLabels = gpuChips.map { chip ->
                                if (chip == GpuChip.THIS_DEVICE) thisDeviceLabel else chip.label
                            }
                            val selectedGpu = GpuChip.entries.firstOrNull { it.key == gpuFilterKey }?.let {
                                if (it == GpuChip.THIS_DEVICE) thisDeviceLabel else it.label
                            } ?: thisDeviceLabel
                            SettingsOpenSegmented(gpuLabels, selectedGpu, { label ->
                                val chip = gpuChips.firstOrNull {
                                    (if (it == GpuChip.THIS_DEVICE) thisDeviceLabel else it.label) == label
                                } ?: GpuChip.THIS_DEVICE
                                scope.launch { DownloadsHub.setGpuFilter(context, chip.key) }
                            }, compact = true)
                        }
                        RefreshAction(refreshing) {
                            if (!refreshing) scope.launch {
                                refreshing = true
                                DownloadsHub.refreshAll(context, force = true)
                                refreshing = false
                            }
                        }
                    }
                    if (driversCache.drivers == null) {
                        Text(
                            if (driversCache.error) "Couldn't load the driver list. Check the connection, then tap Refresh."
                            else "Loading driver list…",
                            style = settingsBody(16f, 500, SettingsMuted),
                            modifier = Modifier.padding(top = m.px(24f)),
                        )
                    } else {
                        visibleDrivers.forEach { driver ->
                            DriverHubRow(
                                driver = driver,
                                downloadTasks = downloadTasks,
                                onFocus = { focusedDriver = driver },
                                onOpen = { driverDetail = driver },
                            )
                        }
                        if (allDrivers.size > visibleDrivers.size) {
                            Text(
                                "${allDrivers.size - visibleDrivers.size} drivers don't list this GPU",
                                style = settingsBody(14f, 500, SettingsMuted),
                                modifier = Modifier.padding(top = m.px(8f)),
                            )
                        }
                        Text(
                            "Tapping a driver shows its versions. Pick the build for your GPU. Rift can't set another app's driver. Import the zip in your emulator's driver manager.",
                            style = settingsBody(14f, 500, SettingsMuted),
                            modifier = Modifier.padding(top = m.px(8f)),
                        )
                        com.overclocked.launcher.ui.components.DriverFolderSettingsBlock()
                    }
                    Text(statusText, style = settingsBody(15f, 500, SettingsMuted), modifier = Modifier.padding(top = m.px(16f)))
                }
                DownloadsHubTab.UPDATES -> updatesContent()
            }
        }
    }

    if (driverDetail != null) {
        DriverVersionsDialog(
            driver = driverDetail!!,
            siteChecked = driversCache.checked,
            liveTags = driversCache.liveTags[driverDetail!!.id].orEmpty(),
            detectedGpu = detectedGpu,
            onClose = { driverDetail = null },
        )
    }
}

@Composable
private fun RefreshAction(refreshing: Boolean, onClick: () -> Unit) {
    val m = LocalSettingsMetrics.current
    val accent = LocalAccentColor.current
    Row(
        Modifier.focusOutline().clickable(onClick = onClick).padding(vertical = m.px(8f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(m.px(8f)),
    ) {
        Icon(Icons.Filled.Refresh, contentDescription = null, tint = accent, modifier = Modifier.size(m.px(18f)))
        Text(if (refreshing) "Checking" else "Refresh", style = settingsBody(17f, 700, accent))
    }
}

@Composable
private fun EmulatorTileGrid(
    entries: List<EmulatorEntry>,
    emuStates: Map<String, EmulatorLiveState>,
    downloadTasks: Map<String, DownloadManager.TaskState>,
    emuInstalled: (EmulatorEntry) -> Boolean,
    emuVersion: (EmulatorEntry) -> String?,
    emuHasUpdate: (EmulatorEntry) -> Boolean,
    justInstalled: Map<String, Boolean>,
    onFocus: (EmulatorEntry) -> Unit,
    onClick: (EmulatorEntry) -> Unit,
) {
    val m = LocalSettingsMetrics.current
    entries.chunked(5).forEach { row ->
        Row(
            Modifier.fillMaxWidth().padding(top = m.px(16f)),
            horizontalArrangement = Arrangement.spacedBy(m.px(16f)),
        ) {
            row.forEach { entry ->
                EmulatorTile(
                    entry = entry,
                    state = emuStates[entry.id],
                    task = downloadTasks[DownloadManager.emulatorTaskId(entry.id)],
                    installed = emuInstalled(entry),
                    installedVersion = emuVersion(entry),
                    updateAvailable = emuHasUpdate(entry),
                    justInstalled = justInstalled[entry.id] == true,
                    modifier = Modifier.weight(1f),
                    onFocus = { onFocus(entry) },
                    onClick = { onClick(entry) },
                )
            }
            repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun EmulatorTile(
    entry: EmulatorEntry,
    state: EmulatorLiveState?,
    task: DownloadManager.TaskState?,
    installed: Boolean,
    installedVersion: String?,
    updateAvailable: Boolean,
    justInstalled: Boolean,
    modifier: Modifier,
    onFocus: () -> Unit,
    onClick: () -> Unit,
) {
    val m = LocalSettingsMetrics.current
    val accent = LocalAccentColor.current
    var focused by remember { mutableStateOf(false) }
    val downloading = task?.status == DownloadManager.Status.DOWNLOADING || task?.status == DownloadManager.Status.QUEUED
    val progress = when {
        task?.status == DownloadManager.Status.DOWNLOADING && task.progress >= 0f -> task.progress
        task?.status == DownloadManager.Status.QUEUED -> 0f
        else -> 0f
    }
    val latest = state?.let { latestComparableVersion(it.tag, it.releaseName) ?: it.tag.takeIf { tag -> tag.isNotBlank() } }
    val status = when {
        task?.status == DownloadManager.Status.FAILED -> "Retry"
        task?.status == DownloadManager.Status.DONE -> "Install"
        downloading -> "Downloading ${(progress * 100).toInt()}%"
        installed && updateAvailable -> "Update" + (latest?.let { " · $it" } ?: "")
        installed -> "Installed" + (installedVersion?.let { " · $it" } ?: "")
        !entry.hasDirectDownload && entry.fallbackUrl.contains("play.google.com") -> "Play Store"
        !entry.hasDirectDownload && entry.fallbackUrl.contains("github.com") -> "GitHub"
        !entry.hasDirectDownload -> "Official site"
        latest != null -> "$latest · Tap to download"
        else -> "Tap to download"
    }
    val statusColor = when {
        installed && !updateAvailable && !downloading -> SettingsOk
        downloading || updateAvailable || task?.status == DownloadManager.Status.DONE -> accent
        task?.status == DownloadManager.Status.FAILED -> SettingsWarn
        else -> SettingsSec
    }
    Column(
        modifier
            .clip(RoundedCornerShape(m.px(22f)))
            .background(if (focused) Color.White.copy(alpha = 0.04f) else Color.Transparent)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocus()
            }
            .focusOutline()
            .clickable(onClick = onClick)
            .padding(horizontal = m.px(6f), vertical = m.px(10f)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(m.px(116f)), contentAlignment = Alignment.Center) {
            if (downloading || justInstalled) {
                SettingsProgressRing(
                    progress = if (justInstalled) 1f else progress,
                    done = justInstalled,
                    modifier = Modifier.fillMaxSize(),
                    stroke = m.px(5f),
                )
            }
            Box(Modifier.size(m.px(100f))) {
                com.overclocked.launcher.ui.components.EmulatorLogoTile(
                    name = entry.name,
                    id = entry.id,
                    logoUrl = entry.logoUrl,
                    logoRes = entry.logoRes,
                    size = m.px(100f),
                    corner = m.px(26f),
                    letter = entry.name.take(2),
                    letterSize = 22.sp,
                    maxDim = 320,
                    modifier = Modifier.scale(if (focused) 1.06f else 1f),
                )
                if (downloading) {
                    Box(
                        Modifier.fillMaxSize().clip(RoundedCornerShape(m.px(26f))).background(Color(0x8C0A090D)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("${(progress * 100).toInt()}%", style = settingsMono(22f, 700, Color.White))
                    }
                }
            }
            if (installed && !downloading) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .size(m.px(34f))
                        .clip(CircleShape)
                        .background(if (updateAvailable) accent else SettingsOk)
                        .border(m.px(3f), Color(0xFF121116), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Check, contentDescription = "Installed", tint = if (updateAvailable) Color.White else Color(0xFF0F1A14), modifier = Modifier.size(m.px(18f)))
                }
            }
        }
        Text(entry.name, style = settingsTitle(18f, 600), textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = m.px(12f)))
        Text(entry.systems, style = settingsBody(14f, 600, SettingsMuted), textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = m.px(4f)))
        Text(status, style = settingsBody(14f, 700, statusColor), textAlign = TextAlign.Center, modifier = Modifier.padding(top = m.px(6f)))
        val warning = entry.warning?.takeIf { it.isNotBlank() }
        val caveat = entry.caveat?.takeIf { it.isNotBlank() }
        if (warning != null) {
            Text(warning, style = settingsBody(12f, 600, SettingsWarn), textAlign = TextAlign.Center, maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = m.px(4f)))
        }
        if (caveat != null) {
            Text(caveat, style = settingsBody(12f, 500, SettingsMuted), textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = m.px(2f)))
        }
    }
}

@Composable
private fun DriverHubRow(
    driver: DriverEntry,
    downloadTasks: Map<String, DownloadManager.TaskState>,
    onFocus: () -> Unit,
    onOpen: () -> Unit,
) {
    val m = LocalSettingsMetrics.current
    val accent = LocalAccentColor.current
    val context = LocalContext.current
    var focused by remember { mutableStateOf(false) }
    val latestZip = driver.latest.firstOrNull()?.zips?.firstOrNull()
    val task = latestZip?.let { downloadTasks[DownloadManager.driverTaskId(it.url)] }
    val saved = latestZip?.let { DownloadsHub.isDriverAssetDownloaded(context, it.name) } == true
    val downloading = task?.isActive == true
    val trailing = when {
        downloading -> "${((task?.progress ?: 0f).coerceAtLeast(0f) * 100).toInt()}%"
        task?.status == DownloadManager.Status.FAILED -> "Retry"
        saved -> "Saved"
        else -> "Download"
    }
    val trailingColor = when {
        saved -> SettingsOk
        downloading -> accent
        else -> accent
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(m.px(12f)))
            .background(if (focused) Color.White.copy(alpha = 0.035f) else Color.Transparent)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocus()
            }
            .focusOutline()
            .clickable(onClick = onOpen)
            .padding(horizontal = m.px(14f), vertical = m.px(18f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(m.px(22f)),
    ) {
        Box(Modifier.size(m.px(78f)), contentAlignment = Alignment.Center) {
            if (downloading) {
                SettingsProgressRing(
                    progress = task?.progress?.coerceAtLeast(0f) ?: 0f,
                    done = false,
                    modifier = Modifier.fillMaxSize(),
                    stroke = m.px(5f),
                )
            }
            Box(
                Modifier
                    .size(m.px(64f))
                    .clip(RoundedCornerShape(m.px(18f)))
                    .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.30f), Color(0xFF222027)))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(SettingsChipIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(m.px(32f)))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(driver.name, style = settingsTitle(21f, 600), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("by ${driver.maintainer}", style = settingsBody(15f, 500, SettingsMuted), modifier = Modifier.padding(top = m.px(4f)))
            Row(Modifier.padding(top = m.px(8f)), horizontalArrangement = Arrangement.spacedBy(m.px(10f))) {
                Text(driver.gens.joinToString(" · ").ifBlank { driver.type }.uppercase(), style = settingsMono(12f, 600, SettingsSec))
                Text(
                    (driver.latest.firstOrNull()?.tag ?: "Latest release").uppercase(),
                    style = settingsMono(12f, 600, SettingsSec),
                )
            }
        }
        Text(trailing, style = settingsBody(17f, 700, trailingColor))
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(SettingsLine))
}
