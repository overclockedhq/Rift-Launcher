package com.overclocked.launcher.ui.components

import android.content.Context
import android.os.PowerManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.overclocked.launcher.ui.theme.clickable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.CcIcons
import com.overclocked.launcher.controlcenter.CcStats
import com.overclocked.launcher.controlcenter.LiveStats
import com.overclocked.launcher.controlcenter.ThermalLevel
import com.overclocked.launcher.controlcenter.ThermalsTracker
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.controlcenter.thermalLevel
import com.overclocked.launcher.data.AppUpdate
import com.overclocked.launcher.data.BatterySample
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.HomeWidget
import com.overclocked.launcher.data.HomeWidgetType
import com.overclocked.launcher.data.InstalledApp
import com.overclocked.launcher.data.NEXT_UNLOCK_MILESTONES_TARGET
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.data.pointsRiftSource
import com.overclocked.launcher.data.RecentCaptures
import com.overclocked.launcher.data.RetroAchievements
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.readableOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Home refresh (Dec 19, 2026): A on a data widget opens this
 * wide (64%W) right-side detail panel — two independently
 * scrolling columns of key-value rows from real data, the
 * Shelf Shift v2 two-column pattern. Launch/action widgets
 * (games, heroes, pins, toggles, drive modes) keep their
 * existing A behavior; only the types in [homeWidgetHasDetail]
 * route here. "Open full view" runs the widget's existing tap
 * target; Y opens the widget options sheet.
 */

data class HomeDetailRow(
    val key: String,
    val value: String,
    val accentValue: Boolean = false
)

data class HomeDetailModel(
    val kicker: String,
    val title: String,
    val sub: String?,
    val icon: ImageVector,
    val leftTitle: String,
    val rightTitle: String,
    val leftRows: List<HomeDetailRow>,
    val rightRows: List<HomeDetailRow>,
    val primaryLabel: String = "Open full view"
)

/** Widget types whose A opens the detail panel instead of the tap. */
fun homeWidgetHasDetail(type: HomeWidgetType): Boolean = when (type) {
    HomeWidgetType.PLAYTIME,
    HomeWidgetType.THERMALS,
    HomeWidgetType.ACHIEVEMENT_POINTS,
    HomeWidgetType.RA_NEXT_UNLOCK,
    HomeWidgetType.STORAGE,
    HomeWidgetType.BATTERY_FORECAST,
    HomeWidgetType.TODAY_SESSION,
    HomeWidgetType.UPDATES,
    HomeWidgetType.RECENT_CAPTURES,
    HomeWidgetType.UP_NEXT,
    HomeWidgetType.FREE_THIS_WEEK,
    HomeWidgetType.STAT -> true
    else -> false
}

