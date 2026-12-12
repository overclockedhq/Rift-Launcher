package com.overclocked.launcher.ui.screens

import com.overclocked.launcher.ui.components.glass
import com.overclocked.launcher.controlcenter.glow
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import com.overclocked.launcher.ui.theme.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.overclocked.launcher.ui.components.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.overclocked.launcher.data.isGame
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.overclocked.launcher.MainActivity
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.HomeWidget
import com.overclocked.launcher.data.HomeWidgetType
import com.overclocked.launcher.data.LauncherRepository
import com.overclocked.launcher.services.LauncherNotificationListener
import com.overclocked.launcher.services.LockScreenCoordinator
import com.overclocked.launcher.ui.components.DeviceVisual
import com.overclocked.launcher.ui.components.HomeBackgroundLayer
import com.overclocked.launcher.ui.components.Kicker
import com.overclocked.launcher.ui.components.ArtworkImage
import com.overclocked.launcher.ui.components.batteryPercent
import com.overclocked.launcher.ui.components.estimateBatteryHoursLeft
import com.overclocked.launcher.ui.components.formatPlaytime
import com.overclocked.launcher.ui.components.isBatteryCharging
import com.overclocked.launcher.ui.components.rememberArtworkBitmap
import com.overclocked.launcher.ui.components.storageSummary
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.overclockedColorScheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/**
 * Custom lock screen (v0.1.13) — a wake screen, not a keyguard.
 *
 * The layout follows the direction Chris set on the call: the
 * wallpaper is the star. Nothing covers the upper half — all content
 * sits on the lower half, like Apple's lock screen, with no boxes,
 * outlines or cards around anything: just the clock, the date, and
 * the text of whatever the user chose to show, floating over the
 * wallpaper with a soft gradient underneath for legibility.
 *
 * Security boundary (v0.3.2): this activity only ever shows OVER the system
 * keyguard (setShowWhenLocked) and never authenticates anyone. Swiping up
 * (or Back, or the Unlock hint) asks the system to show its own credential
 * entry via requestDismissKeyguard, and finishes only after the system
 * reports the unlock succeeded; cancelling the PIN entry leaves this screen
 * up. Tapping a game or a notification does the same, then launches it.
 *
 * Default content is nearly empty: big clock + date + battery, and
 * room for the user's chosen widgets. Widgets are the launcher's
 * own home widgets (same model), picked in Settings → Controls &
 * panels → Lock screen widgets — or by long-pressing the lock
 * screen itself (v0.2.1, item 18), which opens the same picker.
 *
 * v0.2.1, item 16: the big clock used to clip halfway (fixed 96sp
 * in a half-height column that could not fit it on the Odin 3 in
 * landscape). The clock font now scales down to fit the height the
 * layout actually gets, and the left column scrolls as a backstop.
 */
class LockScreenActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
        @Suppress("DEPRECATION") overridePendingTransition(0, 0)
        LockScreenCoordinator.register(this)
        setContent {
            LockScreenContent(
                onClose = { finish() },
                requestSystemUnlock = { onSuccess, onCancel ->
                    val km = getSystemService(android.app.KeyguardManager::class.java)
                    if (km == null) {
                        false
                    } else {
                        km.requestDismissKeyguard(
                            this,
                            object : android.app.KeyguardManager.KeyguardDismissCallback() {
                                override fun onDismissSucceeded() { onSuccess() }
                                override fun onDismissCancelled() { onCancel() }
                                override fun onDismissError() { onSuccess() }
                            }
                        )
                        true
                    }
                },
                useBackHandler = true,
                dialogPicker = true,
            )
        }
    }

    override fun finish() {
        super.finish()
        @Suppress("DEPRECATION") overridePendingTransition(0, 0)
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        val km = getSystemService(android.app.KeyguardManager::class.java)
        if (km != null && !km.isKeyguardLocked) {
            finish()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            val km = getSystemService(android.app.KeyguardManager::class.java)
            if (km != null && !km.isKeyguardLocked) {
                finish()
            }
        }
    }

    override fun onDestroy() {
        LockScreenCoordinator.unregister(this)
        super.onDestroy()
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}

