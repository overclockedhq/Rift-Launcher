package com.overclocked.launcher.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.overclocked.launcher.controlcenter.RiftBodyFont
import com.overclocked.launcher.controlcenter.RiftMonoFont
import com.overclocked.launcher.controlcenter.RiftTitleFont
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.HomeWidget
import com.overclocked.launcher.services.PostedNotification
import com.overclocked.launcher.ui.components.HomeBackgroundLayer
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.clickable
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

internal val LockEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
internal val LockUnlockEase = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
internal val LockBg = Color(0xFF121116)
internal val LockText = Color(0xFFF2F1F5)
internal val LockMuted = Color(0xFF8F8D99)
internal val LockSoft = Color(0xFFC5C3CD)
internal val LockCyan = Color(0xFF22D3EE)
internal val LockHair = Color.White.copy(alpha = 0.08f)

internal data class LockNexusGlance(
    val signedIn: Boolean,
    val name: String,
    val founder: Boolean,
    val level: Int?,
    val riftScore: Int,
    val friendsOnline: Int?,
    val lastAchievement: String?,
    val rank: Int?,
)

internal data class LockNowPlaying(
    val title: String,
    val playing: Boolean,
)

internal enum class LockFocusKind { UNLOCK, NEXUS, LAST, NOW, NOTE, MORE, CLEAR, TAB_NOTES, TAB_WIDGETS, WIDGET }

internal data class LockFocus(
    val kind: LockFocusKind,
    val noteKey: String = "",
    val widgetId: String = "",
)

internal data class LockAppMeta(
    val label: String,
    val icon: Bitmap?,
)