@Composable
fun HomeWidgetDetailSheet(
    widget: HomeWidget,
    games: List<GameEntry>,
    apps: List<InstalledApp>,
    playtime: Map<String, PlaytimeEntry>,
    batterySamples: List<BatterySample>,
    updateState: AppUpdate.UpdateState,
    // Home refresh (Dec 19, 2026): the shared milestone
    // evaluation for the Next unlock detail's milestones
    // source.
    milestoneStates: List<com.overclocked.launcher.data.Milestones.State> = emptyList(),
    onOpenFullView: () -> Unit,
    onWidgetOptions: () -> Unit,
    onDismiss: () -> Unit,
    gameArtwork: Map<String, String> = emptyMap(),
    gameHeroArtwork: Map<String, String> = emptyMap(),
    wallpaperPath: String? = null,
    gameSessions: List<com.overclocked.launcher.data.FinishedPlaySession> = emptyList(),
    onOpenGamesLibrary: (LibraryNav) -> Unit = { onOpenFullView() },
    previewSettled: Boolean = false,
    previewFocus: String? = null,
) {
    val wideGames = widget.type == HomeWidgetType.STAT && widget.target == "games"
    if (wideGames) {
        AllGamesWidgetDetail(
            widget = widget,
            games = games,
            playtime = playtime,
            gameArtwork = gameArtwork,
            gameHeroArtwork = gameHeroArtwork,
            wallpaperPath = wallpaperPath,
            onOpenFullView = onOpenGamesLibrary,
            onWidgetOptions = onWidgetOptions,
            onDismiss = onDismiss,
            previewSettled = previewSettled,
            previewFocus = previewFocus,
        )
        return
    }
    if (widget.type == HomeWidgetType.THERMALS) {
        ThermalsWidgetDetail(
            widget = widget,
            wallpaperPath = wallpaperPath,
            onOpenFullView = onOpenFullView,
            onWidgetOptions = onWidgetOptions,
            onDismiss = onDismiss,
            previewSettled = previewSettled,
            previewFocus = previewFocus,
        )
        return
    }
    if (widget.type == HomeWidgetType.BATTERY_FORECAST) {
        BatteryWidgetDetail(
            widget = widget,
            samples = batterySamples,
            sessions = gameSessions,
            wallpaperPath = wallpaperPath,
            onOpenFullView = onOpenFullView,
            onWidgetOptions = onWidgetOptions,
            onDismiss = onDismiss,
            previewSettled = previewSettled,
            previewFocus = previewFocus,
        )
        return
    }
    // Keyed by widget id: the model builder remembers per-type
    // state, so switching widgets must restart its slot group.
    val model = androidx.compose.runtime.key(widget.id) {
        rememberHomeDetailModel(widget, games, apps, playtime, batterySamples, updateState, milestoneStates)
    }
    val primaryFocus = remember { FocusRequester() }
    val leftFirst = remember { FocusRequester() }
    val rightFirst = remember { FocusRequester() }
    var focusedColumn by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        delay(50)
        runCatching { primaryFocus.requestFocus() }
    }
    HomeRightPanel(
        onDismiss = onDismiss,
        widthFraction = 0.64f,
        minWidth = 520.dp,
        maxWidth = 900.dp,
        scrollBody = false,
        footerHints = listOf(
            ControllerHint("A", "Select", MenuSheetColors.Green),
            ControllerHint("X", "Widget options", Color(0xFF5AA0E8)),
            ControllerHint("B", "Back", OverclockedColors.Bad),
            ControllerHint("Stick / D-pad", "Navigate", null)
        ),
        header = {
            HomePanelHeader(
                kicker = model.kicker,
                title = model.title,
                sub = model.sub,
                thumb = {
                    Icon(
                        model.icon,
                        contentDescription = null,
                        tint = LocalAccentColor.current.readableOn(),
                        modifier = Modifier.size(26.dp)
                    )
                }
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (e.key) {
                        // Fix round (Note 12): X is the item
                        // options key everywhere on Home,
                        // including inside this detail panel.
                        Key.ButtonX -> {
                            onWidgetOptions()
                            true
                        }
                        Key.DirectionLeft -> {
                            if (focusedColumn == 1) {
                                runCatching { leftFirst.requestFocus() }
                                true
                            } else false
                        }
                        Key.DirectionRight -> {
                            if (focusedColumn == 0) {
                                runCatching { rightFirst.requestFocus() }
                                true
                            } else false
                        }
                        else -> false
                    }
                }
        ) {
            // Actions: the widget's existing tap target, plus
            // the X options route.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeSheetRow(
                    icon = CcIcons.ChevRight,
                    label = model.primaryLabel,
                    primary = true,
                    firstFocus = primaryFocus,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenFullView
                )
                HomeSheetRow(
                    icon = CcIcons.Pencil,
                    label = "Widget options",
                    badge = "X",
                    modifier = Modifier.weight(1f),
                    onClick = onWidgetOptions
                )
            }
            Spacer(Modifier.height(16.dp))
            // Two independently scrolling columns; D-pad L/R
            // switches columns, U/D scrolls the focused one by
            // focus reveal.
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                DetailColumn(
                    title = model.leftTitle,
                    rows = model.leftRows,
                    firstFocus = leftFirst,
                    onColumnFocused = { focusedColumn = 0 },
                    modifier = Modifier.weight(1f)
                )
                Box(
                    Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(Color.White.copy(alpha = 0.09f))
                )
                DetailColumn(
                    title = model.rightTitle,
                    rows = model.rightRows,
                    firstFocus = rightFirst,
                    onColumnFocused = { focusedColumn = 1 },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun DetailColumn(
    title: String,
    rows: List<HomeDetailRow>,
    firstFocus: FocusRequester,
    onColumnFocused: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scroll = rememberScrollState()
    Column(
        modifier = modifier
            .fillMaxHeight()
            .onFocusChanged { if (it.hasFocus) onColumnFocused() }
    ) {
        HomeSectionLabel(title)
        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (rows.isEmpty()) {
                Text(
                    "Nothing to show yet.",
                    style = sans(12.5f, 600, MenuSheetColors.Muted)
                )
            }
            rows.forEachIndexed { index, row ->
                DetailRowView(
                    row = row,
                    firstFocus = if (index == 0) firstFocus else null
                )
            }
        }
    }
}

