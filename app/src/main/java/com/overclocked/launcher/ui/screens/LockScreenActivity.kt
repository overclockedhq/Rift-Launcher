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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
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
            val repository = remember { LauncherRepository(applicationContext) }
            val uiScale by repository.uiScale.collectAsState(initial = LauncherRepository.DEFAULT_UI_SCALE)
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides androidx.compose.ui.unit.Density(
                    density = baseDensity.density * uiScale,
                    fontScale = baseDensity.fontScale * uiScale,
                ),
            ) {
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
    val games by repository.scannedGames.collectAsState(initial = emptyList())
    val playtimeRaw by repository.playtime.collectAsState(initial = emptyMap())
    val appGameOverrides by repository.appGameOverrides.collectAsState(initial = emptyMap())
    val gameArtwork by repository.gameArtwork.collectAsState(initial = emptyMap())
    val batterySamples by repository.batterySamples.collectAsState(initial = emptyList())
    val lockWidgets by repository.lockScreenWidgets.collectAsState(initial = emptyList())
    val notifications by LauncherNotificationListener.notifications.collectAsState()
    var notificationsOn by remember {
        mutableStateOf(LauncherNotificationListener.isEnabled(context))
    }
    val privacySetting by repository.lockScreenPrivacy.collectAsState(initial = false)
    val reduceEffects by repository.reduceEffects.collectAsState(initial = false)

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
    var wifiLabel by remember { mutableStateOf<String?>(null) }
    androidx.compose.runtime.DisposableEffect(Unit) {
        val cm = context.getSystemService(android.net.ConnectivityManager::class.java)
        fun refresh() {
            wifiLabel = runCatching {
                val net = cm?.activeNetwork ?: return@runCatching null
                val caps = cm.getNetworkCapabilities(net) ?: return@runCatching null
                when {
                    caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                    caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile"
                    caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                    else -> null
                }
            }.getOrNull()
        }
        refresh()
        val callback = object : android.net.ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: android.net.Network) { refresh() }
            override fun onLost(network: android.net.Network) { refresh() }
            override fun onCapabilitiesChanged(network: android.net.Network, caps: android.net.NetworkCapabilities) { refresh() }
        }
        runCatching { cm?.registerDefaultNetworkCallback(callback) }
        onDispose { runCatching { cm?.unregisterNetworkCallback(callback) } }
    }
    val ochqState by com.overclocked.launcher.data.Ochq.state.collectAsState()
    val ochqCard by com.overclocked.launcher.data.Ochq.card.collectAsState()
    val ochqSocial by com.overclocked.launcher.data.Ochq.social.collectAsState()
    val gamerProfile by com.overclocked.launcher.data.GamerCardStore.profile.collectAsState()
    var gamerStats by remember { mutableStateOf(com.overclocked.launcher.data.GamerCardStats.Snapshot()) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { com.overclocked.launcher.data.Ochq.init(context) }
            runCatching { com.overclocked.launcher.data.GamerCardStore.init(context) }
            gamerStats = runCatching { com.overclocked.launcher.data.GamerCardStats.load(context) }
                .getOrDefault(com.overclocked.launcher.data.GamerCardStats.Snapshot())
        }
    }
    val radio by com.overclocked.launcher.data.RiftRadio.state.collectAsState()
    val nowPlaying = remember(radio) {
        val ready = radio as? com.overclocked.launcher.data.RiftRadio.State.Ready
        when {
            ready?.playing == true && ready.current != null -> LockNowPlaying(ready.current.title.ifBlank { "Rift Radio" }, true)
            else -> null
        }
    }
    val nexusGlance = remember(ochqState, ochqCard, ochqSocial, gamerProfile, gamerStats) {
        val signed = ochqState.linked
        val name = ochqCard?.displayName?.ifBlank { ochqCard?.username }
            ?: ochqState.username
            ?: gamerProfile.displayName.ifBlank { gamerStats.launcherUserName.ifBlank { "Player" } }
        val score = ochqCard?.riftScore ?: gamerStats.riftScore
        val friends = ochqSocial.friends
        val online = friends.count { it.online }.takeIf { friends.isNotEmpty() }
        val rank = if (ochqSocial.me != null && friends.isNotEmpty()) {
            val ranked = (listOf(ochqSocial.me!!) + friends).sortedByDescending { it.riftScore }
            ranked.indexOfFirst { it.username.equals(ochqSocial.me!!.username, true) }.takeIf { it >= 0 }?.plus(1)
        } else null
        val last = gamerStats.recent.firstOrNull()?.title
        LockNexusGlance(
            signedIn = signed,
            name = name ?: "Player",
            founder = ochqCard?.founder == true || ochqSocial.me?.founder == true,
            level = null,
            riftScore = score,
            friendsOnline = online,
            lastAchievement = last,
            rank = rank,
        )
    }
    val privacyPolicy = remember(privacySetting, now) { readLockPrivacyPolicy(context, privacySetting) }
    val visibleNotes = remember(notifications, privacyPolicy) { filterLockNotifications(notifications, privacyPolicy) }
    val hideContent = privacyPolicy.hidePrivateContent
    var appMeta by remember { mutableStateOf<Map<String, LockAppMeta>>(emptyMap()) }
    LaunchedEffect(visibleNotes) {
        appMeta = withContext(Dispatchers.IO) {
            visibleNotes.map { it.packageName }.distinct().associateWith { pkg ->
                val label = runCatching {
                    context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(pkg, 0)).toString()
                }.getOrDefault(pkg)
                val icon = runCatching {
                    drawableToBitmap(context.packageManager.getApplicationIcon(pkg))
                }.getOrNull()
                LockAppMeta(label, icon)
            }
        }
    }
    val reducedMotion = reduceEffects || runCatching {
        android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }.getOrDefault(false)
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                notificationsOn = LauncherNotificationListener.isEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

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
    var hideRequest by remember { mutableStateOf<com.overclocked.launcher.services.PostedNotification?>(null) }
    var clearRequest by remember { mutableStateOf(false) }
    fun revealAndFinish(afterUnlock: () -> Unit) {
        if (dismissing) return
        dismissing = true
        scope.launch {
            delay(600)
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

    var lockFocus by remember { mutableStateOf(LockFocus(LockFocusKind.UNLOCK)) }
    var expandedPackage by remember { mutableStateOf<String?>(null) }
    var showAllNotes by remember { mutableStateOf(false) }
    var tabWidgets by remember { mutableStateOf(false) }
    fun handleBack() {
        if (lockPickerOpen) {
            lockPickerOpen = false
            return
        }
        if (lockFocus.kind != LockFocusKind.UNLOCK) {
            lockFocus = LockFocus(LockFocusKind.UNLOCK)
            expandedPackage = null
            return
        }
        dismiss()
    }
    if (useBackHandler) {
        BackHandler { handleBack() }
    }
    // The overlay host routes Back / B here (no back dispatcher there).
    androidx.compose.runtime.DisposableEffect(lockPickerOpen, lockFocus) {
        LockScreenCoordinator.dismissRequest = { dismiss() }
        LockScreenCoordinator.backRequest = { handleBack() }
        LockScreenCoordinator.pickerOpen = lockPickerOpen
        LockScreenCoordinator.closePicker = { lockPickerOpen = false }
        onDispose {
            if (LockScreenCoordinator.dismissRequest != null) {
                LockScreenCoordinator.dismissRequest = null
            }
            LockScreenCoordinator.backRequest = null
            LockScreenCoordinator.closePicker = null
            LockScreenCoordinator.pickerOpen = false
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
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (event.key) {
                            Key.DirectionDown, Key.DirectionUp, Key.DirectionLeft, Key.DirectionRight -> {
                                lockFocus = moveLockFocus(
                                    lockFocus,
                                    event.key,
                                    visibleNotes,
                                    nexusGlance.signedIn,
                                    lockWidgets,
                                    tabWidgets,
                                    showAllNotes,
                                    expandedPackage,
                                    hideContent,
                                    notificationsOn,
                                )
                                if (lockFocus.kind == LockFocusKind.NOTE) {
                                    val note = visibleNotes.firstOrNull { noteKey(it) == lockFocus.noteKey }
                                    val group = note?.let { n -> groupLockNotifications(visibleNotes).firstOrNull { it.packageName == n.packageName } }
                                    expandedPackage = lockExpandedPackage(group, visibleNotes, expandedPackage, showAllNotes, hideContent)
                                } else if (lockFocus.kind != LockFocusKind.MORE) {
                                    expandedPackage = null
                                }
                                true
                            }
                            Key.Enter, Key.DirectionCenter, Key.ButtonA -> {
                                activateLockFocus(
                                    lockFocus, visibleNotes, recentGame, lockWidgets,
                                    onUnlock = { dismiss() },
                                    onOpenNote = { pkg -> dismiss { repository.launchApp(pkg) } },
                                    onLaunchGame = ::launchGame,
                                    onNexus = {
                                        dismiss {
                                            context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                        }
                                    },
                                    onNow = { dismiss { com.overclocked.launcher.data.RiftRadio.openSheet() } },
                                    onClear = { clearRequest = true },
                                    onMore = { showAllNotes = !showAllNotes; expandedPackage = null },
                                    onTab = { tabWidgets = it },
                                )
                                true
                            }
                            Key.Back, Key.Escape, Key.ButtonB -> { handleBack(); true }
                            Key.Spacebar -> { dismiss(); true }
                            Key.ButtonX -> {
                                if (lockFocus.kind == LockFocusKind.NOTE) {
                                    visibleNotes.firstOrNull { noteKey(it) == lockFocus.noteKey }?.let { note ->
                                        hideRequest = note
                                    }
                                }
                                true
                            }
                            Key.ButtonY -> { clearRequest = true; true }
                            Key.LeftBracket, Key.RightBracket -> {
                                if (lockWidgets.isNotEmpty()) tabWidgets = !tabWidgets
                                true
                            }
                            else -> false
                        }
                    }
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
                            },
                            onDragCancel = {
                                scope.launch { dragOffset.animateTo(0f, tween(200)) }
                            }
                        )
                    }
            ) {
                // Wallpaper, full screen, uncovered on the upper half.
                LockScreenBody(
                    homeBackground = homeBackground, now = now, clock24Hour = clock24Hour,
                    batteryLevel = batteryLevel, batteryCharging = batteryCharging,
                    notificationsOn = notificationsOn, notifications = visibleNotes,
                    lockWidgets = lockWidgets, games = games, playtime = playtime,
                    gameArtwork = gameArtwork, installedApps = installedApps,
                    batterySamples = batterySamples,
                    recentGame = recentGame, dragOffset = { dragOffset.value },
                    onLongPress = { lockPickerOpen = true },
                    onOpenNotification = { pkg -> dismiss { repository.launchApp(pkg) } },
                    onLaunchGame = ::launchGame, onDismiss = { dismiss() },
                    wifiLabel = wifiLabel,
                    privacy = hideContent,
                    nowPlaying = nowPlaying,
                    nexus = nexusGlance,
                    appMeta = appMeta,
                    unlocking = dismissing,
                    reducedMotion = reducedMotion,
                    focus = lockFocus,
                    expandedPackage = expandedPackage,
                    showAll = showAllNotes,
                    tabWidgets = tabWidgets,
                    onFocus = { next ->
                        lockFocus = next
                        if (next.kind == LockFocusKind.NOTE) {
                            val note = visibleNotes.firstOrNull { noteKey(it) == next.noteKey }
                            val group = note?.let { n -> groupLockNotifications(visibleNotes).firstOrNull { it.packageName == n.packageName } }
                            expandedPackage = lockExpandedPackage(group, visibleNotes, expandedPackage, showAllNotes, hideContent)
                        } else if (next.kind != LockFocusKind.MORE) {
                            expandedPackage = null
                        }
                    },
                    hideRequest = hideRequest,
                    clearRequest = clearRequest,
                    onClearAll = {
                        clearRequest = false
                        dismiss { LauncherNotificationListener.clearAllNotifications() }
                    },
                    onHideNote = { note ->
                        hideRequest = null
                        dismiss { LauncherNotificationListener.cancelNotification(note) }
                    },
                    onToggleAll = { showAllNotes = !showAllNotes; expandedPackage = null },
                    onToggleGroup = { pkg -> expandedPackage = if (expandedPackage == pkg) null else pkg },
                    onTab = { tabWidgets = it },
                    onOpenNexus = {
                        dismiss {
                            context.startActivity(
                                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                    onOpenNowPlaying = {
                        dismiss { com.overclocked.launcher.data.RiftRadio.openSheet() }
                    },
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
                "Which widgets appear on the lock screen. The wallpaper stays visible.",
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
 * The lock screen's visible layout, shared by the activity, the
 * accessibility overlay, and Paparazzi renders.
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
    recentGame: GameEntry?,
    dragOffset: () -> Float,
    onLongPress: () -> Unit,
    onOpenNotification: (String) -> Unit,
    onLaunchGame: (GameEntry) -> Unit,
    onDismiss: () -> Unit,
    previewBackground: androidx.compose.ui.graphics.painter.Painter? = null,
    previewHome: androidx.compose.ui.graphics.painter.Painter? = null,
    wifiLabel: String? = "Wi-Fi",
    privacy: Boolean = false,
    nowPlaying: LockNowPlaying? = null,
    nexus: LockNexusGlance = LockNexusGlance(false, "", false, null, 0, null, null, null),
    appMeta: Map<String, LockAppMeta> = emptyMap(),
    unlocking: Boolean = false,
    reducedMotion: Boolean = false,
    settled: Boolean = false,
    focus: LockFocus = LockFocus(LockFocusKind.UNLOCK),
    expandedPackage: String? = null,
    showAll: Boolean = false,
    tabWidgets: Boolean = false,
    onFocus: (LockFocus) -> Unit = {},
    onClearAll: () -> Unit = {},
    onHideNote: (com.overclocked.launcher.services.PostedNotification) -> Unit = {},
    onToggleAll: () -> Unit = {},
    onToggleGroup: (String) -> Unit = {},
    onTab: (Boolean) -> Unit = {},
    onOpenNexus: () -> Unit = {},
    onOpenNowPlaying: () -> Unit = {},
    unlockProgress: Float = 0f,
    previewElapsedMs: Float = -1f,
    previewUnlockMs: Float = -1f,
    previewTickMs: Float = -1f,
    previewArriveMs: Float = -1f,
    previewDismissMs: Float = -1f,
    previewExpandMs: Float = -1f,
    hideRequest: com.overclocked.launcher.services.PostedNotification? = null,
    clearRequest: Boolean = false,
) {
    LockScreenRedesign(
        homeBackground = homeBackground,
        now = now,
        clock24Hour = clock24Hour,
        batteryLevel = batteryLevel,
        batteryCharging = batteryCharging,
        wifiLabel = wifiLabel,
        notificationsOn = notificationsOn,
        notifications = notifications,
        privacy = privacy,
        lockWidgets = lockWidgets,
        games = games,
        playtime = playtime,
        gameArtwork = gameArtwork,
        installedApps = installedApps,
        batterySamples = batterySamples,
        recentGame = recentGame,
        nowPlaying = nowPlaying,
        nexus = nexus,
        appMeta = appMeta,
        dragOffset = dragOffset,
        unlocking = unlocking,
        reducedMotion = reducedMotion,
        settled = settled,
        focus = focus,
        expandedPackage = expandedPackage,
        showAll = showAll,
        tabWidgets = tabWidgets,
        nowMs = now.toEpochMs(),
        onLongPress = onLongPress,
        onFocus = onFocus,
        onOpenNotification = { note -> onOpenNotification(note.packageName) },
        onLaunchGame = onLaunchGame,
        onOpenNexus = onOpenNexus,
        onOpenNowPlaying = onOpenNowPlaying,
        onDismiss = onDismiss,
        onClearAll = onClearAll,
        onHideNote = onHideNote,
        previewArriveMs = previewArriveMs,
        previewDismissMs = previewDismissMs,
        previewExpandMs = previewExpandMs,
        hideRequest = hideRequest,
        clearRequest = clearRequest,
        onToggleAll = onToggleAll,
        onToggleGroup = onToggleGroup,
        onTab = onTab,
        widgetContent = { widget ->
            if (privacy) {
                Column {
                    Text("Hidden while locked", color = Color(0xFFF2F1F5), fontSize = 25.sp)
                    Text("Unlock to view details", color = Color(0xFFC5C3CD), fontSize = 21.sp)
                }
            } else {
                LockWidgetContent(
                    widget = widget,
                    games = games,
                    playtime = playtime,
                    gameArtwork = gameArtwork,
                    installedApps = installedApps,
                    batterySamples = batterySamples,
                    recentGame = recentGame,
                    onLaunchGame = onLaunchGame,
                )
            }
        },
        previewBackground = previewBackground,
        previewHome = previewHome,
        unlockProgress = unlockProgress,
        previewElapsedMs = previewElapsedMs,
        previewUnlockMs = previewUnlockMs,
        previewTickMs = previewTickMs,
    )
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
 * is at most 3 short rows); STAT values are one ellipsized line.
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
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = OverclockedColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${if (game.id.startsWith("app:")) "Android" else game.system.label} · Tap to play",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 17.sp),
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
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = OverclockedColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${if (game.id.startsWith("app:")) "Android" else game.system.label} · Tap to play",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 17.sp),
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
                        style = androidx.compose.ui.text.TextStyle(fontSize = 18.sp),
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
                                style = androidx.compose.ui.text.TextStyle(fontSize = 18.sp),
                                color = OverclockedColors.TextPrimary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = formatPlaytime(entry.totalMinutes),
                                style = androidx.compose.ui.text.TextStyle(fontSize = 18.sp),
                                color = LocalAccentColor.current
                            )
                        }
                    }
                }
            }
        }
        HomeWidgetType.STAT -> {
            Column {
                Kicker(
                    when (widget.target) {
                        "storage" -> "Storage"
                        else -> "Games"
                    }
                )
                Text(
                    text = when (widget.target) {
                        "storage" -> storageSummary()
                        else -> "${games.size} in library"
                    },
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 21.sp,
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
                if (widget.target == "games" && games.isEmpty()) {
                    Text(
                        text = "Link a ROM folder",
                        style = androidx.compose.ui.text.TextStyle(fontSize = 17.sp),
                        color = OverclockedColors.TextMuted
                    )
                }
            }
        }
        // Dec 19, 2026: Battery Forecast is the only battery
        // widget, lock screen included — level plus the same
        // hours-left estimate the home forecast derives from
        // the recorded samples.
        HomeWidgetType.BATTERY_FORECAST -> {
            val batteryLevel = batteryPercent(context)
            val batteryCharging = isBatteryCharging(context)
            val hoursLeft =
                if (!batteryCharging && batteryLevel >= 0) {
                    estimateBatteryHoursLeft(batterySamples, batteryLevel)
                } else null
            Column {
                Kicker("Battery forecast")
                Text(
                    text = "$batteryLevel%",
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = OverclockedColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtext = when {
                    batteryCharging -> "Charging"
                    hoursLeft != null -> "≈ %.1f h left at this draw".format(hoursLeft)
                    else -> "Learning your drain…"
                }
                Text(
                    text = subtext,
                    style = androidx.compose.ui.text.TextStyle(fontSize = 17.sp),
                    color = OverclockedColors.TextMuted
                )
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
 * six entries, with the same ids / labels / targets, as the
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
    HomeWidget(id = "lock-battery", type = HomeWidgetType.BATTERY_FORECAST, label = "Battery forecast", target = "", position = 3) to "Battery forecast",
    HomeWidget(id = "lock-storage", type = HomeWidgetType.STAT, label = "Storage", target = "storage", position = 4) to "Storage",
    HomeWidget(id = "lock-games", type = HomeWidgetType.STAT, label = "Games in library", target = "games", position = 5) to "Games in library"
)