@Composable
internal fun BoxScope.LockScreenRedesign(
    homeBackground: com.overclocked.launcher.data.HomeBackground,
    now: LocalDateTime,
    clock24Hour: Boolean,
    batteryLevel: Int,
    batteryCharging: Boolean,
    wifiLabel: String?,
    notificationsOn: Boolean,
    notifications: List<PostedNotification>,
    privacy: Boolean,
    lockWidgets: List<HomeWidget>,
    games: List<GameEntry>,
    playtime: Map<String, com.overclocked.launcher.data.PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    installedApps: List<com.overclocked.launcher.data.InstalledApp>,
    batterySamples: List<com.overclocked.launcher.data.BatterySample>,
    recentGame: GameEntry?,
    nowPlaying: LockNowPlaying?,
    nexus: LockNexusGlance,
    appMeta: Map<String, LockAppMeta>,
    dragOffset: () -> Float,
    unlocking: Boolean,
    reducedMotion: Boolean,
    settled: Boolean,
    focus: LockFocus,
    expandedPackage: String?,
    showAll: Boolean,
    tabWidgets: Boolean,
    nowMs: Long,
    onLongPress: () -> Unit,
    onFocus: (LockFocus) -> Unit,
    onOpenNotification: (PostedNotification) -> Unit,
    onLaunchGame: (GameEntry) -> Unit,
    onOpenNexus: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onDismiss: () -> Unit,
    onClearAll: () -> Unit,
    onHideNote: (PostedNotification) -> Unit,
    onToggleAll: () -> Unit,
    onToggleGroup: (String) -> Unit,
    onTab: (Boolean) -> Unit,
    widgetContent: @Composable (HomeWidget) -> Unit,
    previewBackground: androidx.compose.ui.graphics.painter.Painter? = null,
    previewHome: androidx.compose.ui.graphics.painter.Painter? = null,
    unlockProgress: Float = if (unlocking) 1f else 0f,
) {
    val accent = LocalAccentColor.current
    val density = LocalDensity.current
    val policyHide = privacy
    val groups = remember(notifications) { groupLockNotifications(notifications) }
    val visible = remember(groups, expandedPackage, showAll, policyHide) {
        visibleLockNotifications(groups, expandedPackage, showAll, policyHide)
    }
    val signedIn = nexus.signedIn
    var wake by remember { mutableStateOf(if (settled || reducedMotion) 1f else 0f) }
    LaunchedEffect(settled, reducedMotion) {
        if (settled) {
            wake = 1f
        } else if (reducedMotion) {
            wake = 0f
            delay(16)
            wake = 1f
        } else {
            wake = 0f
            delay(16)
            wake = 1f
        }
    }
    val wakeMs = if (reducedMotion) 150 else 1000
    val wakeT by animateFloatAsState(
        targetValue = wake,
        animationSpec = tween(wakeMs, easing = LockEase),
        label = "wake",
    )
    val unlockT by animateFloatAsState(
        targetValue = unlockProgress.coerceIn(0f, 1f),
        animationSpec = tween(if (reducedMotion) 160 else 520, easing = LockUnlockEase),
        label = "unlock",
    )
    val wallUnlockT by animateFloatAsState(
        targetValue = unlockProgress.coerceIn(0f, 1f),
        animationSpec = tween(if (reducedMotion) 160 else 560, delayMillis = if (reducedMotion) 0 else 40, easing = LockUnlockEase),
        label = "wallUnlock",
    )
    val barStretch by animateFloatAsState(
        targetValue = when {
            unlocking || unlockProgress > 0f -> 3.6f
            dragOffset() < 0f -> 1f + min(1f, -dragOffset() / 140f) * 1.2f
            else -> 1f
        },
        animationSpec = tween(if (unlocking) 480 else 200, easing = LockEase),
        label = "bar",
    )

    val breathe = rememberInfiniteTransition(label = "wall")
    val wallPhase by breathe.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(18_000, easing = LinearEasing), RepeatMode.Reverse),
        label = "breathe",
    )
    val orbit by breathe.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(12_000, easing = LinearEasing), RepeatMode.Restart),
        label = "orbit",
    )
    val twinkle by breathe.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(3600, easing = LockEase), RepeatMode.Reverse),
        label = "twinkle",
    )
    val shimmer by breathe.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(5000, easing = LockEase), RepeatMode.Restart),
        label = "shimmer",
    )
    val bob by breathe.animateFloat(
        initialValue = 0f,
        targetValue = -3f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LockEase), RepeatMode.Reverse),
        label = "bob",
    )
    val wave by breathe.animateFloat(
        initialValue = 6f,
        targetValue = 23f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LockEase), RepeatMode.Reverse),
        label = "wave",
    )

    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().navigationBarsPadding()) {
        val scale = min(maxWidth.value / 1920f, maxHeight.value / 1080f)
        androidx.compose.runtime.CompositionLocalProvider(
            LocalDensity provides androidx.compose.ui.unit.Density(density.density * scale, density.fontScale)
        ) {
        Box(
            Modifier
                .size(1920.dp, 1080.dp)
                .align(Alignment.TopStart)
        ) {
            val wallScale = if (reducedMotion) 1f else 1.015f + 0.05f * wallPhase
            val wallTx = if (reducedMotion) 0f else -8f + 20f * wallPhase
            val wallTy = if (reducedMotion) 0f else 3f - 11f * wallPhase + dragOffset() * 0.08f
            if (previewHome != null) {
                Image(
                    previewHome,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = 1f - wallUnlockT
                        scaleX = wallScale
                        scaleY = wallScale
                        translationX = wallTx
                        translationY = wallTy
                    }
            ) {
                HomeBackgroundLayer(
                    background = homeBackground,
                    modifier = Modifier.fillMaxSize(),
                    previewImage = previewBackground,
                    readabilityVeil = false,
                )
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0f to LockBg.copy(alpha = 0.28f),
                            0.40f to LockBg.copy(alpha = 0.16f),
                            0.46f to LockBg.copy(alpha = 0.08f),
                            0.52f to LockBg.copy(alpha = 0.58f),
                            0.65f to LockBg.copy(alpha = 0.80f),
                            1f to LockBg.copy(alpha = 0.88f),
                        )
                    )
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(LockBg.copy(alpha = 0.53f), LockBg.copy(alpha = 0.30f), Color.Transparent),
                            center = Offset(0.23f * 1920f, 0.57f * 1080f),
                            radius = 0.48f * 1920f,
                        )
                    )
                    .background(
                        Brush.verticalGradient(
                            0f to LockBg.copy(alpha = 0.70f),
                            0.14f to LockBg.copy(alpha = 0.12f),
                            0.25f to Color.Transparent,
                            0.43f to LockBg.copy(alpha = 0.28f),
                            0.65f to LockBg.copy(alpha = 0.53f),
                            0.94f to LockBg.copy(alpha = 0.91f),
                            1f to LockBg.copy(alpha = 0.96f),
                        )
                    )
            )

            val contentLift = dragOffset() + (-180f * density.density * unlockT)
            val contentAlpha = (1f - unlockT) * if (reducedMotion) wakeT else 1f
            Box(
                Modifier
                    .fillMaxSize()
                    .offset { IntOffset(0, contentLift.roundToInt()) }
                    .graphicsLayer { alpha = contentAlpha }
                    .pointerInput(Unit) { detectTapGestures(onLongPress = { onLongPress() }) }
            ) {
                LockStatusStrip(
                    wifiLabel = wifiLabel,
                    batteryLevel = batteryLevel,
                    batteryCharging = batteryCharging,
                    accent = accent,
                    appear = stage(wakeT, 0, 360, reducedMotion),
                )
                LockLeftColumn(
                    now = now,
                    clock24Hour = clock24Hour,
                    signedIn = signedIn,
                    nexus = nexus,
                    privacy = privacy,
                    focus = focus,
                    reducedMotion = reducedMotion,
                    orbit = if (reducedMotion) 0f else orbit,
                    twinkle = if (reducedMotion) 0.7f else twinkle,
                    shimmer = if (reducedMotion) 0.5f else shimmer,
                    dateAppear = stage(wakeT, 60, 420, reducedMotion),
                    clockAppear = stage(wakeT, 80, 620, reducedMotion),
                    nexusAppear = stage(wakeT, 260, 460, reducedMotion),
                    onFocus = onFocus,
                    onOpenNexus = onOpenNexus,
                )
                LockActivityRow(
                    signedIn = signedIn,
                    recentGame = recentGame,
                    nowPlaying = nowPlaying,
                    privacy = privacy,
                    focus = focus,
                    accent = accent,
                    wave = if (reducedMotion) 14f else wave,
                    appear = stage(wakeT, 400, 420, reducedMotion),
                    onFocus = onFocus,
                    onLaunchGame = onLaunchGame,
                    onOpenNowPlaying = onOpenNowPlaying,
                )
                LockNotificationCenter(
                    notificationsOn = notificationsOn,
                    groups = groups,
                    visible = visible,
                    privacy = privacy,
                    focus = focus,
                    expandedPackage = expandedPackage,
                    showAll = showAll,
                    tabWidgets = tabWidgets,
                    lockWidgets = lockWidgets,
                    appMeta = appMeta,
                    nowMs = nowMs,
                    accent = accent,
                    reducedMotion = reducedMotion,
                    wakeT = wakeT,
                    headingAppear = stage(wakeT, 160, 360, reducedMotion),
                    onFocus = onFocus,
                    onOpenNotification = onOpenNotification,
                    onClearAll = onClearAll,
                    onToggleAll = onToggleAll,
                    onToggleGroup = onToggleGroup,
                    onTab = onTab,
                    widgetContent = widgetContent,
                )
                LockFooter(
                    focus = focus,
                    accent = accent,
                    barStretch = barStretch,
                    bob = if (reducedMotion) 0f else bob,
                    appear = stage(wakeT, 300, 400, reducedMotion),
                    onFocus = onFocus,
                    onDismiss = onDismiss,
                )
            }
            if (!settled && !reducedMotion) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0xFF09080C).copy(alpha = 0.88f * (1f - wakeT)))
                )
            }
        }
        }
    }
}

private fun stage(wakeT: Float, delayMs: Int, durationMs: Int, reduced: Boolean): Float {
    if (reduced) return wakeT
    val start = delayMs / 1000f
    val dur = durationMs / 1000f
    return ((wakeT * 1f - start) / dur).coerceIn(0f, 1f)
}