@Composable
private fun DetailRowView(row: HomeDetailRow, firstFocus: FocusRequester? = null) {
    val accent = LocalAccentColor.current
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .background(
                if (focused) accent.copy(alpha = 0.10f)
                else Color.White.copy(alpha = 0.035f),
                RoundedCornerShape(10.dp)
            )
            .border(
                1.dp,
                if (focused) accent else Color.White.copy(alpha = 0.07f),
                RoundedCornerShape(10.dp)
            )
            .clip(RoundedCornerShape(10.dp))
            .then(
                if (firstFocus != null) Modifier.focusRequester(firstFocus)
                else Modifier
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable { }
            .focusOutline()
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            row.key,
            style = sans(12.5f, 700, MenuSheetColors.Muted),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            row.value,
            style = sans(13f, 800, if (row.accentValue) accent else MenuSheetColors.Text),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Build the detail model for [widget] from live data. */
@Composable
private fun rememberHomeDetailModel(
    widget: HomeWidget,
    games: List<GameEntry>,
    apps: List<InstalledApp>,
    playtime: Map<String, PlaytimeEntry>,
    batterySamples: List<BatterySample>,
    updateState: AppUpdate.UpdateState,
    milestoneStates: List<com.overclocked.launcher.data.Milestones.State> = emptyList()
): HomeDetailModel {
    val context = LocalContext.current
    val todayEpochDay = System.currentTimeMillis() / 86_400_000L
    fun gameLabel(key: String): String = when {
        key.startsWith("game:") ->
            games.firstOrNull { "game:${it.id}" == key }?.title ?: key.removePrefix("game:")
        key.startsWith("app:") ->
            apps.firstOrNull { "app:${it.packageName}" == key }?.label ?: key.removePrefix("app:")
        else -> key
    }
    return when (widget.type) {
        HomeWidgetType.PLAYTIME -> {
            val todayMinutes = playtime.values.filter { it.dayEpochDay == todayEpochDay }
                .sumOf { it.dayMinutes }
            val weekDays = (0..6).count { offset ->
                val day = todayEpochDay - offset
                playtime.values.any { day in it.playedDays || (it.dayEpochDay == day && it.dayMinutes > 0) }
            }
            val total = playtime.values.sumOf { it.totalMinutes }
            val top = playtime.entries.filter { it.value.totalMinutes > 0 }
                .sortedByDescending { it.value.totalMinutes }.take(10)
            HomeDetailModel(
                kicker = "Widget detail",
                title = "Most Played",
                sub = "Widget · Wide · Page ${widget.page + 1}",
                icon = CcIcons.Clock,
                leftTitle = "This week",
                rightTitle = "By game",
                leftRows = listOf(
                    HomeDetailRow("Played today", formatPlaytime(todayMinutes), accentValue = todayMinutes > 0),
                    HomeDetailRow("Days played", "$weekDays of 7"),
                    HomeDetailRow("All time", formatPlaytime(total)),
                    HomeDetailRow("Games played", "${playtime.values.count { it.totalMinutes > 0 }}")
                ),
                rightRows = top.map { (key, entry) ->
                    HomeDetailRow(gameLabel(key), formatPlaytime(entry.totalMinutes))
                }
            )
        }
        HomeWidgetType.TODAY_SESSION -> {
            val goal = widget.target.toIntOrNull()?.takeIf { it > 0 } ?: 150
            val minutes = playtime.values.filter { it.dayEpochDay == todayEpochDay }
                .sumOf { it.dayMinutes }
            val gamesToday = playtime.values.count {
                todayEpochDay in it.playedDays || it.dayEpochDay == todayEpochDay
            }
            val longest = playtime.values.filter { it.dayEpochDay == todayEpochDay }
                .maxOfOrNull { it.dayLongestMinutes } ?: 0
            val weekRows = (6 downTo 0).map { offset ->
                val day = todayEpochDay - offset
                val played = playtime.values.any {
                    day in it.playedDays || (it.dayEpochDay == day && it.dayMinutes > 0)
                }
                val label = java.time.LocalDate.ofEpochDay(day).dayOfWeek.name
                    .lowercase().replaceFirstChar { it.uppercase() }
                HomeDetailRow(
                    if (offset == 0) "$label (today)" else label,
                    if (played) "Played" else "—",
                    accentValue = played
                )
            }
            HomeDetailModel(
                kicker = "Widget detail",
                title = "Today",
                sub = "Widget · Square · Page ${widget.page + 1}",
                icon = CcIcons.Clock,
                leftTitle = "Today",
                rightTitle = "This week",
                leftRows = listOf(
                    HomeDetailRow("Played", formatPlaytime(minutes), accentValue = true),
                    HomeDetailRow("Daily goal", formatPlaytime(goal)),
                    HomeDetailRow(
                        "Goal progress",
                        "${(minutes.toFloat() / goal.toFloat() * 100).roundToInt()}%"
                    ),
                    HomeDetailRow("Games today", "$gamesToday"),
                    HomeDetailRow("Longest session", if (longest > 0) formatPlaytime(longest) else "—")
                ),
                rightRows = weekRows
            )
        }
        HomeWidgetType.THERMALS -> {
            var stats by remember { mutableStateOf(CcStats()) }
            var batteryTemp by remember { mutableStateOf<Int?>(null) }
            var thermalStatus by remember { mutableStateOf(0) }
            var peak by remember { mutableStateOf(ThermalsTracker.peakCpuTemp) }
            LaunchedEffect(Unit) {
                val live = LiveStats(context.applicationContext)
                while (true) {
                    val sampled = withContext(Dispatchers.IO) {
                        runCatching { live.sample() }.getOrNull()
                    }
                    if (sampled != null) {
                        stats = sampled
                        ThermalsTracker.record(sampled.cpuTemp)
                        peak = ThermalsTracker.peakCpuTemp
                    }
                    batteryTemp = readBatteryTempC(context)
                    thermalStatus = runCatching {
                        (context.getSystemService(Context.POWER_SERVICE) as PowerManager)
                            .currentThermalStatus
                    }.getOrDefault(0)
                    delay(2000)
                }
            }
            val fahrenheit = widget.target == "F"
            fun tempText(c: Int?): String = c?.let {
                if (fahrenheit) "${it * 9 / 5 + 32}°F" else "$it°C"
            } ?: "—"
            val statusLabel = when (thermalLevel(thermalStatus, stats.cpuTemp)) {
                ThermalLevel.OK -> "No throttling"
                ThermalLevel.WARM -> "Warm"
                ThermalLevel.THROTTLING -> "Throttling"
            }
            HomeDetailModel(
                kicker = "Widget detail",
                title = "Thermals",
                sub = "Widget · Wide · Page ${widget.page + 1}",
                icon = CcIcons.Thermometer,
                leftTitle = "Right now",
                rightTitle = "This session",
                leftRows = listOf(
                    HomeDetailRow("CPU", tempText(stats.cpuTemp), accentValue = true),
                    HomeDetailRow("GPU", tempText(stats.gpuTemp)),
                    HomeDetailRow("Battery", tempText(batteryTemp)),
                    HomeDetailRow("Status", statusLabel),
                    HomeDetailRow("CPU load", stats.cpuLoad?.let { "$it%" } ?: "—"),
                    HomeDetailRow("GPU load", stats.gpuLoad?.let { "$it%" } ?: "—")
                ),
                rightRows = listOf(
                    HomeDetailRow("Peak CPU", tempText(peak), accentValue = true),
                    HomeDetailRow("Unit", if (fahrenheit) "°F" else "°C"),
                    HomeDetailRow("RAM used", "%.1f / %.1f GB".format(stats.ramUsedGb, stats.ramTotalGb)),
                    HomeDetailRow("Refresh rate", "${stats.displayRefreshHz} Hz")
                )
            )
        }
        HomeWidgetType.RA_NEXT_UNLOCK -> {
            // Home refresh (Dec 19, 2026): the milestones
            // source gets a milestone detail; the achievements
            // source shares the RA model below.
            if (widget.target == NEXT_UNLOCK_MILESTONES_TARGET) {
                val next = com.overclocked.launcher.data.Milestones
                    .nextMilestones(milestoneStates, 5)
                val earned = milestoneStates.count { it.unlocked }
                HomeDetailModel(
                    kicker = "Widget detail",
                    title = "Next unlock",
                    sub = "Rift milestones · Page ${widget.page + 1}",
                    icon = CcIcons.Flag,
                    leftTitle = "Next milestones",
                    rightTitle = "Milestone progress",
                    leftRows = when {
                        milestoneStates.isEmpty() -> listOf(
                            HomeDetailRow("Milestones", "Start with your first session")
                        )
                        next.isEmpty() -> listOf(
                            HomeDetailRow("Milestones", "Every milestone earned")
                        )
                        else -> next.map { state ->
                            HomeDetailRow(
                                "${state.def.title} · ${state.progressText}",
                                "${state.def.points} pts"
                            )
                        }
                    },
                    rightRows = listOf(
                        HomeDetailRow(
                            "Milestone points",
                            "%,d pts".format(
                                java.util.Locale.US,
                                com.overclocked.launcher.data.Milestones.totalPoints(milestoneStates)
                            ),
                            accentValue = true
                        ),
                        HomeDetailRow("Earned", "$earned of ${milestoneStates.size}"),
                        HomeDetailRow(
                            "Catalogue",
                            "${com.overclocked.launcher.data.Milestones.percentOf(milestoneStates)}%"
                        ),
                        HomeDetailRow(
                            "Closest",
                            next.firstOrNull()?.let {
                                "${it.def.title} · ${it.progressText}"
                            } ?: "—"
                        )
                    )
                )
            } else {
                raDetailModel(widget, games, playtime)
            }
        }
        HomeWidgetType.ACHIEVEMENT_POINTS -> {
            // Phase 6: the Rift-points source gets a Rift
            // detail (weekly + lifetime split across both
            // Rift sources); achievements keep the RA model.
            if (pointsRiftSource(widget.target)) {
                riftPointsDetailModel(widget, milestoneStates)
            } else {
                raDetailModel(widget, games, playtime)
            }
        }
        HomeWidgetType.STORAGE, HomeWidgetType.STAT -> {
            if (widget.type == HomeWidgetType.STAT && widget.target == "games") {
                val played = games.count { (playtime["game:${it.id}"]?.totalMinutes ?: 0) > 0 }
                val bySystem = games.groupingBy { it.system.label }.eachCount()
                    .entries.sortedByDescending { it.value }
                HomeDetailModel(
                    kicker = "Widget detail",
                    title = "All games",
                    sub = "Library · Page ${widget.page + 1}",
                    icon = CcIcons.GridIcon,
                    leftTitle = "Library",
                    rightTitle = "By system",
                    leftRows = listOf(
                        HomeDetailRow("Games", "${games.size}", accentValue = true),
                        HomeDetailRow("Systems", "${bySystem.size}"),
                        HomeDetailRow("Played", "$played"),
                        HomeDetailRow("Unplayed", "${games.size - played}")
                    ),
                    rightRows = bySystem.map { (label, count) ->
                        HomeDetailRow(label, "$count")
                    }
                )
            } else {
                var volumes by remember { mutableStateOf(storageVolumes(context)) }
                LaunchedEffect(Unit) {
                    while (true) {
                        delay(30_000)
                        volumes = storageVolumes(context)
                    }
                }
                val bySystem = games.groupingBy { it.system.label }.eachCount()
                    .entries.sortedByDescending { it.value }.take(10)
                HomeDetailModel(
                    kicker = "Widget detail",
                    title = "Storage",
                    sub = "Widget · Page ${widget.page + 1}",
                    icon = CcIcons.Disk,
                    leftTitle = "Volumes",
                    rightTitle = "By system",
                    leftRows = volumes.flatMap { volume ->
                        val label = when {
                            volume.removable -> "SD card"
                            volume.primary -> "Internal"
                            else -> volume.label
                        }
                        listOf(
                            HomeDetailRow(label, "${formatGb(volume.free)} free", accentValue = true),
                            HomeDetailRow(
                                "$label used",
                                if (volume.total > 0) {
                                    "${(volume.used.toFloat() / volume.total.toFloat() * 100).roundToInt()}%"
                                } else "—"
                            )
                        )
                    }.ifEmpty { listOf(HomeDetailRow("Volumes", "None found")) },
                    rightRows = bySystem.map { (label, count) ->
                        HomeDetailRow(label, "$count games")
                    }.ifEmpty { listOf(HomeDetailRow("Games", "None yet")) }
                )
            }
        }
        HomeWidgetType.BATTERY_FORECAST -> batteryDetailModel(widget, batterySamples)
        HomeWidgetType.UPDATES -> {
            val emuStates by com.overclocked.launcher.data.DownloadsHub
                .emulatorStates(context).collectAsState(initial = emptyMap())
            var emuUpdates by remember { mutableStateOf<List<EmulatorUpdate>>(emptyList()) }
            LaunchedEffect(emuStates) {
                emuUpdates = withContext(Dispatchers.IO) { emulatorUpdates(context, emuStates) }
            }
            HomeDetailModel(
                kicker = "Widget detail",
                title = "Updates",
                sub = "Widget · Square · Page ${widget.page + 1}",
                icon = CcIcons.Refresh,
                leftTitle = "Rift",
                rightTitle = "Emulators",
                leftRows = listOf(
                    HomeDetailRow(
                        "Status",
                        if (updateState.available) {
                            "${updateState.latestTag?.let { AppUpdate.displayTag(it) } ?: "New build"} ready"
                        } else "Up to date",
                        accentValue = updateState.available
                    ),
                    HomeDetailRow(
                        "Last checked",
                        if (updateState.lastCheckedAt > 0) {
                            checkedAgoLabel(updateState.lastCheckedAt)
                        } else "Never"
                    )
                ),
                rightRows = if (emuUpdates.isNotEmpty()) {
                    emuUpdates.map { update ->
                        HomeDetailRow(update.name, "${AppUpdate.displayTag(update.tag)} available", accentValue = true)
                    }
                } else {
                    listOf(
                        HomeDetailRow(
                            "Emulators",
                            if (emuStates.isEmpty()) "Open Downloads to check" else "Up to date"
                        )
                    )
                }
            )
        }
        HomeWidgetType.RECENT_CAPTURES -> {
            var captures by remember { mutableStateOf<List<RecentCaptures.Capture>>(emptyList()) }
            var weekCount by remember { mutableIntStateOf(0) }
            var granted by remember {
                mutableStateOf(com.overclocked.launcher.data.Permissions.hasMediaAccess(context))
            }
            LaunchedEffect(Unit) {
                granted = com.overclocked.launcher.data.Permissions.hasMediaAccess(context)
                captures = withContext(Dispatchers.IO) { RecentCaptures.latest(context, 10) }
                weekCount = withContext(Dispatchers.IO) { RecentCaptures.countThisWeek(context) }
            }
            val dateFormat = remember {
                java.text.SimpleDateFormat("EEE, MMM d · h:mm a", java.util.Locale.US)
            }
            HomeDetailModel(
                kicker = "Widget detail",
                title = "Recent captures",
                sub = "Widget · Wide · Page ${widget.page + 1}",
                icon = CcIcons.Cam,
                leftTitle = "This week",
                rightTitle = "Latest",
                leftRows = if (!granted) {
                    listOf(HomeDetailRow("Photo access", "Not granted"))
                } else {
                    listOf(
                        HomeDetailRow("Captures this week", "$weekCount", accentValue = true),
                        HomeDetailRow("Screenshots", "${captures.count { !it.isVideo }}"),
                        HomeDetailRow("Clips", "${captures.count { it.isVideo }}")
                    )
                },
                rightRows = captures.map { capture ->
                    HomeDetailRow(
                        if (capture.isVideo) "Clip" else "Screenshot",
                        dateFormat.format(java.util.Date(capture.dateAddedMs))
                    )
                }.ifEmpty { listOf(HomeDetailRow("Captures", "None yet")) }
            )
        }
        HomeWidgetType.UP_NEXT -> {
            val queue = parseUpNextTarget(widget.target)
                .mapNotNull { id -> games.firstOrNull { it.id == id } }
            val played = games
                .filter { (playtime["game:${it.id}"]?.totalMinutes ?: 0) > 0 }
                .sortedByDescending { playtime["game:${it.id}"]?.lastPlayedEpochMs ?: 0L }
                .take(10)
            HomeDetailModel(
                kicker = "Widget detail",
                title = "Up next",
                sub = "Widget · Wide · Page ${widget.page + 1}",
                icon = CcIcons.ListIcon,
                leftTitle = "Queue",
                rightTitle = "Played",
                leftRows = queue.mapIndexed { index, game ->
                    HomeDetailRow("${index + 1}. ${game.title}", game.system.label)
                }.ifEmpty {
                    listOf(
                        HomeDetailRow(
                            "Queue",
                            "Empty — ${controllerKeyName("X", LocalControllerType.current)} to edit"
                        )
                    )
                },
                rightRows = played.map { game ->
                    HomeDetailRow(
                        game.title,
                        playtimeAgoLabel(playtime["game:${game.id}"]?.lastPlayedEpochMs ?: 0L)
                            .ifEmpty { "Played" }
                    )
                }.ifEmpty { listOf(HomeDetailRow("Played", "Nothing yet")) },
                primaryLabel = "Edit queue"
            )
        }
        HomeWidgetType.FREE_THIS_WEEK -> {
            var state by remember {
                mutableStateOf<com.overclocked.launcher.data.FreeThisWeek.FreeWeekState?>(null)
            }
            LaunchedEffect(Unit) {
                state = com.overclocked.launcher.data.FreeThisWeek.load(context)
            }
            val current = state
            val picks = current?.picks.orEmpty()
            HomeDetailModel(
                kicker = "Widget detail",
                title = "Free this week",
                sub = "Overclocked Weekly × FreeGG · Page ${widget.page + 1}",
                icon = CcIcons.Gift,
                leftTitle = "Picks",
                rightTitle = "Details",
                leftRows = picks.map { pick ->
                    HomeDetailRow(pick.title, pick.store.ifBlank { "Free" }, accentValue = true)
                }.ifEmpty {
                    listOf(
                        HomeDetailRow(
                            "Picks",
                            when {
                                current == null -> "Loading…"
                                current.failed -> "Couldn't load — open full view to retry"
                                else -> "No picks this week"
                            }
                        )
                    )
                },
                rightRows = listOfNotNull(
                    com.overclocked.launcher.data.FreeThisWeek.endsLabel(picks)
                        ?.let { HomeDetailRow("Ends", it.removePrefix("Ends ")) },
                    current?.issueDate?.takeIf { it.isNotBlank() }
                        ?.let { HomeDetailRow("Issue", it) },
                    picks.firstOrNull { it.price != null }?.let {
                        HomeDetailRow("Worth", "$${it.price}")
                    },
                    current?.let {
                        HomeDetailRow("Picks", "${picks.size} free to keep")
                    }
                ).ifEmpty { listOf(HomeDetailRow("Details", "—")) }
            )
        }
        else -> HomeDetailModel(
            kicker = "Widget detail",
            title = widget.label.ifBlank { "Widget" },
            sub = "Page ${widget.page + 1}",
            icon = CcIcons.GridIcon,
            leftTitle = "Widget",
            rightTitle = "Details",
            leftRows = listOf(HomeDetailRow("Type", widget.type.name)),
            rightRows = listOf(HomeDetailRow("Page", "${widget.page + 1}"))
        )
    }
}


/**
 * The Rift-points detail model (phase 6): the app-wide Rift
 * total split across its two sources, weekly and lifetime —
 * milestone points from the shared evaluation (weekly via the
 * earned store's achieved dates) and RA-converted points from
 * RiftPoints (weekly via the award log; pre-log awards have
 * no dates and stay out of the weekly figure).
 */
@Composable
private fun riftPointsDetailModel(
    widget: HomeWidget,
    milestoneStates: List<com.overclocked.launcher.data.Milestones.State>
): HomeDetailModel {
    val context = LocalContext.current
    val username by RetroAchievements.username.collectAsState()
    val raRiftPoints by com.overclocked.launcher.data.RiftPoints.raPoints.collectAsState()
    LaunchedEffect(Unit) { com.overclocked.launcher.data.RiftPoints.init(context) }
    val weekStartMs = remember { com.overclocked.launcher.data.riftWeekStartMs() }
    val milestonePoints = com.overclocked.launcher.data.Milestones.totalPoints(milestoneStates)
    val milestoneWeek = remember(milestoneStates, weekStartMs) {
        com.overclocked.launcher.data.Milestones.weeklyPoints(
            milestoneStates,
            com.overclocked.launcher.data.MilestoneTracker.earnedAtMs(context),
            weekStartMs
        )
    }
    val raWeek = remember(username, raRiftPoints, weekStartMs) {
        username?.let { user ->
            com.overclocked.launcher.data.RiftPoints.weeklyRaRiftPoints(
                context, user, weekStartMs
            )
        } ?: 0
    }
    val earned = milestoneStates.count { it.unlocked }
    val next = com.overclocked.launcher.data.Milestones.nextMilestone(milestoneStates)
    return HomeDetailModel(
        kicker = "Widget detail",
        title = "Rift points",
        sub = "Rift milestones + achievements · Page ${widget.page + 1}",
        icon = CcIcons.Flag,
        leftTitle = "This week",
        rightTitle = "Lifetime",
        leftRows = listOf(
            HomeDetailRow(
                "Rift points this week",
                "+%,d pts".format(java.util.Locale.US, milestoneWeek + raWeek),
                accentValue = true
            ),
            HomeDetailRow(
                "From milestones",
                "+%,d pts".format(java.util.Locale.US, milestoneWeek)
            ),
            HomeDetailRow(
                "From achievements",
                "+%,d pts".format(java.util.Locale.US, raWeek)
            ),
            HomeDetailRow(
                "Closest milestone",
                next?.let { "${it.def.title} · ${it.progressText}" } ?: "—"
            )
        ),
        rightRows = listOf(
            HomeDetailRow(
                "Rift points",
                "%,d pts".format(
                    java.util.Locale.US,
                    com.overclocked.launcher.data.Milestones.riftPointsTotal(
                        milestoneStates, raRiftPoints
                    )
                ),
                accentValue = true
            ),
            HomeDetailRow(
                "Milestone points",
                "%,d pts".format(java.util.Locale.US, milestonePoints)
            ),
            HomeDetailRow(
                "Achievement points",
                "%,d pts".format(java.util.Locale.US, raRiftPoints)
            ),
            HomeDetailRow("Milestones earned", "$earned of ${milestoneStates.size}"),
            HomeDetailRow(
                "Catalogue",
                "${com.overclocked.launcher.data.Milestones.percentOf(milestoneStates)}%"
            )
        )
    )
}

/** The RetroAchievements detail model (points + next unlock, achievements source). */
@Composable
private fun raDetailModel(
    widget: HomeWidget,
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>
): HomeDetailModel {
    val context = LocalContext.current
    val username by RetroAchievements.username.collectAsState()
    var matched by remember(username) {
        mutableStateOf<List<Pair<GameEntry, RetroAchievements.RaGameProgress>>?>(null)
    }
    var summary by remember(username) {
        mutableStateOf<RetroAchievements.RaUserSummary?>(null)
    }
    LaunchedEffect(username, games) {
        if (username == null) {
            matched = null
            summary = null
            return@LaunchedEffect
        }
        summary = RetroAchievements.userSummary(context)
        matched = RetroAchievements.matchedProgress(context, games)
    }
    val recent = matched.orEmpty()
        .flatMap { (game, progress) ->
            progress.achievements.filter { it.unlocked }
                .map { game.title to it }
        }
        .sortedByDescending { it.second.earnedDate ?: "" }
        .take(10)
    val next = matched?.let { pairs ->
        RetroAchievements.closestUnlock(pairs) { id ->
            playtime["game:$id"]?.lastPlayedEpochMs ?: 0L
        }
    }
    val earned = matched.orEmpty().sumOf { it.second.earnedPoints }
    val total = matched.orEmpty().sumOf { it.second.totalPoints }
    return HomeDetailModel(
        kicker = "Widget detail",
        title = if (widget.type == HomeWidgetType.RA_NEXT_UNLOCK) {
            "Next unlock"
        } else {
            "Achievement points"
        },
        sub = "RetroAchievements · Page ${widget.page + 1}",
        icon = CcIcons.Trophy,
        leftTitle = "Recent unlocks",
        rightTitle = "Points & rank",
        leftRows = when {
            username == null -> listOf(
                HomeDetailRow("RetroAchievements", "Not signed in")
            )
            matched == null -> listOf(HomeDetailRow("Unlocks", "Checking…"))
            recent.isEmpty() -> listOf(HomeDetailRow("Unlocks", "None yet"))
            else -> recent.map { (gameTitle, ach) ->
                HomeDetailRow("${ach.title} · $gameTitle", "${ach.points} pts")
            }
        },
        rightRows = listOfNotNull(
            summary?.totalPoints?.let {
                HomeDetailRow("Total points", "%,d pts".format(java.util.Locale.US, it), accentValue = true)
            },
            summary?.rank?.let {
                HomeDetailRow("Rank", "#%,d".format(java.util.Locale.US, it))
            },
            HomeDetailRow("Matched sets", "${matched?.size ?: 0}"),
            if (total > 0) HomeDetailRow(
                "Earned in sets",
                "%,d / %,d pts".format(java.util.Locale.US, earned, total)
            ) else null,
            next?.let {
                HomeDetailRow("Closest unlock", "\"${it.achievement.title}\" · ${it.game.title}")
            },
            matched?.let {
                RetroAchievements.lastUnlockAgoLabel(it.map { p -> p.second })
            }?.let { HomeDetailRow("Last unlock", it) }
        )
    )
}

@Composable
private fun batteryDetailModel(
    widget: HomeWidget,
    batterySamples: List<BatterySample>
): HomeDetailModel {
    val context = LocalContext.current
    var level by remember { mutableIntStateOf(batteryPercent(context)) }
    var charging by remember { mutableStateOf(isBatteryCharging(context)) }
    var watts by remember { mutableStateOf<Float?>(null) }
    var chargeRemainingMs by remember { mutableStateOf(-1L) }
    LaunchedEffect(Unit) {
        val live = LiveStats(context.applicationContext)
        while (true) {
            level = batteryPercent(context)
            charging = isBatteryCharging(context)
            watts = withContext(Dispatchers.IO) {
                runCatching { live.sample().batteryWatts }.getOrNull()
            }
            chargeRemainingMs = runCatching {
                val bm = context.getSystemService(Context.BATTERY_SERVICE)
                    as android.os.BatteryManager
                bm.computeChargeTimeRemaining()
            }.getOrDefault(-1L)
            delay(10_000)
        }
    }
    val drainRate = if (!charging) batteryDrainRatePerHour(batterySamples) else null
    val chargeRate = batteryChargeRatePerHour(batterySamples)
    val minutesLeft = drainRate?.let { (level / it * 60).roundToInt() }
    val minutesToFull = when {
        chargeRemainingMs > 0 -> (chargeRemainingMs / 60_000L).toInt()
        chargeRate != null && level < 100 -> ((100 - level) / chargeRate * 60).roundToInt()
        else -> null
    }
    return HomeDetailModel(
        kicker = "Widget detail",
        title = "Battery forecast",
        sub = "Widget · Page ${widget.page + 1}",
        icon = CcIcons.Battery,
        leftTitle = "Now",
        rightTitle = "Forecast",
        leftRows = listOf(
            HomeDetailRow("Level", "$level%", accentValue = true),
            HomeDetailRow("State", if (charging) "Charging" else "Discharging"),
            HomeDetailRow(
                "Power",
                watts?.let { "%.1fW".format(it) } ?: "—"
            )
        ),
        rightRows = listOf(
            HomeDetailRow(
                if (charging) "To full" else "Time left",
                when {
                    charging && minutesToFull != null -> "≈${formatPlaytime(minutesToFull)}"
                    charging -> "Charging…"
                    minutesLeft != null -> "≈${formatPlaytime(minutesLeft)}"
                    else -> "Learning your drain…"
                },
                accentValue = true
            ),
            HomeDetailRow(
                "Drain rate",
                drainRate?.let { "%.1f%%/h".format(it) } ?: "—"
            ),
            HomeDetailRow(
                "Charge rate",
                chargeRate?.let { "%.1f%%/h".format(it) } ?: "—"
            )
        )
    )
}