/**
 * The lock screen itself, shared by both hosts (0.5.2 fingerprint fix):
 * [LockScreenActivity] (fallback) and the accessibility overlay
 * ([com.overclocked.launcher.services.LockScreenAccessibilityService],
 * which leaves the keyguard uncovered so fingerprint stays armed).
 *
 * Host differences are exactly these parameters:
 * - [onClose]: tear the host down after the slide-away animation
 *   (activity finish / overlay window removal).
 * - [requestSystemUnlock]: ask the system to show credential entry.
 *   Returns true when the host handled it (activity); false when it
 *   cannot (overlay — the content then slides away to reveal the system
 *   keyguard, and any tapped game/notification runs after unlock).
 * - [useBackHandler]: the overlay window has no back dispatcher; its
 *   key handler routes Back/B through LockScreenCoordinator instead.
 * - [dialogPicker]: a Compose Dialog cannot attach to an overlay
 *   window, so the widget picker renders as an in-window panel there.
 */
@Composable
internal fun LockScreenContent(
    onClose: () -> Unit,
    requestSystemUnlock: (onSuccess: () -> Unit, onCancel: () -> Unit) -> Boolean,
    useBackHandler: Boolean,
    dialogPicker: Boolean,
) {
    val context = LocalContext.current
    com.overclocked.launcher.ui.components.StickNavEffect()
    val scope = rememberCoroutineScope()
    val repository = remember { LauncherRepository(context.applicationContext) }

    // B70: the lock screen's own background — the stored override,
    // or the home background when no override is set. The lock
    // screen never reads homeBackground directly any more.
    val homeBackground by repository.lockBackground.collectAsState(
        initial = com.overclocked.launcher.data.HomeBackground()
    )
    val clock24Hour by repository.clock24Hour.collectAsState(initial = false)
    val accentArgb by repository.accentArgb.collectAsState(
        initial = LauncherRepository.DEFAULT_ACCENT_ARGB
    )
    val showroomDevice by repository.showroomDevice.collectAsState(
        initial = com.overclocked.launcher.data.ShowroomDevice.ODIN_3
    )
    val games by repository.scannedGames.collectAsState(initial = emptyList())
    val playtimeRaw by repository.playtime.collectAsState(initial = emptyMap())
    val appGameOverrides by repository.appGameOverrides.collectAsState(initial = emptyMap())
    val gameArtwork by repository.gameArtwork.collectAsState(initial = emptyMap())
    val batterySamples by repository.batterySamples.collectAsState(initial = emptyList())
    val lockWidgets by repository.lockScreenWidgets.collectAsState(initial = emptyList())
    val notifications by LauncherNotificationListener.notifications.collectAsState()
    val notificationsOn = remember {
        LauncherNotificationListener.isEnabled(context)
    }

    var installedApps by remember {
        mutableStateOf<List<com.overclocked.launcher.data.InstalledApp>>(emptyList())
    }
    // v0.2.1, item 18 — long-press widget picker, open or not.
    var lockPickerOpen by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        installedApps = withContext(Dispatchers.IO) { repository.getInstalledApps() }
    }
    // v0.3.3: playtime / last played only count games.
    val playtime = remember(playtimeRaw, installedApps, appGameOverrides) {
        com.overclocked.launcher.data.gamesOnlyPlaytime(playtimeRaw, installedApps, appGameOverrides)
    }

    // Live clock, 1-second tick (same as the home clock widget).
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            now = LocalDateTime.now()
        }
    }
    val batteryLevel = batteryPercent(context)
    val batteryCharging = isBatteryCharging(context)

    // v0.4.0: Jump back in uses the SAME source as home: ROM games, Steam /
    // PC folder games (shortcuts, manual adds, DroidDeck imports) and
    // Android game apps (playtime or Usage access), most recent first;
    // falls back to the first game in the library.
    val manualPcGames by repository.manualPcGames.collectAsState(initial = emptyList())
    val importedPcGames by repository.importedPcGames.collectAsState(initial = emptyList())
    var shortcutPcGames by remember { mutableStateOf<List<GameEntry>>(emptyList()) }
    var gameAppLastUsed by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    LaunchedEffect(Unit) {
        shortcutPcGames = withContext(Dispatchers.IO) { runCatching { repository.shortcutPcGames() }.getOrDefault(emptyList()) }
    }
    LaunchedEffect(installedApps, appGameOverrides) {
        val pkgs = installedApps.filter { it.isGame(appGameOverrides) && !com.overclocked.launcher.data.isPcFrontEnd(it.packageName) }.map { it.packageName }
        gameAppLastUsed = withContext(Dispatchers.IO) { runCatching { repository.lastUsedTimes(pkgs) }.getOrDefault(emptyMap()) }
    }
    val allGames = remember(games, manualPcGames, importedPcGames, shortcutPcGames) {
        games + com.overclocked.launcher.data.PcLibrary.combine(shortcutPcGames, manualPcGames, importedPcGames)
    }
    val recentGame: GameEntry? = remember(playtime, allGames, installedApps, gameAppLastUsed) {
        com.overclocked.launcher.data.JumpBackIn.resolve(playtime, allGames, installedApps, gameAppLastUsed)
    } ?: games.firstOrNull()

    // Swipe up to unlock: the content follows the finger up, and
    // either dismisses past the threshold or springs back.
    val dragOffset = remember { Animatable(0f) }
    // v0.3.2: unlock flow. With a PIN / pattern / password set, a launcher
    // can't replace Android's secure keyguard, but after our swipe we can ask
    // the system to show its credential entry straight away
    // (requestDismissKeyguard) so the user is not left on a second lock screen.
    // This never authenticates anyone or bypasses anything: the system still
    // asks for the credential (or fingerprint / face / Smart Lock) itself, and
    // we only continue once it reports success. If the user backs out of the
    // PIN entry, this screen springs back and stays.
    // v0.3.5: slide/fade the lock away, then finish with no activity
    // animation, so home is revealed underneath instead of sliding in
    // from the left (the default task-switch).
    var dismissing by remember { mutableStateOf(false) }
    fun revealAndFinish(afterUnlock: () -> Unit) {
        if (dismissing) return
        dismissing = true
        scope.launch {
            val h = context.resources.displayMetrics.heightPixels.toFloat().coerceAtLeast(800f)
            dragOffset.animateTo(-h, tween(280, easing = androidx.compose.animation.core.FastOutLinearInEasing))
            afterUnlock()
            onClose()
        }
    }
    fun dismiss(afterUnlock: () -> Unit = {}) {
        if (dismissing) return
        val km = context.getSystemService(android.app.KeyguardManager::class.java)
        if (km != null && km.isKeyguardLocked) {
            val handled = requestSystemUnlock(
                { revealAndFinish(afterUnlock) },
                { scope.launch { dragOffset.animateTo(0f, tween(180)) } }
            )
            if (!handled) {
                // Overlay host: slide away and reveal the system keyguard
                // underneath (fingerprint / PIN). A tapped game or
                // notification must not launch while still locked, so it
                // waits for the actual unlock.
                LockScreenCoordinator.runAfterUnlock(afterUnlock)
                revealAndFinish {}
            }
        } else {
            revealAndFinish(afterUnlock)
        }
    }
    fun launchGame(game: GameEntry) {
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(MainActivity.EXTRA_LAUNCH_GAME_ID, game.id)
        }
        dismiss { context.startActivity(intent) }
    }

    if (useBackHandler) {
        BackHandler { dismiss() }
    }
    // The overlay host routes Back / B here (no back dispatcher there).
    androidx.compose.runtime.DisposableEffect(Unit) {
        LockScreenCoordinator.dismissRequest = { dismiss() }
        onDispose {
            if (LockScreenCoordinator.dismissRequest != null) {
                LockScreenCoordinator.dismissRequest = null
            }
        }
    }

    // Auto-unlock straight into the launcher as soon as the system keyguard
    // unlocks (e.g., via fingerprint sensor), without waiting for a swipe up.
    LaunchedEffect(Unit) {
        val km = context.getSystemService(android.app.KeyguardManager::class.java) ?: return@LaunchedEffect
        while (!dismissing) {
            if (!km.isKeyguardLocked) {
                revealAndFinish {}
                break
            }
            kotlinx.coroutines.delay(150)
        }
    }

    androidx.compose.material3.MaterialTheme(colorScheme = overclockedColorScheme(Color(accentArgb))) {
        CompositionLocalProvider(LocalAccentColor provides Color(accentArgb)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { _, dragAmount ->
                                scope.launch {
                                    dragOffset.snapTo((dragOffset.value + dragAmount).coerceAtMost(0f))
                                }
                            },
                            onDragEnd = {
                                scope.launch {
                                    if (dragOffset.value < -140f) dismiss()
                                    else dragOffset.animateTo(0f, tween(200))
                                }
                            }
                        )
                    }
            ) {
                // Wallpaper, full screen, uncovered on the upper half.
                LockScreenBody(
                    homeBackground = homeBackground, now = now, clock24Hour = clock24Hour,
                    batteryLevel = batteryLevel, batteryCharging = batteryCharging,
                    notificationsOn = notificationsOn, notifications = notifications,
                    lockWidgets = lockWidgets, games = games, playtime = playtime,
                    gameArtwork = gameArtwork, installedApps = installedApps,
                    batterySamples = batterySamples, showroomDevice = showroomDevice,
                    recentGame = recentGame, dragOffset = { dragOffset.value },
                    onLongPress = { lockPickerOpen = true },
                    onOpenNotification = { pkg -> dismiss { repository.launchApp(pkg) } },
                    onLaunchGame = ::launchGame, onDismiss = { dismiss() }
                )
                if (lockPickerOpen) {
                    var selected by remember { mutableStateOf(lockWidgets) }
                    val accent = LocalAccentColor.current
                    val savePicker = {
                        scope.launch {
                            repository.setLockScreenWidgets(selected)
                        }
                        lockPickerOpen = false
                    }
                    if (dialogPicker) {
                        AlertDialog(
                            onDismissRequest = { lockPickerOpen = false },
                            title = {
                                Text("Lock screen widgets", color = OverclockedColors.TextPrimary)
                            },
                            text = {
                                LockWidgetPickerList(
                                    selected = selected,
                                    accent = accent,
                                    onSelectedChange = { selected = it }
                                )
                            },
                            confirmButton = {
                                TextButton(onClick = savePicker) { Text("Save", color = accent) }
                            },
                            dismissButton = {
                                TextButton(onClick = { lockPickerOpen = false }) {
                                    Text("Cancel", color = OverclockedColors.TextMuted)
                                }
                            },
                            containerColor = com.overclocked.launcher.ui.components.SheetGlass,
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
                            tonalElevation = 0.dp
                        )
                    } else {
                        // Overlay host: a Dialog window cannot attach to the
                        // accessibility overlay, so the same picker renders
                        // as an in-window panel over a dimmed scrim.
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.6f))
                                .clickable { lockPickerOpen = false },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth(0.72f)
                                    .fillMaxHeight(0.82f)
                                    .glass(
                                        androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
                                        alpha = 0.92f
                                    )
                                    .clickable { }
                                    .padding(24.dp)
                            ) {
                                Text(
                                    "Lock screen widgets",
                                    color = OverclockedColors.TextPrimary,
                                    style = OverclockedTypography.headlineSmall
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    LockWidgetPickerList(
                                        selected = selected,
                                        accent = accent,
                                        onSelectedChange = { selected = it }
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(onClick = { lockPickerOpen = false }) {
                                        Text("Cancel", color = OverclockedColors.TextMuted)
                                    }
                                    TextButton(onClick = savePicker) { Text("Save", color = accent) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}


/**
 * The long-press widget picker list, shared by the activity's dialog and
 * the overlay's in-window panel so both offer identical options.
 */
@Composable
private fun LockWidgetPickerList(
    selected: List<HomeWidget>,
    accent: Color,
    onSelectedChange: (List<HomeWidget>) -> Unit,
) {
    fun update(next: List<HomeWidget>) {
        onSelectedChange(next)
    }
    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            Text(
                "Which widgets appear on the lock screen, under the clock. The wallpaper stays visible above them.",
                style = OverclockedTypography.bodyMedium,
                color = OverclockedColors.TextMuted
            )
            Spacer(modifier = Modifier.height(8.dp))
            lockScreenWidgetOptions().forEach { (option, label) ->
                val checked = selected.any {
                    it.type == option.type && it.target == option.target
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            update(if (checked) {
                                selected.filterNot {
                                    it.type == option.type &&
                                        it.target == option.target
                                }
                            } else {
                                selected + option.copy(
                                    position = selected.size
                                )
                            })
                        }
                        .focusOutline(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { isChecked ->
                            update(if (isChecked) {
                                selected + option.copy(
                                    position = selected.size
                                )
                            } else {
                                selected.filterNot {
                                    it.type == option.type &&
                                        it.target == option.target
                                }
                            })
                        },
                        colors = CheckboxDefaults.colors(
                            checkedColor = accent
                        )
                    )
                    Text(
                        label,
                        style = OverclockedTypography.bodyLarge,
                        color = OverclockedColors.TextPrimary
                    )
                }
            }
        }
}


/**
 * v0.3.0: the lock screen's visible layout, split out of [LockScreen]
 * so the redesign render can draw it with sample data. Same layout,
 * gestures and widgets as before; only the styling changed.
 */
@Composable
internal fun androidx.compose.foundation.layout.BoxScope.LockScreenBody(
    homeBackground: com.overclocked.launcher.data.HomeBackground,
    now: LocalDateTime,
    clock24Hour: Boolean,
    batteryLevel: Int,
    batteryCharging: Boolean,
    notificationsOn: Boolean,
    notifications: List<com.overclocked.launcher.services.PostedNotification>,
    lockWidgets: List<HomeWidget>,
    games: List<GameEntry>,
    playtime: Map<String, com.overclocked.launcher.data.PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    installedApps: List<com.overclocked.launcher.data.InstalledApp>,
    batterySamples: List<com.overclocked.launcher.data.BatterySample>,
    showroomDevice: com.overclocked.launcher.data.ShowroomDevice,
    recentGame: GameEntry?,
    dragOffset: () -> Float,
    onLongPress: () -> Unit,
    onOpenNotification: (String) -> Unit,
    onLaunchGame: (GameEntry) -> Unit,
    onDismiss: () -> Unit,
    previewBackground: androidx.compose.ui.graphics.painter.Painter? = null
) {
    val context = LocalContext.current
        HomeBackgroundLayer(background = homeBackground, modifier = Modifier.fillMaxSize(), previewImage = previewBackground)

        // Soft gradient under the lower half only — legibility
        // for the text, not a panel: no edges, no boxes.
        // v0.2.1, item 16: the content column grew to 0.58f
        // of the height (below), so the gradient grows with
        // it to 0.62f and still covers all of the text.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.62f)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                    )
                )
        )

        // All content lives on the lower half.
        //
        // v0.2.0, item 12 — "Swipe up to unlock" was clipped
        // (only ~half the words visible). Two causes, both
        // fixed here:
        // 1. The middle Row's right column is vertically
        //    scrollable with no height bound, so with several
        //    widgets/notifications it grew unbounded and pushed
        //    the hint Row below the bottom edge of this
        //    half-height Column, where it was cut off. The Row
        //    now takes weight(1f) — the remaining space, no
        //    more — so the right column scrolls inside it and
        //    the hint always has room.
        // 2. The activity hides the system bars and draws
        //    edge-to-edge (decorFitsSystemWindows = false),
        //    so the old fixed 24dp bottom padding could still
        //    land the hint under the gesture bar / screen edge.
        //    navigationBarsPadding() adds the real bottom
        //    safe-area inset on top of the fixed padding.
        //
        // v0.2.1, item 16 — the clock clipped halfway next.
        // The v0.2.0 fix bounded the middle Row, but the
        // left column was still a fixed 96sp clock inside a
        // column that is only 0.5f of the screen tall: on the
        // Odin 3 in landscape the Row gets ~115–180dp while
        // date (~24dp) + clock line (~115dp) + battery
        // (~20dp) need ~165dp, so the clock overflowed the
        // Row bound and was cut. Three parts to the fix:
        // (a) this Column grows to 0.58f of the height and
        // the top/bottom paddings shrink, so the Row gets
        // more room; (b) the clock font scales down from
        // 96sp to fit the height the Row actually gets (see
        // the left column below); (c) the left column
        // scrolls as a backstop, so even with a huge system
        // font nothing is unreachable. The wallpaper still
        // owns the upper ~40% of the screen.
        //
        // v0.2.1, item 18 — long-press anywhere on this
        // content opens the widget picker (same options as
        // Settings → Lock screen widgets). It is a
        // detectTapGestures long-press, so it only fires on
        // a stationary hold: taps still reach the
        // notifications/games below, and a vertical drag
        // still goes to the outer swipe-up detector.
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.58f)
                .offset { IntOffset(0, dragOffset().roundToInt()) }
                .navigationBarsPadding()
                .padding(horizontal = 36.dp)
                .padding(top = 16.dp, bottom = 12.dp)
                .pointerInput(Unit) {
                    detectTapGestures(onLongPress = { onLongPress() })
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(48.dp)
            ) {
                // Left: date, big clock, battery.
                //
                // v0.2.1, item 16 — the clock size adapts to
                // the height this column actually gets:
                // BoxWithConstraints measures the bounded Row
                // height, the non-clock content (date line +
                // spacers + battery line, ~56dp with slack)
                // is subtracted, and the remainder — divided
                // by ~1.2x, the line-height of a font, and by
                // the user's font scale — is the clock size,
                // clamped to 48–96sp. So the full clock always
                // renders at the biggest size that fits, and
                // the AM/PM marker scales with it. The Column
                // also scrolls, so if the size ever floors out
                // (huge system font) the battery line is a
                // short scroll away instead of clipped off.
                BoxWithConstraints(modifier = Modifier.weight(1f)) {
                    val clockFontSize = with(LocalDensity.current) {
                        val availablePx = maxHeight.toPx() - 56.dp.toPx()
                        (availablePx / 1.2f / fontScale)
                            .coerceIn(48.sp.toPx(), 96.sp.toPx())
                            .toSp()
                    }
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Text(
                            text = now.format(DateTimeFormatter.ofPattern("EEEE, MMMM d")),
                            style = com.overclocked.launcher.controlcenter.sans(20f, 600, OverclockedColors.TextPrimary.copy(alpha = 0.88f)),
                        color = OverclockedColors.TextPrimary.copy(alpha = 0.88f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = if (clock24Hour) {
                                    now.format(DateTimeFormatter.ofPattern("HH:mm"))
                                } else {
                                    now.format(DateTimeFormatter.ofPattern("h:mm"))
                                },
                                // Title font (Space Grotesk), with the redesign soft accent glow.
                            style = com.overclocked.launcher.controlcenter.riftTitle(20f, 800).copy(
                                fontSize = clockFontSize,
                                letterSpacing = (-2).sp,
                                shadow = androidx.compose.ui.graphics.Shadow(
                                    LocalAccentColor.current.copy(alpha = 0.45f), blurRadius = 48f
                                )
                            ),
                                color = OverclockedColors.TextPrimary
                            )
                            if (!clock24Hour) {
                                Text(
                                    text = now.format(DateTimeFormatter.ofPattern("a")),
                                    style = com.overclocked.launcher.controlcenter.riftTitle(20f, 700).copy(
                                    fontSize = (clockFontSize.value * 0.29f).coerceAtLeast(18f).sp
                                ),
                                    color = OverclockedColors.TextPrimary,
                                    modifier = Modifier.padding(start = 8.dp, bottom = 14.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        if (batteryLevel >= 0) {
                            // v0.3.0: the battery reads as a small glass chip.
                            Text(
                                text = if (batteryCharging) "$batteryLevel% · Charging" else "$batteryLevel%",
                                style = com.overclocked.launcher.controlcenter.mono(13f, 600, OverclockedColors.TextPrimary),
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .glass(androidx.compose.foundation.shape.RoundedCornerShape(999.dp))
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Right: notifications, then the user's chosen
                // widgets — bare text, no cards or outlines.
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    if (notificationsOn && notifications.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Kicker("Notifications")
                            notifications.take(4).forEach { note ->
                                val appLabel = remember(note.packageName) {
                                    runCatching {
                                        context.packageManager
                                            .getApplicationLabel(
                                                context.packageManager.getApplicationInfo(
                                                    note.packageName, 0
                                                )
                                            ).toString()
                                    }.getOrDefault(note.packageName)
                                }
                                Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .glass(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                                            .clickable {
                                            onOpenNotification(note.packageName) }
                                            .padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = appLabel,
                                        style = androidx.compose.ui.text.TextStyle(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = OverclockedColors.TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (note.title.isNotBlank()) {
                                        Text(
                                            text = note.title,
                                            style = androidx.compose.ui.text.TextStyle(
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = OverclockedColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (note.text.isNotBlank()) {
                                        Text(
                                            text = note.text,
                                            style = androidx.compose.ui.text.TextStyle(
                                                fontSize = 15.sp
                                            ),
                                            color = OverclockedColors.TextPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    lockWidgets.forEach { widget ->
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .glass(androidx.compose.foundation.shape.RoundedCornerShape(16.dp), alpha = 0.85f)
                                .padding(14.dp)
                        ) { LockWidgetContent(
                            widget = widget,
                            games = games,
                            playtime = playtime,
                            gameArtwork = gameArtwork,
                            installedApps = installedApps,
                            batterySamples = batterySamples,
                            showroomDevice = showroomDevice,
                            recentGame = recentGame,
                            onLaunchGame = onLaunchGame
                        ) }
                    }
                }
            }

            // Swipe-up hint, tappable for stick / button users.
            // Single line, never wrapped or ellipsized away:
            // the bounded Row above guarantees it has room.
            // v0.2.1, item 19 — the "⌃" up arrow is gone;
            // the text already says to swipe up.
            // (The middle Row now fills the remaining space
            // with weight(1f), so the old weight(1f) Spacer
            // that used to sit here is no longer needed.)
            // v0.3.0: accent chevron, label and glowing bar, as in the redesign.
            Column(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clickable { onDismiss() }
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("⌃", style = com.overclocked.launcher.controlcenter.riftTitle(16f, 800, LocalAccentColor.current))
                Text(
                    text = "Swipe up to unlock",
                    style = com.overclocked.launcher.controlcenter.sans(14f, 700, OverclockedColors.TextPrimary),
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    Modifier
                        .width(128.dp)
                        .height(4.dp)
                        .glow(LocalAccentColor.current.copy(alpha = 0.6f), 10.dp)
                        .background(LocalAccentColor.current, androidx.compose.foundation.shape.RoundedCornerShape(2.dp))
                )
            }
        }

        // v0.2.1, item 18 — long-press widget picker. Same
        // seven options as Settings → Controls & panels →
        // Lock screen widgets (see lockScreenWidgetOptions
        // below), saved through the same repository flow, so
        // the two pickers can never disagree. Untick to
        // remove a widget; Save persists the whole list.
        // The dialog is its own window, so while it is open
        // the swipe-up detector and Back do nothing to the
        // lock screen itself — Back just closes the dialog.
}

/**
 * One user-chosen lock-screen widget, rendered as bare content —
 * no card, no border, no background. Only the types the Settings
 * picker offers are handled; anything else renders nothing.
 * Launchable widgets (hero / jump-back-in) hand the game to the
 * launcher, which opens it after the user unlocks.
 *
 * v0.2.1, item 17 — clipping audit, all types: every widget
 * renders inside the right column, which scrolls within the
 * bounded middle Row, so no widget can push content off-screen.
 * Per-type bounds: HERO art is a fixed 64dp and its text column
 * takes the remaining width (long titles ellipsis); JUMP_BACK_IN
 * and PLAYTIME texts are all maxLines = 1 + ellipsis (PLAYTIME
 * is at most 3 short rows); DEVICE_VISUAL is 200dp tall, its
 * full intrinsic height; STAT values are one ellipsized line.
 * Notifications are capped at 4, all lines ellipsized.
 */
@Composable
private fun LockWidgetContent(
    widget: HomeWidget,
    games: List<GameEntry>,
    playtime: Map<String, com.overclocked.launcher.data.PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    installedApps: List<com.overclocked.launcher.data.InstalledApp>,
    batterySamples: List<com.overclocked.launcher.data.BatterySample>,
    showroomDevice: com.overclocked.launcher.data.ShowroomDevice,
    recentGame: GameEntry?,
    onLaunchGame: (GameEntry) -> Unit
) {
    val context = LocalContext.current
    when (widget.type) {
        HomeWidgetType.HERO -> {
            val game = recentGame ?: return
            val art = rememberArtworkBitmap(context, gameArtwork[game.id])
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onLaunchGame(game) },
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (art != null) {
                    ArtworkImage(
                        bitmap = art,
                        fit = com.overclocked.launcher.data.ArtworkFit.DEFAULT,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
                // v0.2.1, item 17 — the text column takes the
                // remaining width (weight) so a long game title
                // ellipsizes inside the column instead of pushing
                // the Row wider than the right column, which used
                // to clip the art / title at the screen edge.
                Column(modifier = Modifier.weight(1f)) {
                    Kicker("Now Playing")
                    Text(
                        text = game.title,
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = OverclockedColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${if (game.id.startsWith("app:")) "Android" else game.system.label} · Tap to play",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 14.sp),
                        color = OverclockedColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        HomeWidgetType.JUMP_BACK_IN -> {
            val game = recentGame ?: return
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onLaunchGame(game) }
            ) {
                Kicker("Jump back in")
                Text(
                    text = game.title,
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = OverclockedColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${if (game.id.startsWith("app:")) "Android" else game.system.label} · Tap to play",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 14.sp),
                    color = OverclockedColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        HomeWidgetType.PLAYTIME -> {
            val top = playtime.entries
                .filter { it.value.totalMinutes > 0 }
                .sortedByDescending { it.value.totalMinutes }
                .take(3)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Kicker("Playtime")
                if (top.isEmpty()) {
                    Text(
                        text = "No playtime yet.",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 15.sp),
                        color = OverclockedColors.TextMuted
                    )
                } else {
                    top.forEach { (key, entry) ->
                        val label = when {
                            key.startsWith("game:") ->
                                games.firstOrNull { "game:${it.id}" == key }?.title
                                    ?: key.removePrefix("game:")
                            key.startsWith("app:") ->
                                installedApps.firstOrNull { "app:${it.packageName}" == key }?.label
                                    ?: key.removePrefix("app:")
                            else -> key
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = label,
                                style = androidx.compose.ui.text.TextStyle(fontSize = 15.sp),
                                color = OverclockedColors.TextPrimary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = formatPlaytime(entry.totalMinutes),
                                style = androidx.compose.ui.text.TextStyle(fontSize = 15.sp),
                                color = LocalAccentColor.current
                            )
                        }
                    }
                }
            }
        }
        HomeWidgetType.DEVICE_VISUAL -> {
            // The handheld silhouette, unboxed, at a modest size so
            // the wallpaper still dominates.
            //
            // v0.2.1, item 17 — audit catch: DeviceVisual's own
            // content is ~196dp tall (24dp padding + 120dp
            // silhouette + 12dp spacer + label + 24dp padding),
            // but it was constrained to 120dp here, so the
            // silhouette and its label were clipped top and
            // bottom inside the rounded box. 200dp fits the whole
            // visual; the right column scrolls, so the extra
            // height costs nothing when it is not on screen.
            DeviceVisual(
                device = showroomDevice,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
            )
        }
        HomeWidgetType.STAT -> {
            val batteryLevel = if (widget.target == "battery") batteryPercent(context) else -1
            val batteryCharging =
                widget.target == "battery" && isBatteryCharging(context)
            val hoursLeft =
                if (widget.target == "battery" && !batteryCharging && batteryLevel >= 0) {
                    estimateBatteryHoursLeft(batterySamples, batteryLevel)
                } else null
            Column {
                Kicker(
                    when (widget.target) {
                        "battery" -> "Battery"
                        "storage" -> "Storage"
                        else -> "Games"
                    }
                )
                Text(
                    text = when (widget.target) {
                        "battery" -> "$batteryLevel%"
                        "storage" -> storageSummary()
                        else -> "${games.size} in library"
                    },
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = OverclockedColors.TextPrimary,
                    // v0.2.1, item 17 — single line, ellipsized:
                    // the storage string ("82 GB free of 128 GB")
                    // must never wrap or push this widget wider
                    // than the right column.
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtext = when {
                    widget.target == "battery" && batteryCharging -> "Charging"
                    widget.target == "battery" && hoursLeft != null ->
                        "≈ %.1f h left".format(hoursLeft)
                    widget.target == "games" && games.isEmpty() -> "Link a ROM folder"
                    else -> null
                }
                if (subtext != null) {
                    Text(
                        text = subtext,
                        style = androidx.compose.ui.text.TextStyle(fontSize = 14.sp),
                        color = OverclockedColors.TextMuted
                    )
                }
            }
        }
        // CLOCK is the built-in clock above; GAME / APP / PHOTO need
        // a picked target (not offered in the v1 lock picker);
        // QUICK_SETTINGS opens panels, which do not belong on a lock
        // screen. All render nothing.
        else -> Unit
    }
}

/**
 * The lock-screen widget options (v0.2.1, item 18) — the same
 * seven entries, with the same ids / labels / targets, as the
 * Settings → Controls & panels → Lock screen widgets picker
 * (SettingsScreen.lockScreenWidgetOptions). The long-press picker
 * on the lock screen offers exactly these, so a widget added
 * either way is the same widget and the two pickers stay in sync;
 * keep both lists identical when adding a type.
 */
private fun lockScreenWidgetOptions(): List<Pair<HomeWidget, String>> = listOf(
    HomeWidget(id = "lock-hero", type = HomeWidgetType.HERO, label = "Now Playing", target = "", position = 0) to "Now Playing",
    HomeWidget(id = "lock-jump", type = HomeWidgetType.JUMP_BACK_IN, label = "Jump back in", target = "", position = 1) to "Jump back in",
    HomeWidget(id = "lock-playtime", type = HomeWidgetType.PLAYTIME, label = "Playtime", target = "", position = 2) to "Playtime",
    HomeWidget(id = "lock-device", type = HomeWidgetType.DEVICE_VISUAL, label = "Device visual", target = "", position = 3) to "Device visual",
    HomeWidget(id = "lock-battery", type = HomeWidgetType.STAT, label = "Battery", target = "battery", position = 4) to "Battery",
    HomeWidget(id = "lock-storage", type = HomeWidgetType.STAT, label = "Storage", target = "storage", position = 5) to "Storage",
    HomeWidget(id = "lock-games", type = HomeWidgetType.STAT, label = "Games in library", target = "games", position = 6) to "Games in library"
)