@Composable
private fun LockStatusStrip(
    wifiLabel: String?,
    batteryLevel: Int,
    batteryCharging: Boolean,
    accent: Color,
    appear: Float,
) {
    Row(
        Modifier
            .offset(96.dp, 38.dp)
            .width(1728.dp)
            .height(66.dp)
            .graphicsLayer {
                alpha = appear
                translationY = (1f - appear) * -10f
            }
            .drawBehind {
                drawLine(Color.White.copy(alpha = 0.13f), Offset(0f, size.height), Offset(size.width, size.height), 1f)
            },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LockStrokeIcon(LockIcon.LOCK, 19.dp, LockText)
            Text("RIFT", style = monoStyle(15f, 500, LockText, 0.12f))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(26.dp)) {
            if (!wifiLabel.isNullOrBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LockStrokeIcon(LockIcon.WIFI, 24.dp, LockText)
                    Text(wifiLabel, style = sansStyle(20f, 500, LockText))
                }
            }
            if (!wifiLabel.isNullOrBlank() && batteryLevel >= 0) {
                Box(Modifier.width(1.dp).height(22.dp).background(Color.White.copy(alpha = 0.18f)))
            }
            if (batteryLevel >= 0) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (batteryCharging) LockStrokeIcon(LockIcon.BOLT, 26.dp, accent)
                    else LockStrokeIcon(LockIcon.BATTERY, 26.dp, LockText)
                    Text(
                        if (batteryCharging) "$batteryLevel% · Charging" else "$batteryLevel%",
                        style = sansStyle(20f, 600, accent),
                    )
                }
            }
        }
    }
}

@Composable
private fun LockLeftColumn(
    now: LocalDateTime,
    clock24Hour: Boolean,
    signedIn: Boolean,
    nexus: LockNexusGlance,
    privacy: Boolean,
    focus: LockFocus,
    reducedMotion: Boolean,
    orbit: Float,
    twinkle: Float,
    shimmer: Float,
    dateAppear: Float,
    clockAppear: Float,
    nexusAppear: Float,
    onFocus: (LockFocus) -> Unit,
    onOpenNexus: () -> Unit,
) {
    val top = if (signedIn) 326.dp else 376.dp
    Column(Modifier.offset(96.dp, top).width(716.dp)) {
        Text(
            now.format(DateTimeFormatter.ofPattern("EEEE, MMMM d")),
            style = titleStyle(34f, 500, LockText).copy(letterSpacing = (-0.51f).sp, lineHeight = 42.sp, shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.6f), blurRadius = 18f)),
            modifier = Modifier.graphicsLayer {
                alpha = dateAppear
                translationY = (1f - dateAppear) * 16f
            },
        )
        Spacer(Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier
                .offset((-8).dp, 0.dp)
                .height(224.dp)
                .graphicsLayer {
                    alpha = clockAppear
                    translationY = (1f - clockAppear) * 28f
                    val s = 1.045f - 0.045f * clockAppear
                    scaleX = s
                    scaleY = s
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                },
        ) {
            val clock = if (clock24Hour) now.format(DateTimeFormatter.ofPattern("HH:mm"))
            else now.format(DateTimeFormatter.ofPattern("h:mm"))
            LockClockDigits(clock, reducedMotion)
            if (!clock24Hour) {
                Text(
                    now.format(DateTimeFormatter.ofPattern("a")),
                    style = titleStyle(36f, 500, LocalAccentColor.current),
                    modifier = Modifier.padding(start = 22.dp, bottom = 27.dp),
                )
            }
        }
        if (signedIn) {
            Spacer(Modifier.height(48.dp))
            LockNexusOrbit(
                nexus = nexus,
                privacy = privacy,
                focused = focus.kind == LockFocusKind.NEXUS,
                orbit = orbit,
                twinkle = twinkle,
                shimmer = shimmer,
                appear = nexusAppear,
                onClick = {
                    onFocus(LockFocus(LockFocusKind.NEXUS))
                    onOpenNexus()
                },
            )
        }
    }
}

@Composable
private fun LockClockDigits(clock: String, reducedMotion: Boolean) {
    var previous by remember { mutableStateOf(clock) }
    LaunchedEffect(clock) {
        if (clock != previous) {
            delay(if (reducedMotion) 150 else 420)
            previous = clock
        }
    }
    Row {
        clock.forEachIndexed { index, ch ->
            val changed = previous.getOrNull(index) != ch && previous.length == clock.length && !reducedMotion
            Box(
                Modifier
                    .height(224.dp)
                    .padding(horizontal = 1.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (changed) {
                    Text(
                        previous[index].toString(),
                        style = titleStyle(236f, 500, if (ch == ':') LockText.copy(alpha = 0.72f) else LockText)
                            .copy(letterSpacing = (-15.34f).sp, lineHeight = 224.sp),
                        modifier = Modifier.graphicsLayer { translationY = -40f; alpha = 0.2f },
                    )
                }
                Text(
                    ch.toString(),
                    style = titleStyle(236f, 500, if (ch == ':') LockText.copy(alpha = 0.72f) else LockText)
                        .copy(letterSpacing = (-15.34f).sp, lineHeight = 224.sp, shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.45f), blurRadius = 36f)),
                    modifier = if (ch == ':') Modifier.offset(y = (-12).dp) else Modifier,
                )
            }
        }
    }
}

@Composable
private fun LockNexusOrbit(
    nexus: LockNexusGlance,
    privacy: Boolean,
    focused: Boolean,
    orbit: Float,
    twinkle: Float,
    shimmer: Float,
    appear: Float,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .width(716.dp)
            .height(176.dp)
            .graphicsLayer {
                alpha = appear
                translationY = (1f - appear) * 18f
            }
            .background(
                if (focused) Brush.horizontalGradient(listOf(LockCyan.copy(alpha = 0.12f), Color.Transparent))
                else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
            )
            .clickable(onClick = onClick)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFF050D14).copy(alpha = 0.88f), Color(0xFF050D14).copy(alpha = 0.48f), Color.Transparent),
                        center = Offset(size.width * 0.08f, size.height * 0.48f),
                        radius = size.width * 0.42f,
                    ),
                    radius = size.width * 0.42f,
                    center = Offset(size.width * 0.08f, size.height * 0.48f),
                )
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val ux = size.width / 716f
            val uy = size.height / 176f
            val stars = listOf(
                Offset(548f, 30f) to 1.6f, Offset(566f, 145f) to 1.2f, Offset(510f, 15f) to 1f,
                Offset(701f, 19f) to 1.3f, Offset(582f, 72f) to 0.9f, Offset(12f, 18f) to 1f, Offset(700f, 143f) to 1.1f,
            )
            stars.forEach { (p, r) ->
                drawCircle(Color(0xFF67E8F9).copy(alpha = twinkle), r * ux, Offset(p.x * ux, p.y * uy))
            }
            drawLine(Color(0xFF67E8F9).copy(alpha = 0.55f), Offset(548f * ux, 24f * uy), Offset(548f * ux, 36f * uy), 1.4f * ux)
            drawLine(Color(0xFF67E8F9).copy(alpha = 0.55f), Offset(542f * ux, 30f * uy), Offset(554f * ux, 30f * uy), 1.4f * ux)
            drawLine(LockCyan.copy(alpha = 0.20f), Offset(0f, 18f * uy), Offset(550f * ux, 21f * uy), 1.2f * ux)
            drawLine(LockCyan.copy(alpha = 0.08f), Offset(566f * ux, 18f * uy), Offset(716f * ux, 18f * uy), 1.2f * ux)
        }
        Row(
            Modifier.fillMaxSize().padding(start = 0.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Box(Modifier.size(100.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val u = size.minDimension / 100f
                    rotate(-32f, Offset(size.width / 2f, size.height / 2f)) {
                        drawOval(
                            LockCyan.copy(alpha = 0.38f),
                            topLeft = Offset(1f * u, 11f * u),
                            size = Size(98f * u, 78f * u),
                            style = Stroke(1.4f * u),
                        )
                    }
                    drawCircle(LockCyan.copy(alpha = 0.12f), 37f * u, Offset(50f * u, 50f * u), style = Stroke(1.2f * u))
                    rotate(orbit, Offset(50f * u, 50f * u)) {
                        drawCircle(Color(0xFFA5F3FC), 3f * u, Offset(89f * u, 27f * u))
                        drawCircle(LockCyan, 2f * u, Offset(12f * u, 74f * u))
                    }
                    drawNexusX(LockCyan, Offset(23f * u, 23f * u), 54f * u)
                }
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("NEXUS", style = monoStyle(14f, 500, LockCyan, 0.14f))
                    if (!privacy && nexus.founder) {
                        Box(Modifier.width(1.dp).height(14.dp).background(LockCyan.copy(alpha = 0.35f)))
                        Text("FOUNDER", style = monoStyle(14f, 500, Color(0xFFB9E8EF), 0.10f))
                    }
                }
                Spacer(Modifier.height(9.dp))
                Text(
                    if (privacy) "Private profile" else nexus.name,
                    style = titleStyle(32f, 500, LockText).copy(letterSpacing = (-0.8f).sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(9.dp))
                if (privacy) {
                    Text("Unlock to view Nexus activity", style = sansStyle(18f, 500, LockSoft))
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                        if (nexus.level != null) {
                            Text("Level ", style = sansStyle(18f, 500, LockSoft))
                            Text("${nexus.level}", style = sansStyle(18f, 600, LockText))
                            Box(Modifier.width(1.dp).height(15.dp).background(Color.White.copy(alpha = 0.18f)))
                        }
                        Text("${"%,d".format(nexus.riftScore)}", style = sansStyle(18f, 600, LockText))
                        Text(" Rift Score", style = sansStyle(18f, 500, LockSoft))
                    }
                    val live = when {
                        nexus.friendsOnline != null -> "${nexus.friendsOnline} friends online"
                        !nexus.lastAchievement.isNullOrBlank() -> nexus.lastAchievement
                        else -> null
                    }
                    if (live != null) {
                        Spacer(Modifier.height(9.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            Box(Modifier.size(7.dp).background(LockCyan, CircleShape))
                            Text(live, style = sansStyle(17f, 500, LockSoft))
                        }
                    }
                }
            }
            if (!privacy && nexus.rank != null) {
                Column(Modifier.width(126.dp), horizontalAlignment = Alignment.End) {
                    val shine = Color(0xFFECFEFF)
                    Text(
                        "#${nexus.rank}",
                        style = titleStyle(94f, 500, LockCyan).copy(
                            letterSpacing = (-6.5f).sp,
                            brush = Brush.horizontalGradient(
                                0f to LockCyan,
                                (0.40f + 0.2f * shimmer).coerceIn(0f, 1f) to LockCyan,
                                (0.50f + 0.2f * shimmer).coerceIn(0f, 1f) to shine,
                                (0.60f + 0.2f * shimmer).coerceIn(0f, 1f) to LockCyan,
                                1f to LockCyan,
                            ),
                        ),
                    )
                    Text("NEXUS RANK", style = monoStyle(13f, 500, Color(0xFFB9E8EF), 0.10f))
                }
            }
        }
    }
}

@Composable
private fun LockActivityRow(
    signedIn: Boolean,
    recentGame: GameEntry?,
    nowPlaying: LockNowPlaying?,
    privacy: Boolean,
    focus: LockFocus,
    accent: Color,
    wave: Float,
    appear: Float,
    onFocus: (LockFocus) -> Unit,
    onLaunchGame: (GameEntry) -> Unit,
    onOpenNowPlaying: () -> Unit,
) {
    if (recentGame == null && nowPlaying == null) return
    val top = if (signedIn) 837.dp else 655.dp
    Row(
        Modifier
            .offset(96.dp, top)
            .width(716.dp)
            .graphicsLayer {
                alpha = appear
                translationY = (1f - appear) * 16f
            }
            .drawBehind {
                drawLine(Color.White.copy(alpha = 0.14f), Offset(0f, 0f), Offset(size.width, 0f), 1f)
            },
    ) {
        if (recentGame != null) {
            Row(
                Modifier
                    .weight(1f)
                    .padding(top = 22.dp)
                    .background(
                        if (focus.kind == LockFocusKind.LAST) Brush.verticalGradient(listOf(accent.copy(alpha = 0.16f), Color.Transparent))
                        else Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                    )
                    .clickable {
                        onFocus(LockFocus(LockFocusKind.LAST))
                        onLaunchGame(recentGame)
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                LockStrokeIcon(LockIcon.GAME, 22.dp, LockSoft)
                Column {
                    Text("LAST PLAYED", style = monoStyle(13f, 500, Color(0xFFB4B1BF), 0.09f))
                    Spacer(Modifier.height(5.dp))
                    Text(
                        if (privacy) "Hidden while locked" else recentGame.title,
                        style = sansStyle(21f, 500, LockText),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (nowPlaying != null) {
            Row(
                Modifier
                    .weight(1f)
                    .padding(top = 22.dp, start = 28.dp)
                    .drawBehind {
                        drawLine(LockHair, Offset(0f, 0f), Offset(0f, size.height), 1f)
                    }
                    .background(
                        if (focus.kind == LockFocusKind.NOW) Brush.verticalGradient(listOf(accent.copy(alpha = 0.16f), Color.Transparent))
                        else Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                    )
                    .clickable {
                        onFocus(LockFocus(LockFocusKind.NOW))
                        onOpenNowPlaying()
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(Modifier.height(24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    listOf(0f, 0.33f, 0.66f, 0.16f).forEachIndexed { i, shift ->
                        val h = 6f + (wave - 6f) * ((i + shift) % 1f).let { if (it < 0.5f) it * 2f else (1f - it) * 2f }
                        Box(Modifier.width(3.dp).height(h.dp).background(accent))
                    }
                }
                Column {
                    Text("NOW PLAYING", style = monoStyle(13f, 500, Color(0xFFB4B1BF), 0.09f))
                    Spacer(Modifier.height(5.dp))
                    Text(
                        if (privacy) "Hidden while locked" else nowPlaying.title,
                        style = sansStyle(21f, 500, LockText),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun LockNotificationCenter(
    notificationsOn: Boolean,
    groups: List<LockNoteGroup>,
    visible: LockVisibleNotes,
    privacy: Boolean,
    focus: LockFocus,
    expandedPackage: String?,
    showAll: Boolean,
    tabWidgets: Boolean,
    lockWidgets: List<HomeWidget>,
    appMeta: Map<String, LockAppMeta>,
    nowMs: Long,
    accent: Color,
    reducedMotion: Boolean,
    wakeT: Float,
    headingAppear: Float,
    onFocus: (LockFocus) -> Unit,
    onOpenNotification: (PostedNotification) -> Unit,
    onClearAll: () -> Unit,
    onToggleAll: () -> Unit,
    onToggleGroup: (String) -> Unit,
    onTab: (Boolean) -> Unit,
    widgetContent: @Composable (HomeWidget) -> Unit,
) {
    val total = if (notificationsOn) groups.sumOf { it.notes.size } else 0
    Column(
        Modifier
            .offset(958.dp, 139.dp)
            .width(866.dp)
            .height(824.dp)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = headingAppear
                    translationX = (1f - headingAppear) * 28f
                }
                .padding(bottom = 22.dp)
                .drawBehind {
                    drawLine(Color.White.copy(alpha = 0.16f), Offset(0f, size.height), Offset(size.width, size.height), 1f)
                },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("Notifications", style = titleStyle(42f, 500, LockText).copy(letterSpacing = (-1.47f).sp, lineHeight = 48.sp))
                    Text("$total", style = monoStyle(18f, 500, accent))
                }
                if (lockWidgets.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                        Text(
                            "Notifications",
                            style = sansStyle(19f, 500, if (!tabWidgets) LockText else LockSoft),
                            modifier = Modifier
                                .clickable {
                                    onFocus(LockFocus(LockFocusKind.TAB_NOTES))
                                    onTab(false)
                                }
                                .drawBehind {
                                    if (!tabWidgets) drawLine(accent, Offset(0f, size.height), Offset(size.width, size.height), 3f)
                                }
                                .padding(bottom = 8.dp),
                        )
                        Text(
                            "Widgets",
                            style = sansStyle(19f, 500, if (tabWidgets) LockText else LockSoft),
                            modifier = Modifier
                                .clickable {
                                    onFocus(LockFocus(LockFocusKind.TAB_WIDGETS))
                                    onTab(true)
                                }
                                .drawBehind {
                                    if (tabWidgets) drawLine(accent, Offset(0f, size.height), Offset(size.width, size.height), 3f)
                                }
                                .padding(bottom = 8.dp),
                        )
                    }
                }
            }
            if (total > 0 && !tabWidgets) {
                Text(
                    "Clear all",
                    style = sansStyle(20f, 600, accent),
                    modifier = Modifier
                        .clickable {
                            onFocus(LockFocus(LockFocusKind.CLEAR))
                            onClearAll()
                        }
                        .padding(top = 12.dp, bottom = 6.dp),
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp).height(37.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val summary = when {
                tabWidgets -> "YOUR WIDGETS"
                !notificationsOn || total == 0 -> ""
                privacy -> "PRIVATE VIEW"
                else -> "${groups.size} ${if (groups.size == 1) "APP" else "APPS"} · NEWEST FIRST"
            }
            Text(summary, style = monoStyle(13f, 500, Color(0xFFB4B1BF), 0.09f))
            if (privacy && total > 0 && !tabWidgets) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LockStrokeIcon(LockIcon.LOCK, 16.dp, LockText)
                    Text("Content hidden while locked", style = sansStyle(16f, 500, LockText))
                }
            }
        }
        val listState = rememberLazyListState()
        if (tabWidgets) {
            LazyColumn(Modifier.weight(1f), state = listState) {
                items(lockWidgets, key = { it.id }) { widget ->
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .drawBehind { drawLine(Color.White.copy(alpha = 0.10f), Offset(0f, size.height), Offset(size.width, size.height), 1f) }
                            .padding(horizontal = 18.dp, vertical = 14.dp)
                    ) { widgetContent(widget) }
                }
            }
        } else if (!notificationsOn) {
            LockEmptyState(
                title = "Notification access is off",
                body = "Unlock your handheld to allow notification access in Rift.",
                check = false,
                accent = accent,
                reducedMotion = reducedMotion,
            )
        } else if (total == 0) {
            LockEmptyState(
                title = "You're all caught up",
                body = "New notifications will appear here.",
                check = true,
                accent = accent,
                reducedMotion = reducedMotion,
            )
        } else {
            LazyColumn(Modifier.weight(1f, fill = false), state = listState) {
                items(visible.groups, key = { it.group.packageName }) { item ->
                    val index = visible.groups.indexOf(item)
                    val appear = stage(wakeT, 240 + index * 75, 420, reducedMotion)
                    LockGroupBlock(
                        item = item,
                        privacy = privacy,
                        focusedKey = if (focus.kind == LockFocusKind.NOTE) focus.noteKey else "",
                        expanded = expandedPackage == item.group.packageName || (showAll && item.group.notes.size > 1),
                        compact = expandedPackage != null && !showAll,
                        meta = appMeta[item.group.packageName],
                        nowMs = nowMs,
                        accent = accent,
                        appear = appear,
                        onFocus = onFocus,
                        onOpenNotification = onOpenNotification,
                        onToggleGroup = onToggleGroup,
                    )
                }
            }
            if (visible.hiddenCount > 0 || showAll) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(53.dp)
                        .background(
                            if (focus.kind == LockFocusKind.MORE) Brush.horizontalGradient(listOf(accent.copy(alpha = 0.17f), Color.Transparent))
                            else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                        )
                        .clickable {
                            onFocus(LockFocus(LockFocusKind.MORE))
                            onToggleAll()
                        }
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (showAll) "Show fewer" else "+${visible.hiddenCount} more", style = sansStyle(19f, 600, accent))
                    if (!showAll) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Show all notifications", style = sansStyle(17f, 400, Color(0xFFB4B1BF)))
                            LockStrokeIcon(LockIcon.DOWN, 20.dp, Color(0xFFB4B1BF))
                        }
                    } else {
                        LockStrokeIcon(LockIcon.UP, 20.dp, accent)
                    }
                }
            }
        }
    }
}

@Composable
private fun LockGroupBlock(
    item: LockVisibleGroup,
    privacy: Boolean,
    focusedKey: String,
    expanded: Boolean,
    compact: Boolean,
    meta: LockAppMeta?,
    nowMs: Long,
    accent: Color,
    appear: Float,
    onFocus: (LockFocus) -> Unit,
    onOpenNotification: (PostedNotification) -> Unit,
    onToggleGroup: (String) -> Unit,
) {
    val groupFocused = item.shown.any { noteKey(it) == focusedKey } ||
        item.group.notes.any { noteKey(it) == focusedKey }
    val multi = item.group.notes.size > 1
    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = appear
                translationX = (1f - appear) * 42f
            }
            .background(
                if (groupFocused) Brush.horizontalGradient(listOf(accent.copy(alpha = 0.21f), Color.Transparent))
                else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
            )
            .drawBehind {
                drawLine(Color.White.copy(alpha = 0.10f), Offset(0f, size.height), Offset(size.width, size.height), 1f)
                if (groupFocused) {
                    drawRect(accent, topLeft = Offset(0f, 15f), size = Size(3f, size.height - 30f))
                }
            }
            .padding(start = 18.dp, end = 14.dp, top = if (privacy) 23.dp else if (compact) 10.dp else 20.dp, bottom = if (privacy) 23.dp else if (compact) 10.dp else 19.dp)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(if (privacy) 34.dp else if (compact) 26.dp else 29.dp)
                .clickable { if (multi && !privacy) onToggleGroup(item.group.packageName) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            val bmp = meta?.icon
            if (bmp != null) {
                Image(
                    bmp.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.size(28.dp).clip(RoundedCornerShape(5.dp)),
                    contentScale = ContentScale.Crop,
                )
            } else {
                LockAppFallback(item.group.packageName, accent)
            }
            Text((meta?.label ?: item.group.packageName).uppercase(), style = monoStyle(14f, 500, Color(0xFFD0CED8), 0.08f))
            if (multi) Text("${item.group.notes.size}", style = monoStyle(13f, 500, accent))
            Spacer(Modifier.weight(1f))
            if (multi && !privacy && (expanded || item.shown.size < item.group.notes.size)) {
                val hidden = item.group.notes.size - item.shown.size
                Text(
                    if (expanded) "Collapse" else if (hidden > 0) "$hidden more" else "Expand",
                    style = sansStyle(15f, 500, if (expanded) accent else LockSoft),
                )
                LockStrokeIcon(if (expanded) LockIcon.UP else LockIcon.DOWN, 17.dp, if (expanded) accent else LockSoft)
            }
        }
        if (!privacy) Spacer(Modifier.height(if (compact) 4.dp else 8.dp))
        item.shown.forEachIndexed { index, note ->
            if (index > 0) {
                Spacer(Modifier.height(if (compact) 5.dp else 9.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(LockHair))
                Spacer(Modifier.height(if (compact) 6.dp else 10.dp))
            }
            val key = noteKey(note)
            val active = key == focusedKey
            Row(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = if (groupFocused && !active) 0.78f else 1f }
                    .clickable {
                        onFocus(LockFocus(LockFocusKind.NOTE, noteKey = key))
                        onOpenNotification(note)
                    }
                    .padding(start = 39.dp, top = 3.dp, bottom = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (privacy) "Notification" else note.title.ifBlank { meta?.label ?: note.packageName },
                        style = titleStyle(if (privacy) 23f else if (compact) 23f else 25f, if (privacy) 400 else 500, if (active) Color.White else if (privacy) Color(0xFFCFCCD7) else LockText)
                            .copy(letterSpacing = (-0.35f).sp, lineHeight = if (compact || privacy) 28.sp else 31.sp),
                    )
                    if (!privacy && note.text.isNotBlank()) {
                        Text(
                            note.text,
                            style = sansStyle(if (compact) 18f else 19f, 400, Color(0xFFCFCCD7)).copy(lineHeight = if (compact) 23.sp else 26.sp),
                            modifier = Modifier.padding(top = if (compact) 0.dp else 2.dp),
                        )
                    }
                }
                Text(
                    lockRelativeTime(note.postedMs, nowMs),
                    style = monoStyle(14f, 500, Color(0xFFAAA7B4), 0.01f).copy(lineHeight = if (compact) 28.sp else 31.sp),
                    modifier = Modifier.padding(start = 20.dp),
                )
            }
        }
    }
}

@Composable
private fun LockEmptyState(
    title: String,
    body: String,
    check: Boolean,
    accent: Color,
    reducedMotion: Boolean,
) {
    var drawn by remember { mutableStateOf(reducedMotion) }
    LaunchedEffect(Unit) {
        delay(100)
        drawn = true
    }
    val drawT by animateFloatAsState(if (drawn) 1f else 0f, tween(if (reducedMotion) 150 else 420, easing = LockEase), label = "check")
    Column(
        Modifier.fillMaxWidth().height(650.dp).padding(start = 18.dp, end = 18.dp, bottom = 60.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Canvas(Modifier.size(54.dp)) {
            drawCircle(accent, style = Stroke(2.4f))
            if (check) {
                val path = Path().apply {
                    moveTo(size.width * 0.30f, size.height * 0.52f)
                    lineTo(size.width * 0.45f, size.height * 0.68f)
                    lineTo(size.width * 0.72f, size.height * 0.36f)
                }
                drawPath(path, accent, style = Stroke(2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round), alpha = drawT)
            } else {
                drawLockGlyph(accent)
            }
        }
        Spacer(Modifier.height(26.dp))
        Text(title, style = titleStyle(42f, 500, LockText).copy(letterSpacing = (-1.26f).sp, lineHeight = 50.sp))
        Spacer(Modifier.height(12.dp))
        Text(body, style = sansStyle(21f, 400, LockSoft).copy(lineHeight = 31.sp), modifier = Modifier.width(560.dp))
    }
}

@Composable
private fun LockFooter(
    focus: LockFocus,
    accent: Color,
    barStretch: Float,
    bob: Float,
    appear: Float,
    onFocus: (LockFocus) -> Unit,
    onDismiss: () -> Unit,
) {
    Row(
        Modifier
            .offset(96.dp, 962.dp)
            .width(1728.dp)
            .height(88.dp)
            .graphicsLayer {
                alpha = appear
                translationY = (1f - appear) * 12f
            }
            .drawBehind {
                drawLine(Color.White.copy(alpha = 0.13f), Offset(0f, 0f), Offset(size.width, 0f), 1f)
            }
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("D-pad Navigate", style = sansStyle(17f, 500, LockSoft))
            if (focus.kind != LockFocusKind.UNLOCK) {
                LockKey("A")
                Text(
                    when (focus.kind) {
                        LockFocusKind.CLEAR -> "Clear all"
                        LockFocusKind.MORE -> "Show all"
                        LockFocusKind.TAB_NOTES, LockFocusKind.TAB_WIDGETS -> "Select"
                        else -> "Open"
                    },
                    style = sansStyle(17f, 500, LockSoft),
                )
            }
            LockKey("B")
            Text(if (focus.kind == LockFocusKind.UNLOCK) "Unlock" else "Back", style = sansStyle(17f, 500, LockSoft))
            if (focus.kind == LockFocusKind.NOTE) {
                LockKey("X")
                Text("Hide", style = sansStyle(17f, 500, LockSoft))
            }
        }
        Column(
            Modifier.clickable {
                onFocus(LockFocus(LockFocusKind.UNLOCK))
                onDismiss()
            },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.graphicsLayer { translationY = bob }) {
                    LockStrokeIcon(LockIcon.UP, 21.dp, accent)
                }
                if (focus.kind == LockFocusKind.UNLOCK) {
                    Text("Swipe up or press", style = sansStyle(21f, 600, LockText))
                    LockKey("A", accent = true)
                    Text("to unlock", style = sansStyle(21f, 600, LockText))
                } else {
                    Text("Swipe up to unlock", style = sansStyle(21f, 600, LockText))
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .width(150.dp)
                    .height(3.dp)
                    .graphicsLayer { scaleX = barStretch }
                    .background(accent, RoundedCornerShape(2.dp))
            )
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            Text("Hold the wallpaper for widgets", style = sansStyle(16f, 400, Color(0xFFB4B1BF)))
        }
    }
}

@Composable
private fun LockKey(label: String, accent: Boolean = false) {
    val color = if (accent) LocalAccentColor.current else LockText
    Box(
        Modifier
            .size(28.dp)
            .drawBehind {
                drawCircle(color.copy(alpha = if (accent) 1f else 0.36f), style = Stroke(1.4f))
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = titleStyle(14f, 600, color))
    }
}

internal fun noteKey(n: PostedNotification) = n.key.ifBlank { n.packageName + n.postedMs + n.title }

internal fun drawableToBitmap(drawable: Drawable, size: Int = 84): Bitmap {
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
        return Bitmap.createScaledBitmap(drawable.bitmap, size, size, true)
    }
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    drawable.setBounds(0, 0, size, size)
    drawable.draw(canvas)
    return bmp
}

private enum class LockIcon { LOCK, WIFI, BATTERY, BOLT, GAME, DOWN, UP, DISCORD, DOWNLOAD }

@Composable
private fun LockStrokeIcon(icon: LockIcon, size: androidx.compose.ui.unit.Dp, color: Color) {
    Canvas(Modifier.size(size)) {
        val s = this.size.minDimension / 24f
        val stroke = Stroke(width = 1.7f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(build: Path.() -> Unit) = Path().apply(build)
        when (icon) {
            LockIcon.LOCK -> {
                drawRoundRect(color, Offset(5f * s, 11f * s), Size(14f * s, 10f * s), androidx.compose.ui.geometry.CornerRadius(2f * s), style = stroke)
                drawPath(p {
                    moveTo(8f * s, 11f * s); lineTo(8f * s, 7f * s)
                    cubicTo(8f * s, 4.8f * s, 9.8f * s, 3f * s, 12f * s, 3f * s)
                    cubicTo(14.2f * s, 3f * s, 16f * s, 4.8f * s, 16f * s, 7f * s)
                    lineTo(16f * s, 11f * s)
                }, color, style = stroke)
            }
            LockIcon.WIFI -> {
                drawPath(p { moveTo(2f * s, 8.5f * s); cubicTo(7f * s, 3.5f * s, 17f * s, 3.5f * s, 22f * s, 8.5f * s) }, color, style = stroke)
                drawPath(p { moveTo(5f * s, 12f * s); cubicTo(8.5f * s, 8.5f * s, 15.5f * s, 8.5f * s, 19f * s, 12f * s) }, color, style = stroke)
                drawPath(p { moveTo(8.5f * s, 15.5f * s); cubicTo(10.5f * s, 13.5f * s, 13.5f * s, 13.5f * s, 15.5f * s, 15.5f * s) }, color, style = stroke)
                drawCircle(color, 0.8f * s, Offset(12f * s, 19f * s))
            }
            LockIcon.BATTERY -> {
                drawRoundRect(color, Offset(2f * s, 6f * s), Size(18f * s, 12f * s), androidx.compose.ui.geometry.CornerRadius(2f * s), style = stroke)
                drawLine(color, Offset(22f * s, 10f * s), Offset(22f * s, 14f * s), 1.7f * s, StrokeCap.Round)
                drawRoundRect(color, Offset(4.5f * s, 8.5f * s), Size(10f * s, 7f * s), androidx.compose.ui.geometry.CornerRadius(0.5f * s))
            }
            LockIcon.BOLT -> {
                drawPath(p {
                    moveTo(13f * s, 2f * s); lineTo(5f * s, 13f * s); lineTo(11f * s, 13f * s)
                    lineTo(10f * s, 22f * s); lineTo(19f * s, 10f * s); lineTo(13f * s, 10f * s); close()
                }, color, style = stroke)
            }
            LockIcon.GAME -> {
                drawPath(p {
                    moveTo(6f * s, 7f * s); lineTo(18f * s, 7f * s)
                    cubicTo(21f * s, 7f * s, 22f * s, 11f * s, 22f * s, 15f * s)
                    cubicTo(22f * s, 19f * s, 19f * s, 20f * s, 17f * s, 17f * s)
                    lineTo(15f * s, 15f * s); lineTo(9f * s, 15f * s); lineTo(7f * s, 17f * s)
                    cubicTo(5f * s, 20f * s, 2f * s, 19f * s, 2f * s, 15f * s)
                    cubicTo(2f * s, 11f * s, 3f * s, 7f * s, 6f * s, 7f * s)
                }, color, style = stroke)
                drawLine(color, Offset(7f * s, 10f * s), Offset(7f * s, 15f * s), 1.7f * s, StrokeCap.Round)
                drawLine(color, Offset(4.5f * s, 12.5f * s), Offset(9.5f * s, 12.5f * s), 1.7f * s, StrokeCap.Round)
            }
            LockIcon.DOWN -> drawPath(p { moveTo(6f * s, 9f * s); lineTo(12f * s, 15f * s); lineTo(18f * s, 9f * s) }, color, style = stroke)
            LockIcon.UP -> drawPath(p { moveTo(6f * s, 15f * s); lineTo(12f * s, 9f * s); lineTo(18f * s, 15f * s) }, color, style = stroke)
            LockIcon.DISCORD -> {
                drawPath(p {
                    moveTo(7f * s, 6f * s)
                    cubicTo(10f * s, 5f * s, 14f * s, 5f * s, 17f * s, 6f * s)
                    lineTo(20f * s, 18f * s)
                    cubicTo(18f * s, 20f * s, 16f * s, 20f * s, 15f * s, 19f * s)
                    lineTo(14f * s, 17f * s)
                    lineTo(10f * s, 17f * s)
                    lineTo(9f * s, 19f * s)
                    cubicTo(8f * s, 20f * s, 6f * s, 20f * s, 4f * s, 18f * s)
                    close()
                }, color, style = stroke)
                drawCircle(color, 0.8f * s, Offset(9f * s, 12f * s))
                drawCircle(color, 0.8f * s, Offset(15f * s, 12f * s))
            }
            LockIcon.DOWNLOAD -> {
                drawLine(color, Offset(12f * s, 3f * s), Offset(12f * s, 15f * s), 1.7f * s, StrokeCap.Round)
                drawPath(p { moveTo(7f * s, 10f * s); lineTo(12f * s, 15f * s); lineTo(17f * s, 10f * s) }, color, style = stroke)
                drawPath(p { moveTo(4f * s, 16f * s); lineTo(4f * s, 20f * s); lineTo(20f * s, 20f * s); lineTo(20f * s, 16f * s) }, color, style = stroke)
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawNexusX(color: Color, origin: Offset, size: Float) {
    val sc = size / 60f
    val parser = androidx.compose.ui.graphics.vector.PathParser()
    val paths = listOf(
        "M50 50c14-2 24-12 26-26-12 2-22 10-26 26Z",
        "M50 50c-14 2-24 12-26 26 12-2 22-10 26-26Z",
        "M50 50c2 14 12 24 26 26-2-12-10-22-26-26Z",
        "M50 50c-2-14-12-24-26-26 2 12 10 22 26 26Z",
    )
    paths.forEach { d ->
        val path = parser.parsePathString(d).toPath()
        val matrix = androidx.compose.ui.graphics.Matrix()
        matrix.translate(origin.x, origin.y)
        matrix.scale(sc, sc)
        matrix.translate(-20f, -20f)
        path.transform(matrix)
        drawPath(path, color)
    }
}

@Composable
private fun LockAppFallback(packageName: String, accent: Color) {
    val pkg = packageName.lowercase()
    val tint = when {
        pkg.contains("discord") -> Color(0xFFA5A8F5)
        pkg.contains("nexus") || pkg.contains("ochq") -> LockCyan
        pkg.contains("documents") || pkg.contains("files") -> Color(0xFFE0C18C)
        pkg == "android" || pkg.contains("systemui") -> Color(0xFF8DCCAA)
        pkg.contains("overclocked") || pkg.contains("rift") -> accent
        else -> accent
    }
    Box(
        Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(tint.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center,
    ) {
        when {
            pkg.contains("nexus") || pkg.contains("ochq") -> Canvas(Modifier.size(19.dp)) {
                drawNexusX(tint, Offset.Zero, size.minDimension)
            }
            pkg.contains("discord") -> LockStrokeIcon(LockIcon.DISCORD, 18.dp, tint)
            pkg.contains("documents") || pkg.contains("files") -> LockStrokeIcon(LockIcon.DOWNLOAD, 18.dp, tint)
            pkg == "android" -> LockStrokeIcon(LockIcon.BATTERY, 18.dp, tint)
            else -> LockStrokeIcon(LockIcon.BOLT, 18.dp, tint)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLockGlyph(color: Color) {
    val s = size.minDimension / 24f
    val stroke = Stroke(1.7f * s, cap = StrokeCap.Round)
    drawRoundRect(color, Offset(5f * s, 11f * s), Size(14f * s, 10f * s), androidx.compose.ui.geometry.CornerRadius(2f * s), style = stroke)
}

private fun titleStyle(size: Float, weight: Int, color: Color) = TextStyle(
    fontFamily = RiftTitleFont, fontSize = size.sp, fontWeight = FontWeight(weight), color = color,
    platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
)
private fun sansStyle(size: Float, weight: Int, color: Color) = TextStyle(
    fontFamily = RiftBodyFont, fontSize = size.sp, fontWeight = FontWeight(weight), color = color,
    platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
)
private fun monoStyle(size: Float, weight: Int, color: Color, spacing: Float = 0f) = TextStyle(
    fontFamily = RiftMonoFont, fontSize = size.sp, fontWeight = FontWeight(weight), color = color,
    letterSpacing = (spacing * size).sp,
    platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
)

internal fun LocalDateTime.toEpochMs(): Long =
    atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
