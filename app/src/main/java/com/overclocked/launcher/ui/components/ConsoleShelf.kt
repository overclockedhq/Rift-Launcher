package com.overclocked.launcher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable as foundationClickable
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.clustertune.ClusterTune
import com.overclocked.launcher.controlcenter.CcIcons
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.ArtworkFit
import com.overclocked.launcher.data.GameEntry
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.PlaytimeEntry
import com.overclocked.launcher.data.RomScanner
import com.overclocked.launcher.ui.screens.consoleBrand
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.LocalRiftTheme
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.isGlassTheme
import com.overclocked.launcher.ui.theme.clickable
import com.overclocked.launcher.ui.theme.combinedClickable
import com.overclocked.launcher.ui.theme.focusOutline
import com.overclocked.launcher.ui.theme.readableOn
import kotlinx.coroutines.launch

/**
 * Console Shelf (0.5.9, Chris's Dec 19 lock, concept A): the
 * console picker, console detail and console options as one
 * shelf surface. A full-height art column on the left carries
 * the focused console's field gradient, ghost short name,
 * hardware line art and caption; the right panel lists the
 * consoles (picker), then the opened console's recents +
 * setup (detail), its games (library state, body supplied by
 * LibraryScreen) and its setup controls (Y options, replacing
 * the old ConsoleSettingsSheet). Sizes follow the mockup's
 * cqw units: unit = frame width / 100, fonts scale with it.
 * LB/RB are never consumed here — they keep cycling the dock.
 */

/** The mockup's star yellow (same value Shelf Shift uses). */
private val ConsoleShelfYellow = Color(0xFFF2D06B)

private val ConsolePanelBg = Color(0xFF0E0E13)

/**
 * 0.5.9 system PR (Notes 1/2/4/9): focus-owner diagnostics for
 * the library focus audit — entry targets, Y routing,
 * back-restore landings, claim results; never renders UI.
 * Bug 17 retest (Dec 20): ON so Chris's release-build Odin
 * run produces RiftLibFocus lines. Re-gate (false) once
 * the focus verdicts pass.
 */
private const val LIBRARY_FOCUS_DEBUG = true

private fun libFocusLog(message: String) {
    if (LIBRARY_FOCUS_DEBUG) android.util.Log.d("RiftLibFocus", message)
}

/**
 * Bug 17 claim discipline (Dec 20): the Shelf Shift
 * retrying pattern for picker landings. Requests focus on
 * a short schedule until [verify] observes the landing
 * (the target row's own focus-gain report), then logs the
 * result — a single-shot request after a guessed delay
 * used to fail silently and leave focus nowhere.
 */
private suspend fun requestFocusRetrying(
    requester: FocusRequester?,
    label: String,
    verify: () -> Boolean
) {
    if (requester == null) {
        libFocusLog("claim $label FAILED (no requester attached)")
        return
    }
    // R3 hotfix (Dec 20): 20 attempts (~1.6s). Six
    // attempts expired inside the entry-seed window —
    // MainActivity's 350ms seed claimed the library
    // group (landing on the tab pills) after the
    // picker's claim had already given up, so console
    // entry started on the pills with the list
    // unreachable. The longer window re-claims the
    // row after the seed lands.
    repeat(20) { attempt ->
        runCatching { requester.requestFocus() }
        kotlinx.coroutines.delay(80)
        if (verify()) {
            libFocusLog("claim $label ok attempt=${attempt + 1}")
            return
        }
    }
    libFocusLog("claim $label FAILED after 20 attempts")
}

/** Compact short name for kickers and the ghost text. */
internal fun consoleShortName(system: GameSystem): String = when (system) {
    GameSystem.SWITCH -> "SWITCH"
    GameSystem.PS2 -> "PS2"
    GameSystem.PS3 -> "PS3"
    GameSystem.PSP -> "PSP"
    GameSystem.PS1 -> "PS1"
    GameSystem.GAMECUBE -> "GC"
    GameSystem.WII -> "WII"
    GameSystem.WIIU -> "WII U"
    GameSystem.N64 -> "N64"
    GameSystem.GBA -> "GBA"
    GameSystem.DS -> "DS"
    GameSystem.N3DS -> "3DS"
    GameSystem.DREAMCAST -> "DC"
    GameSystem.SATURN -> "SS"
    GameSystem.XBOX360 -> "X360"
    GameSystem.XBOX -> "XBOX"
    GameSystem.PSVITA -> "VITA"
    GameSystem.NES -> "NES"
    GameSystem.SNES -> "SNES"
    GameSystem.GB -> "GB"
    GameSystem.GBC -> "GBC"
    GameSystem.GENESIS -> "MD"
    GameSystem.MASTER_SYSTEM -> "SMS"
    GameSystem.GAME_GEAR -> "GG"
    GameSystem.ATARI2600 -> "2600"
    GameSystem.NEOGEO -> "NEO GEO"
    GameSystem.ARCADE -> "ARCADE"
    GameSystem.PCENGINE -> "PCE"
    GameSystem.SEGACD -> "SEGA CD"
    GameSystem.SEGA32X -> "32X"
    GameSystem.NGPC -> "NGPC"
    GameSystem.WONDERSWAN -> "WS"
    GameSystem.C64 -> "C64"
    GameSystem.MSX -> "MSX"
    GameSystem.PC -> "STEAM"
    GameSystem.PS4 -> "PS4"
    GameSystem.PS5 -> "PS5"
    GameSystem.ATARI7800 -> "7800"
    GameSystem.ATARI_LYNX -> "LYNX"
    GameSystem.ATARI_JAGUAR -> "JAGUAR"
    GameSystem.VIRTUAL_BOY -> "VB"
    GameSystem.POKEMON_MINI -> "MINI"
    GameSystem.THREEDO -> "3DO"
    GameSystem.NEOGEO_CD -> "NEO CD"
    GameSystem.DOS -> "DOS"
    GameSystem.MAC -> "MAC"
}

/**
 * The art column's field gradient stops. The eight mockup
 * systems carry their exact pairs; the rest derive from the
 * console's brand colors, deepened toward the mockup's dark
 * field register.
 */
/** Visible card tint: the shelf field color, which stays distinct from #1C1B21. */
internal fun consoleCardTint(system: GameSystem): Color = consoleFieldColors(system).first

internal fun consoleFieldColors(system: GameSystem): Pair<Color, Color> = when (system) {
    GameSystem.SWITCH -> Color(0xFF8A2F2A) to Color(0xFF2C1014)
    GameSystem.PS2 -> Color(0xFF2B3A7A) to Color(0xFF0E1230)
    GameSystem.GAMECUBE -> Color(0xFF4A3A8A) to Color(0xFF171233)
    GameSystem.N3DS -> Color(0xFF7A2B4A) to Color(0xFF2C0F1C)
    GameSystem.PSP -> Color(0xFF3A4A5A) to Color(0xFF10161F)
    GameSystem.XBOX360 -> Color(0xFF2F6B35) to Color(0xFF0F2812)
    GameSystem.PC -> Color(0xFF1F4A6B) to Color(0xFF0A1A2C)
    GameSystem.DREAMCAST -> Color(0xFF8A5A1E) to Color(0xFF2C1C08)
    else -> {
        val brand = consoleBrand(system).first
        lerp(brand[0], Color.Black, 0.30f) to lerp(brand[1], Color.Black, 0.45f)
    }
}

/** Most recent play moment across [games], or 0 when never played. */
private fun consoleLastPlayedMs(games: List<GameEntry>, playtime: Map<String, PlaytimeEntry>): Long =
    games.maxOfOrNull { playtime["game:${it.id}"]?.lastPlayedEpochMs ?: 0L } ?: 0L

/** "today" / "yesterday" / "Nd ago", or null when never played. */
private fun lastPlayedShort(ms: Long): String? {
    if (ms <= 0L) return null
    val days = ((System.currentTimeMillis() - ms) / 86_400_000L).toInt()
    return when {
        days <= 0 -> "today"
        days == 1 -> "yesterday"
        else -> "${days}d ago"
    }
}

/** Console-level wording: "Last played today" … / "Never played". */
private fun consoleLastPlayedText(games: List<GameEntry>, playtime: Map<String, PlaytimeEntry>): String {
    val short = lastPlayedShort(consoleLastPlayedMs(games, playtime))
    return if (short == null) "Never played" else "Last played $short"
}

/** Per-console recents: played games, newest first. */
private fun consoleRecents(
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    limit: Int
): List<GameEntry> = games
    .filter { (playtime["game:${it.id}"]?.sessions ?: 0) > 0 }
    .sortedByDescending { playtime["game:${it.id}"]?.lastPlayedEpochMs ?: 0L }
    .take(limit)

/**
 * The full-height art column: field gradient (or the console's
 * own artwork cropped as the field), white radial top
 * highlight, right-edge dark fade, ghost short name, hardware
 * line art, and the caption over the bottom gradient.
 */
@Composable
internal fun ConsoleArtColumn(
    system: GameSystem,
    emulatorLabel: String,
    gamesCount: Int,
    lastPlayedText: String,
    artworkPath: String?,
    artworkFit: ArtworkFit,
    unit: Dp,
    uSp: Float,
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    val coral2 = lerp(accent, Color.White, 0.45f)
    val context = LocalContext.current
    val art = rememberArtworkBitmap(context, artworkPath, maxDim = 900)
    val (fieldStart, fieldEnd) = consoleFieldColors(system)
    BoxWithConstraints(modifier = modifier.fillMaxSize().clip(RoundedCornerShape(0.dp))) {
        val colW = maxWidth
        val colH = maxHeight
        if (art != null) {
            ArtworkImage(bitmap = art, fit = artworkFit, modifier = Modifier.fillMaxSize())
        } else {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.linearGradient(
                        colors = listOf(fieldStart, fieldEnd),
                        start = Offset.Zero,
                        end = Offset(colW.value * 2.7f, colH.value * 10f)
                    )
                )
            )
        }
        // Note 15: with user artwork the column shows ONLY the
        // image — the Rift ghost name, hardware line art and
        // radial highlight are placeholder dressing for the
        // no-artwork field, never drawn over real art. The
        // right-edge blend and the caption scrim stay so the
        // column still seats into the panel and the caption
        // stays legible.
        if (art == null) {
            // White radial highlight at the top.
            Box(
                Modifier.fillMaxSize().background(
                    Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(colW.value * 2.5f, -colH.value * 1.5f),
                        radius = colW.value * 9f
                    )
                )
            )
            // Ghost short name at 12% height.
            Text(
                consoleShortName(system),
                style = riftTitle(uSp * 6.4f, 800, Color.White.copy(alpha = 0.10f)),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = colH * 0.12f)
            )
            // Hardware line art centred at 38% height, 72% wide.
            val lineArtW = colW * 0.72f
            val lineArtH = lineArtW / 1.6f
            PackIconImage(
                system = system,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = (colH * 0.38f - lineArtH / 2f).coerceAtLeast(0.dp))
                    .width(lineArtW)
                    .height(lineArtH)
            ) {
                ConsoleLineArt(
                    system = system,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        // Right-edge fade into the panel.
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    0.72f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.38f)
                )
            )
        )
        // Caption over the bottom gradient.
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0.62f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.62f)
                )
            )
        )
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = unit * 1.5f, end = unit * 1.2f, bottom = unit * 1.6f + consoleCaptionLift())
        ) {
            Text(
                "CONSOLE · ${emulatorLabel.uppercase()}",
                style = mono(uSp * 1.1f, 700, coral2, 0.24f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(unit * 0.35f))
            Text(
                system.label,
                style = riftTitle(uSp * 2.15f, 800, Color.White),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(unit * 0.25f))
            Text(
                "$gamesCount games · $lastPlayedText",
                style = sans(uSp * 1.2f, 600, Color(0xFFD8D4DE)),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Simple hardware line art per platform family — strokes only,
 * drawn in a 1.6:1 box: deck (Switch/Vita), handheld,
 * clamshell, cube, disc, tower (PC), gamepad (Wii U), vertical
 * slab (Wii), arcade cabinet, and the plain slab for the rest.
 */
@Composable
internal fun ConsoleLineArt(system: GameSystem, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = (w * 0.022f).coerceAtLeast(1.5f), cap = StrokeCap.Round)
        val ink = Color.White.copy(alpha = 0.88f)
        val faint = Color.White.copy(alpha = 0.45f)
        fun rr(x: Float, y: Float, rw: Float, rh: Float, r: Float, color: Color = ink) {
            drawRoundRect(
                color = color,
                topLeft = Offset(x * w, y * h),
                size = Size(rw * w, rh * h),
                cornerRadius = CornerRadius(r * w, r * w),
                style = stroke
            )
        }
        fun circle(cx: Float, cy: Float, r: Float, color: Color = ink) {
            drawCircle(color = color, radius = r * w, center = Offset(cx * w, cy * h), style = stroke)
        }
        fun dot(cx: Float, cy: Float, r: Float = 0.016f, color: Color = ink) {
            drawCircle(color = color, radius = r * w, center = Offset(cx * w, cy * h))
        }
        fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Color = ink) {
            drawLine(color, Offset(x1 * w, y1 * h), Offset(x2 * w, y2 * h), strokeWidth = stroke.width, cap = StrokeCap.Round)
        }
        fun dpad(cx: Float, cy: Float, s: Float) {
            line(cx - s, cy, cx + s, cy)
            line(cx, cy - s * 1.6f, cx, cy + s * 1.6f)
        }
        when (system) {
            GameSystem.SWITCH, GameSystem.PSVITA -> {
                rr(0.04f, 0.22f, 0.92f, 0.56f, 0.05f)
                rr(0.20f, 0.30f, 0.60f, 0.40f, 0.02f, faint)
                circle(0.12f, 0.42f, 0.045f)
                dot(0.88f, 0.40f); dot(0.845f, 0.48f); dot(0.88f, 0.56f); dot(0.915f, 0.48f)
                dpad(0.12f, 0.62f, 0.03f)
            }
            GameSystem.PSP, GameSystem.GBA, GameSystem.GB, GameSystem.GBC,
            GameSystem.GAME_GEAR, GameSystem.NGPC, GameSystem.WONDERSWAN,
            GameSystem.ATARI_LYNX, GameSystem.POKEMON_MINI -> {
                rr(0.08f, 0.18f, 0.84f, 0.64f, 0.06f)
                rr(0.32f, 0.28f, 0.36f, 0.44f, 0.02f, faint)
                dpad(0.20f, 0.50f, 0.04f)
                dot(0.80f, 0.44f, 0.022f); dot(0.86f, 0.56f, 0.022f)
                if (system == GameSystem.PSP) circle(0.20f, 0.68f, 0.035f, faint)
            }
            GameSystem.DS, GameSystem.N3DS -> {
                rr(0.22f, 0.06f, 0.56f, 0.42f, 0.04f)
                rr(0.30f, 0.14f, 0.40f, 0.26f, 0.02f, faint)
                rr(0.18f, 0.52f, 0.64f, 0.42f, 0.04f)
                rr(0.34f, 0.60f, 0.32f, 0.26f, 0.02f, faint)
                dpad(0.26f, 0.73f, 0.028f)
                dot(0.74f, 0.70f); dot(0.74f, 0.78f)
            }
            GameSystem.GAMECUBE -> {
                rr(0.28f, 0.30f, 0.44f, 0.52f, 0.04f)
                drawArc(
                    color = ink, startAngle = 180f, sweepAngle = 180f, useCenter = false,
                    topLeft = Offset(0.34f * w, 0.10f * h), size = Size(0.32f * w, 0.32f * h),
                    style = stroke
                )
                circle(0.50f, 0.56f, 0.10f, faint)
                dot(0.50f, 0.56f, 0.02f)
                line(0.36f, 0.74f, 0.64f, 0.74f, faint)
            }
            GameSystem.DREAMCAST -> {
                rr(0.14f, 0.34f, 0.72f, 0.36f, 0.04f)
                circle(0.50f, 0.52f, 0.13f)
                circle(0.50f, 0.52f, 0.045f, faint)
                dot(0.76f, 0.46f); dot(0.24f, 0.46f)
                line(0.20f, 0.80f, 0.80f, 0.80f, faint)
            }
            GameSystem.PC, GameSystem.MAC, GameSystem.DOS -> {
                rr(0.36f, 0.06f, 0.28f, 0.88f, 0.03f)
                circle(0.50f, 0.30f, 0.07f, faint)
                line(0.42f, 0.52f, 0.58f, 0.52f, faint)
                line(0.42f, 0.62f, 0.58f, 0.62f, faint)
                dot(0.50f, 0.80f, 0.02f)
                line(0.24f, 0.94f, 0.76f, 0.94f)
            }
            GameSystem.WIIU -> {
                rr(0.06f, 0.24f, 0.88f, 0.52f, 0.09f)
                rr(0.28f, 0.32f, 0.44f, 0.36f, 0.02f, faint)
                circle(0.16f, 0.42f, 0.04f); circle(0.84f, 0.42f, 0.04f)
                dpad(0.16f, 0.62f, 0.028f)
                dot(0.84f, 0.62f)
            }
            GameSystem.WII -> {
                rr(0.40f, 0.08f, 0.20f, 0.84f, 0.03f)
                line(0.40f, 0.30f, 0.60f, 0.30f, faint)
                dot(0.50f, 0.20f, 0.02f)
                line(0.30f, 0.92f, 0.70f, 0.92f)
            }
            GameSystem.ARCADE -> {
                val path = Path().apply {
                    moveTo(0.30f * w, 0.94f * h)
                    lineTo(0.36f * w, 0.30f * h)
                    lineTo(0.64f * w, 0.30f * h)
                    lineTo(0.70f * w, 0.94f * h)
                    close()
                }
                drawPath(path, ink, style = stroke)
                rr(0.40f, 0.38f, 0.20f, 0.20f, 0.02f, faint)
                line(0.44f, 0.72f, 0.44f, 0.62f)
                dot(0.44f, 0.60f, 0.025f)
                dot(0.54f, 0.68f); dot(0.60f, 0.68f)
            }
            else -> {
                // Plain slab: body, disc slot, buttons.
                rr(0.10f, 0.30f, 0.80f, 0.40f, 0.04f)
                line(0.18f, 0.44f, 0.62f, 0.44f, faint)
                circle(0.76f, 0.50f, 0.05f)
                dot(0.24f, 0.60f); dot(0.32f, 0.60f)
                line(0.18f, 0.82f, 0.82f, 0.82f, faint)
            }
        }
    }
}

/**
 * The Console Shelf picker: art column (27% W) + console rows.
 * Focus moving between rows re-tints the art column (500 ms
 * crossfade); A opens the console detail, Y opens it straight
 * in its Options state, long-press does the same. Rows keep
 * the library's console focus requesters and tile-bounds
 * recording, and D-pad focus is clamped inside the list.
 */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun ConsoleShelfPicker(
    systems: List<GameSystem>,
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    consoleArtwork: Map<String, String>,
    consoleArtworkFit: Map<String, ArtworkFit>,
    emulatorLabelForSystem: (GameSystem) -> String,
    consoleTileSpans: Map<String, Int>,
    focusRequesters: MutableMap<String, FocusRequester>,
    initialFocusSystem: GameSystem?,
    hiddenGames: List<GameEntry>,
    onUnhideGame: (GameEntry) -> Unit,
    // Note 3: bumped by the library each time an opened
    // console closes back to the picker, so the hidden-games
    // section resets to hidden on re-entry.
    pickerSession: Int = 0,
    topPadding: Dp,
    bottomClearance: Dp,
    onTileBounds: (GameSystem, Rect) -> Unit,
    onOpen: (GameSystem) -> Unit,
    onOpenOptions: (GameSystem) -> Unit,
    // Bug 17: reports each row focus gain so the library's
    // picker-restore claim can verify its landing.
    onRowFocused: (GameSystem) -> Unit = {},
    // R3 hotfix (Dec 20): explicit Up target for the
    // first row (the library's Games tab pill) — the
    // console-view walk is list → Up → pills → Down →
    // list, with no geometric-search detour to the dock.
    upTarget: FocusRequester? = null,
    onRegisterEntryClaim: ((() -> Boolean)?) -> Unit = {},
    // 0.6.0 dual screen: game art for the bottom-screen console preview.
    gameArtwork: Map<String, String> = emptyMap(),
    gameHeroArtwork: Map<String, String> = emptyMap(),
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    val density = LocalDensity.current
    var focusedSystem by remember(initialFocusSystem) {
        mutableStateOf(initialFocusSystem ?: systems.firstOrNull())
    }
    // Bug 17: the last row that actually gained focus — the
    // entry claim's verification signal (focusedSystem alone
    // starts pre-set to the target, so it cannot prove a
    // landing).
    var lastRowFocusGain by remember { mutableStateOf<GameSystem?>(null) }
    var showHidden by remember { mutableStateOf(false) }
    var hiddenToggled by remember { mutableStateOf(false) }
    var unhideFocusPending by remember { mutableStateOf(false) }
    val showHiddenFocus = remember { FocusRequester() }
    val firstHiddenFocus = remember { FocusRequester() }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val gridState = rememberLazyGridState()
    val useTwoColumnCards = isGlassTheme(LocalRiftTheme.current)
    // Note 3: returning to the picker resets hidden games to
    // hidden; only an explicit Show reveals them again.
    LaunchedEffect(pickerSession) {
        showHidden = false
        hiddenToggled = false
    }
    // Note 2/3: unhiding removes the focused row — land focus
    // on the next hidden row, or back on the focused console
    // when the section empties.
    LaunchedEffect(hiddenGames.size) {
        if (!unhideFocusPending) return@LaunchedEffect
        unhideFocusPending = false
        kotlinx.coroutines.delay(60)
        runCatching {
            if (showHidden && hiddenGames.isNotEmpty()) {
                firstHiddenFocus.requestFocus()
            } else {
                val target = focusedSystem?.takeIf { it in systems } ?: systems.firstOrNull()
                val idx = systems.indexOf(target)
                if (idx >= 0) {
                    if (useTwoColumnCards) gridState.scrollToItem(idx) else listState.scrollToItem(idx)
                }
                kotlinx.coroutines.delay(40)
                focusRequesters[target?.name]?.requestFocus()
            }
        }
        libFocusLog("picker unhide -> focus landed (hidden left: ${hiddenGames.size})")
    }
    // Note 3: Show moves focus into the revealed section,
    // Hide returns it to the Show control.
    LaunchedEffect(showHidden) {
        if (!hiddenToggled) return@LaunchedEffect
        kotlinx.coroutines.delay(60)
        runCatching {
            if (showHidden) firstHiddenFocus.requestFocus() else showHiddenFocus.requestFocus()
        }
        libFocusLog("picker hidden ${if (showHidden) "shown -> first hidden game" else "hidden -> Show control"}")
    }
    val pickerScope = rememberCoroutineScope()
    val currentSystems by rememberUpdatedState(systems)
    val claimEntry: () -> Boolean = {
        val list = currentSystems
        val target = list.firstOrNull()
        if (target == null) false
        else if (
            if (useTwoColumnCards) gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0
            else listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        ) {
            pickerScope.launch {
                if (useTwoColumnCards) gridState.scrollToItem(0) else listState.scrollToItem(0)
            }
            false
        } else {
            runCatching {
                focusRequesters.getOrPut(target.name) { FocusRequester() }.requestFocus()
                true
            }.getOrDefault(false)
        }
    }
    val currentClaimEntry by rememberUpdatedState(claimEntry)
    DisposableEffect(Unit) {
        onRegisterEntryClaim { currentClaimEntry() }
        onDispose { onRegisterEntryClaim(null) }
    }
    // Notes 1/2: entering the picker (and returning from an
    // opened console, via pickerSession) lands visible focus
    // on the restored console (or the first) immediately —
    // scrolled into view first, so a below-the-fold console
    // restores too. Keyed on the system set so a late games
    // load re-lands it as well. Bug 17: the claim retries
    // until the target row reports focus gain, and logs
    // the result (was single-shot, silent).
    val systemsKey = systems.joinToString(",") { it.name }
    LaunchedEffect(systemsKey, initialFocusSystem?.name, pickerSession) {
        val target = initialFocusSystem?.takeIf { it in systems } ?: systems.firstOrNull()
        val idx = systems.indexOf(target)
        if (idx >= 0) runCatching {
            if (useTwoColumnCards) gridState.scrollToItem(idx) else listState.scrollToItem(idx)
        }
        kotlinx.coroutines.delay(80)
        lastRowFocusGain = null
        requestFocusRetrying(focusRequesters[target?.name], "picker entry -> ${target?.name}") {
            lastRowFocusGain == target
        }
    }
    // 0.6.0 dual screen: publish the highlighted console to the bottom screen's console preview.
    DualConsolePickerScene(
        focusedSystem = focusedSystem,
        games = games,
        playtime = playtime,
        consoleArtwork = consoleArtwork,
        gameArtwork = gameArtwork,
        gameHeroArtwork = gameHeroArtwork,
        emulatorLabelForSystem = emulatorLabelForSystem,
        onOpen = onOpen,
        onOpenOptions = onOpenOptions,
    )
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val unit = maxWidth / 100f
        val unitPx = with(density) { unit.toPx() }
        val uSp = with(density) { unit.toSp().value }
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth(0.27f).fillMaxHeight()) {
                Crossfade(
                    targetState = focusedSystem,
                    animationSpec = tween(500),
                    label = "consoleArtColumn"
                ) { system ->
                    if (system != null) {
                        val systemGames = games.filter { it.system == system }
                        ConsoleArtColumn(
                            system = system,
                            emulatorLabel = emulatorLabelForSystem(system),
                            gamesCount = systemGames.size,
                            lastPlayedText = consoleLastPlayedText(systemGames, playtime),
                            artworkPath = consoleArtwork[system.name],
                            artworkFit = consoleArtworkFit[system.name] ?: ArtworkFit.DEFAULT,
                            unit = unit,
                            uSp = uSp
                        )
                    }
                }
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(Color(0xEB0E0E13))
                    // Note 1: no exit trap — D-pad/stick movement
                    // is free between the console rows and the
                    // tab row above; the library gates this whole
                    // layer off only while a console is open.
                    .focusGroup()
                    .padding(
                        start = unit * 2.8f,
                        end = unit * 2.6f,
                        top = maxOf(topPadding, unit * 5.6f),
                        bottom = bottomClearance.coerceAtLeast(unit * 1.2f)
                    )
            ) {
                // Note 13: the "Game Library · N games ·
                // N consoles" title line is gone; the page
                // keeps its own "Consoles" heading and the
                // reclaimed space goes to the rows.
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        "Consoles",
                        style = riftTitle(uSp * 2.6f, 800, OverclockedColors.TextPrimary),
                        maxLines = 1
                    )
                }
                // Mockup grid starts at canvas y 300; the heading stays put.
                Spacer(
                    Modifier.height(
                        if (useTwoColumnCards) unit * 1.0f + canvasPx(18f) else unit * 1.0f
                    )
                )
                if (useTwoColumnCards) {
                    BoxWithConstraints(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        // Aspect ratio, not a dp cutoff: a 16:9 handheld
                        // stays two columns at 90% or 100% UI scale.
                        val columns = if (useTwoColumnConsoleShelf()) 2 else 1
                        val gap = canvasPx(36f)
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(columns),
                            state = gridState,
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(gap),
                            verticalArrangement = Arrangement.spacedBy(gap)
                        ) {
                            itemsIndexed(systems, key = { _, system -> system.name }) { index, system ->
                                val systemGames = games.filter { it.system == system }
                                val requester = remember(system.name) {
                                    focusRequesters.getOrPut(system.name) { FocusRequester() }
                                }
                                val lastShort = lastPlayedShort(consoleLastPlayedMs(systemGames, playtime))
                                    ?: "never played"
                                ConsoleShelfCard(
                                    system = system,
                                    subtitle = "${emulatorLabelForSystem(system)} · $lastShort",
                                    gamesCount = systemGames.size,
                                    selected = focusedSystem == system,
                                    compact = columns == 1,
                                    focusRequester = requester,
                                    upTarget = if (index < columns) upTarget else null,
                                    leftTarget = systems.getOrNull(index - 1)?.takeIf { index % columns != 0 }?.let { neighbor ->
                                        focusRequesters.getOrPut(neighbor.name) { FocusRequester() }
                                    },
                                    rightTarget = systems.getOrNull(index + 1)?.takeIf { index % columns != columns - 1 }?.let { neighbor ->
                                        focusRequesters.getOrPut(neighbor.name) { FocusRequester() }
                                    },
                                    downTarget = (systems.getOrNull(index + columns)
                                        ?: systems.getOrNull(index + 1)?.takeIf { index % columns == columns - 1 })
                                        ?.let { neighbor ->
                                            focusRequesters.getOrPut(neighbor.name) { FocusRequester() }
                                        },
                                    onFocused = {
                                        focusedSystem = system
                                        lastRowFocusGain = system
                                        onRowFocused(system)
                                    },
                                    onTileBounds = { rect -> onTileBounds(system, rect) },
                                    onOpen = { onOpen(system) },
                                    onOpenOptions = {
                                        libFocusLog("Y on picker console ${system.name} -> console options")
                                        onOpenOptions(system)
                                    }
                                )
                            }
                        }
                    }
                } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(unit * 0.55f)
                ) {
                    items(systems, key = { it.name }, contentType = { "console" }) { system ->
                        val systemGames = games.filter { it.system == system }
                        val requester = remember(system.name) {
                            focusRequesters.getOrPut(system.name) { FocusRequester() }
                        }
                        ConsoleShelfRow(
                            system = system,
                            emulatorLabel = emulatorLabelForSystem(system),
                            gamesCount = systemGames.size,
                            lastPlayedText = consoleLastPlayedText(systemGames, playtime),
                            recents = consoleRecents(systemGames, playtime, 3),
                            tileSpan = (consoleTileSpans[system.name] ?: 1).coerceIn(1, 3),
                            unit = unit,
                            unitPx = unitPx,
                            uSp = uSp,
                            focusRequester = requester,
                            // R3 hotfix: only the first
                            // row routes Up to the pills;
                            // lower rows keep spatial Up
                            // to the row above.
                            upTarget = if (system == systems.firstOrNull()) upTarget else null,
                            onFocused = {
                                focusedSystem = system
                                lastRowFocusGain = system
                                onRowFocused(system)
                            },
                            onTileBounds = { rect -> onTileBounds(system, rect) },
                            onOpen = { onOpen(system) },
                            onOpenOptions = {
                                // Note 4: Y on a picker console =
                                // console options.
                                libFocusLog("Y on picker console ${system.name} -> console options")
                                onOpenOptions(system)
                            }
                        )
                    }
                }
                }
                if (hiddenGames.isNotEmpty()) {
                    Spacer(Modifier.height(unit * 0.8f))
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Hidden games (${hiddenGames.size})",
                            style = sans(uSp * 1.2f, 700, OverclockedColors.TextMuted),
                            modifier = Modifier.weight(1f),
                            maxLines = 1
                        )
                        TextButton(
                            onClick = { hiddenToggled = true; showHidden = !showHidden },
                            modifier = Modifier.focusRequester(showHiddenFocus)
                        ) {
                            Text(
                                if (showHidden) "Hide" else "Show",
                                style = sans(uSp * 1.15f, 700, accent)
                            )
                        }
                    }
                    // Note 3: hidden rows exist only while shown —
                    // collapsed, they are neither displayed nor
                    // focusable.
                    if (showHidden) {
                        hiddenGames.forEachIndexed { index, game ->
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    game.title,
                                    style = sans(uSp * 1.2f, 600, OverclockedColors.TextPrimary),
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                TextButton(
                                    onClick = { unhideFocusPending = true; onUnhideGame(game) },
                                    modifier = if (index == 0) Modifier.focusRequester(firstHiddenFocus) else Modifier
                                ) {
                                    Text("Unhide", style = sans(uSp * 1.15f, 700, accent))
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(unit * 0.6f))
                ModalHints(pickerHints())
            }
        }
    }
}

/** Two-column console card from the approved shelf mockup. */
@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
private fun ConsoleShelfCard(
    system: GameSystem,
    subtitle: String,
    gamesCount: Int,
    selected: Boolean,
    compact: Boolean,
    focusRequester: FocusRequester,
    upTarget: FocusRequester?,
    leftTarget: FocusRequester?,
    rightTarget: FocusRequester?,
    downTarget: FocusRequester?,
    onFocused: () -> Unit,
    onTileBounds: (Rect) -> Unit,
    onOpen: () -> Unit,
    onOpenOptions: () -> Unit
) {
    val accent = LocalAccentColor.current
    var focused by remember { mutableStateOf(false) }
    val highlighted = focused || selected
    val tint = consoleCardTint(system)
    val (fieldStart, fieldEnd) = consoleFieldColors(system)
    val cardBg = Color(0xFF1C1B21)
    val mix = if (highlighted) 0.55f else 0.22f
    val fadeStop = if (highlighted) 0.80f else 0.65f
    val shape = RoundedCornerShape(canvasPx(24f))
    val height = canvasPx(if (compact) 128f else 188f)
    val startPad = canvasPx(if (compact) 22f else 28f)
    val endPad = canvasPx(if (compact) 36f else 34f)
    val iconW = canvasPx(if (compact) 124f else 140f)
    val iconH = iconW / 1.6f
    val gap = canvasPx(if (compact) 30f else 26f)
    Row(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .drawBehind {
                // Mockup fade: linear-gradient(120deg, tint mix, #1C1B21).
                val tinted = lerp(cardBg, tint, mix)
                val dx = 0.8660254f
                val dy = 0.5f
                val len = size.width * dx + size.height * dy
                drawRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0f to tinted,
                            fadeStop to cardBg,
                            1f to cardBg
                        ),
                        start = Offset.Zero,
                        end = Offset(dx * len, dy * len)
                    )
                )
            }
            .border(
                width = if (highlighted) canvasPx(2f) else canvasPx(1f),
                color = if (highlighted) accent else Color.White.copy(alpha = 0.08f),
                shape = shape
            )
            .focusRequester(focusRequester)
            .focusProperties {
                upTarget?.let { up = it }
                left = leftTarget ?: FocusRequester.Cancel
                right = rightTarget ?: FocusRequester.Cancel
                downTarget?.let { down = it }
            }
            .onPreviewKeyEvent { e ->
                if (e.key != Key.ButtonY) return@onPreviewKeyEvent false
                if (e.type == KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) onOpenOptions()
                true
            }
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .focusOutline(canvasPx(24f))
            .combinedClickable(onClick = onOpen, onLongClick = onOpenOptions)
            .onGloballyPositioned { onTileBounds(it.boundsInRoot()) }
            .padding(start = startPad, end = endPad),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(gap)
    ) {
        Box(
            Modifier
                .width(iconW)
                .height(iconH)
                .clip(RoundedCornerShape(canvasPx(12f)))
                .background(Brush.linearGradient(listOf(fieldStart, fieldEnd)))
                .padding(canvasPx(10f))
        ) {
            PackIconImage(system = system, modifier = Modifier.fillMaxSize()) {
                ConsoleLineArt(system = system, modifier = Modifier.fillMaxSize())
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                system.label,
                style = riftTitle(canvasSp(34f), 600, OverclockedColors.TextPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(canvasPx(6f)))
            Text(
                subtitle,
                style = sans(canvasSp(21f), 600, Color(0xFFA9A7B5)),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                "$gamesCount",
                style = riftTitle(canvasSp(34f), 600, OverclockedColors.TextPrimary),
                maxLines = 1
            )
            Text(
                if (gamesCount == 1) "GAME" else "GAMES",
                style = mono(canvasSp(15f), 500, Color(0xFF9A98A6), 0.14f),
                maxLines = 1
            )
        }
    }
}

/** One console row in the picker. */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun ConsoleShelfRow(
    system: GameSystem,
    emulatorLabel: String,
    gamesCount: Int,
    lastPlayedText: String,
    recents: List<GameEntry>,
    tileSpan: Int,
    unit: Dp,
    unitPx: Float,
    uSp: Float,
    focusRequester: FocusRequester,
    // R3 hotfix: explicit Up route (first row → tab
    // pills); null keeps spatial search.
    upTarget: FocusRequester? = null,
    onFocused: () -> Unit,
    onTileBounds: (Rect) -> Unit,
    onOpen: () -> Unit,
    onOpenOptions: () -> Unit
) {
    val accent = LocalAccentColor.current
    var focused by remember { mutableStateOf(false) }
    val shift by animateFloatAsState(
        targetValue = if (focused) unitPx * 0.5f else 0f,
        animationSpec = tween(220),
        label = "consoleRowShift"
    )
    val shape = RoundedCornerShape(unit * 1.2f)
    val (fieldStart, fieldEnd) = consoleFieldColors(system)
    // The old grid's tile-width span stays meaningful as a
    // thumbnail width multiplier (1× / 1.6× / 2.2×).
    val thumbMult = when (tileSpan) {
        2 -> 1.6f
        3 -> 2.2f
        else -> 1f
    }
    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { translationX = shift }
            .shadow(if (focused) 14.dp else 0.dp, shape)
            .background(
                if (focused) Brush.linearGradient(
                    colors = listOf(accent.copy(alpha = 0.20f), accent.copy(alpha = 0.05f)),
                    start = Offset.Zero,
                    end = Offset(unitPx * 60f, unitPx * 14f)
                ) else Brush.linearGradient(
                    colors = listOf(Color.White.copy(alpha = 0.025f), Color.White.copy(alpha = 0.025f))
                ),
                shape
            )
            .border(1.dp, Color.White.copy(alpha = 0.07f), shape)
            .clip(shape)
            .focusRequester(focusRequester)
            .then(
                if (upTarget != null) {
                    Modifier.focusProperties { up = upTarget }
                } else Modifier
            )
            .onPreviewKeyEvent { e ->
                if (e.key != Key.ButtonY) return@onPreviewKeyEvent false
                if (e.type == KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) onOpenOptions()
                true
            }
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .focusOutline()
            .combinedClickable(onClick = onOpen, onLongClick = onOpenOptions)
            .onGloballyPositioned { onTileBounds(it.boundsInRoot()) }
            .padding(horizontal = unit * 1.3f, vertical = unit * 0.8f),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .width(unit * 5.6f * thumbMult)
                .height(unit * 3.4f)
                .clip(RoundedCornerShape(unit * 0.8f))
                .background(Brush.linearGradient(listOf(fieldStart, fieldEnd)))
                .padding(unit * 0.5f)
        ) {
            PackIconImage(system = system, modifier = Modifier.fillMaxSize()) {
                ConsoleLineArt(system = system, modifier = Modifier.fillMaxSize())
            }
        }
        Spacer(Modifier.width(unit * 1.3f))
        Column(Modifier.weight(1f)) {
            Text(
                system.label,
                style = sans(uSp * 1.55f, 800, OverclockedColors.TextPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "via $emulatorLabel · $lastPlayedText",
                style = sans(uSp * 1.12f, 600, OverclockedColors.TextMuted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (focused && recents.isNotEmpty()) {
                Spacer(Modifier.height(unit * 0.45f))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(unit * 0.4f),
                    verticalArrangement = Arrangement.spacedBy(unit * 0.3f)
                ) {
                    recents.forEach { game ->
                        Box(
                            Modifier
                                .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(999.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(999.dp))
                                .padding(horizontal = unit * 0.7f, vertical = unit * 0.25f)
                        ) {
                            Text(
                                game.title,
                                style = sans(uSp * 1.05f, 600, OverclockedColors.TextPrimary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.width(unit * 1.0f))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                "$gamesCount",
                style = sans(uSp * 1.5f, 800, OverclockedColors.TextPrimary),
                maxLines = 1
            )
            Text(
                "GAMES",
                style = mono(uSp * 0.95f, 600, OverclockedColors.TextMuted, 0.18f),
                maxLines = 1
            )
        }
        Spacer(Modifier.width(unit * 0.6f))
        Icon(
            CcIcons.ChevRight,
            contentDescription = null,
            tint = OverclockedColors.TextMuted,
            modifier = Modifier.size(unit * 1.5f)
        )
    }
}

/** Hint sets per shelf state (canonical keys; glyphs follow the user's layout). */
private fun pickerHints(): List<ControllerHint> = listOf(
    ControllerHint("D-pad", "Navigate", null),
    ControllerHint("A", "Open", MenuSheetColors.Green),
    ControllerHint("Y", "Options", Color(0xFFF2D38A)),
    ControllerHint("B", "Back", OverclockedColors.Bad)
)

private fun libraryHints(coverFlow: Boolean): List<ControllerHint> = listOf(
    ControllerHint("D-pad", "Navigate", null),
    ControllerHint("A", if (coverFlow) "Details" else "Launch", null),
    ControllerHint("Y", "Details", null),
    ControllerHint("B", "Back", null)
)

private fun optionsHints(): List<ControllerHint> = listOf(
    ControllerHint("D-pad", "Navigate", null),
    ControllerHint("A", "Select", null),
    ControllerHint("Y", "Games", null),
    ControllerHint("B", "Back", null)
)

/**
 * Variant A (locked Dec 19): one merged landing — games first,
 * setup in the side rail — plus the Y options layer. The old
 * DETAIL interstitial (Jump back in / Open library) is gone.
 */
private enum class ConsoleShelfState { LANDING, OPTIONS }

/**
 * The opened console, Variant A "Details, games first"
 * (locked Dec 19): opening a console lands on the merged
 * screen — 22.5% art column, header stats, the shared games
 * body (toolbar + all-games grid), and a slim right rail with
 * Console Setup, Add folder, recommended drivers and the
 * hidden-games Show control. No Jump Back In / Recent
 * Activity interstitial. Y options (profile, emulator,
 * folders, tile width, artwork) sit behind the rail's setup
 * rows and picker Y. B steps options → landing → picker.
 * While [suspended] (a game detail or menu sits above) this
 * layer is unfocusable and its Y/B handling stands down
 * (Note 9: the topmost layer owns focus).
 */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun ConsoleShelfDetail(
    system: GameSystem,
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    gameFirstSeen: Map<String, Long>,
    beatenGameIds: Set<String>,
    emulatorLabel: String,
    emulatorChoices: List<com.overclocked.launcher.data.DefaultEmulatorChoice> = emptyList(),
    switch2EmulatorLabel: String = "",
    switch2EmulatorChoices: List<com.overclocked.launcher.data.DefaultEmulatorChoice> = emptyList(),
    onSwitch2EmulatorSelected: (String) -> Unit = {},
    onSwitchBothEmulatorSelected: (String) -> Unit = {},
    onSwitchBothEmulatorCleared: () -> Unit = {},
    consoleDefaults: Map<String, String> = emptyMap(),
    installedApps: List<com.overclocked.launcher.data.InstalledApp> = emptyList(),
    onOpenDownloads: () -> Unit = {},
    folders: List<String>,
    driveMode: ClusterTune.DriveMode?,
    tileSpan: Int,
    artworkPath: String?,
    artworkFit: ArtworkFit,
    droidDeckFolderLinked: Boolean,
    initialOptions: Boolean,
    suspended: Boolean,
    libraryCoverFlow: Boolean,
    onLaunchGame: (GameEntry) -> Unit,
    onYPressGame: (GameEntry) -> Unit,
    onLongPressGame: (GameEntry) -> Unit,
    onEmulatorSelected: (String) -> Unit,
    onDriveModeSelected: (ClusterTune.DriveMode?) -> Unit,
    onTileSpanSelected: (Int) -> Unit,
    onPickFolder: () -> Unit,
    onUnlinkFolder: (String) -> Unit,
    onAddPcGame: () -> Unit,
    onOpenMachlator: () -> Unit = {},
    onPickDroidDeckFolder: () -> Unit,
    onChangeArtwork: () -> Unit,
    onScrapeArtwork: () -> Unit,
    onBrowseArtwork: () -> Unit,
    onArtworkFit: () -> Unit,
    onRemoveArtwork: () -> Unit,
    onClose: () -> Unit,
    // Variant A rail: this console's hidden games + unhide,
    // and the recommended-driver chips (rendered by the
    // library, which owns the driver state).
    hiddenGames: List<GameEntry> = emptyList(),
    onUnhideGame: (GameEntry) -> Unit = {},
    // Bug 19: reports the OPTIONS layer's open state so the
    // library can derive modal focus ownership (MainActivity
    // stands its dock interceptors down while it is true).
    onOptionsOpenChanged: (Boolean) -> Unit = {},
    driversContent: @Composable () -> Unit = {},
    initiallyOpen: Boolean = false,
    libraryBody: @Composable () -> Unit,
    // 0.6.0 dual screen: bottom-screen quick actions for the focused game.
    onToggleBeatenGame: (GameEntry) -> Unit = {},
    onHideGame: (GameEntry) -> Unit = {},
    gameLogoArtwork: Map<String, String> = emptyMap(),
    focusedGameId: String? = null,
    onReportCompat: (GameEntry) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    val coral2 = lerp(accent, Color.White, 0.45f)
    val dualActive by com.overclocked.launcher.data.DualScreenBus.active.collectAsState()
    val density = LocalDensity.current
    val yName = controllerKeyName("Y", LocalControllerType.current)
    var state by remember(system.name, initialOptions) {
        mutableStateOf(if (initialOptions) ConsoleShelfState.OPTIONS else ConsoleShelfState.LANDING)
    }
    // R2 Bug 9 (Dec 20): where OPTIONS was opened FROM.
    // The picker Y opens OPTIONS directly (initialOptions)
    // without the landing ever being visited, so B from
    // OPTIONS must return to the picker — the #172 build
    // stepped OPTIONS → LANDING, diving deeper into the
    // console. B never goes deeper than the screen the
    // user came from; only A does. Set false the moment
    // the landing is actually visited (A-entry, or B/Y
    // stepping OPTIONS → LANDING from a landing-opened
    // options layer), after which B follows the normal
    // OPTIONS → LANDING → picker chain.
    var optionsFromPicker by remember(system.name, initialOptions) {
        mutableStateOf(initialOptions)
    }
    // Bug 19: OPTIONS is a modal layer — report it up, and
    // clear the report when this detail leaves composition.
    LaunchedEffect(state) {
        onOptionsOpenChanged(state == ConsoleShelfState.OPTIONS)
        // R2 Bug 9: visiting the landing (A-entry, or a
        // landing-opened options layer stepping back) ends
        // the picker-origin fast path — from here B follows
        // OPTIONS → LANDING → picker.
        if (state == ConsoleShelfState.LANDING) optionsFromPicker = false
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { onOptionsOpenChanged(false) }
    }
    var foldersExpanded by remember(system.name) { mutableStateOf(false) }
    var reportPickerOpen by remember(system.name) { mutableStateOf(false) }
    // Note 3: hidden games start hidden on every console
    // entry; only the rail's Show reveals them.
    var hiddenShown by remember(system.name) { mutableStateOf(false) }
    var hiddenToggled by remember(system.name) { mutableStateOf(false) }
    val showHiddenFocus = remember { FocusRequester() }
    val firstHiddenFocus = remember { FocusRequester() }
    val addFolderFocus = remember { FocusRequester() }
    LaunchedEffect(hiddenShown) {
        if (!hiddenToggled) return@LaunchedEffect
        kotlinx.coroutines.delay(60)
        runCatching {
            if (hiddenShown) firstHiddenFocus.requestFocus() else showHiddenFocus.requestFocus()
        }
        libFocusLog("landing hidden ${if (hiddenShown) "shown -> first hidden game" else "hidden -> Show control"}")
    }
    val widthAnim = remember(system.name) {
        Animatable(if (initiallyOpen) 0.225f else 0.27f)
    }
    LaunchedEffect(system.name) {
        widthAnim.animateTo(0.225f, tween(600, easing = ShelfShiftEasing))
    }
    val firstChipFocus = remember { FocusRequester() }
    // Jan 1 crash hunt (Chris: touch in console options, then
    // analog stick -> intermittent crash): the profile row is
    // a LazyColumn item, so touch-scrolling the options list
    // disposes it and detaches firstChipFocus. Touch also
    // clears Compose focus, so the next stick press runs
    // focus search / the enter lambdas below, which handed
    // back the detached requester — requestFocus on an
    // unattached FocusRequester throws IllegalStateException.
    // Track attachment, never return a detached requester
    // from enter, and recover by scrolling the row back into
    // composition before requesting it.
    var firstChipAttached by remember { mutableStateOf(false) }
    val firstChipAttachedState = rememberUpdatedState(firstChipAttached)
    val optionsListState = rememberLazyListState()
    val optionsScope = rememberCoroutineScope()
    var optionsHasFocus by remember { mutableStateOf(false) }
    var landingEmptyHasFocus by remember { mutableStateOf(false) }
    val optionsHasFocusState = rememberUpdatedState(optionsHasFocus)
    val landingEmptyHasFocusState = rememberUpdatedState(landingEmptyHasFocus)
    val suspendedState = rememberUpdatedState(suspended)
    val stateSnapshot = rememberUpdatedState(state)
    LaunchedEffect(state, system.name, suspended) {
        if (suspended) return@LaunchedEffect
        libFocusLog("console ${system.name} state -> $state")
        when (state) {
            // The body lands focus on the first/restored
            // game; with no games the rail's Add folder
            // is the entry target.
            ConsoleShelfState.LANDING -> {
                if (games.isEmpty()) {
                    repeat(20) {
                        if (suspendedState.value || stateSnapshot.value != ConsoleShelfState.LANDING) return@LaunchedEffect
                        if (landingEmptyHasFocusState.value) return@LaunchedEffect
                        runCatching { addFolderFocus.requestFocus() }
                        kotlinx.coroutines.delay(60)
                    }
                }
            }
            ConsoleShelfState.OPTIONS -> {
                repeat(20) {
                    if (suspendedState.value || stateSnapshot.value != ConsoleShelfState.OPTIONS) return@LaunchedEffect
                    if (optionsHasFocusState.value) return@LaunchedEffect
                    runCatching { firstChipFocus.requestFocus() }
                    kotlinx.coroutines.delay(60)
                }
            }
        }
    }
    fun stepBack() {
        when (state) {
            ConsoleShelfState.OPTIONS -> {
                if (optionsFromPicker) {
                    // R2 Bug 9: OPTIONS was opened from the
                    // picker Y and the landing was never
                    // visited — B returns to the picker
                    // (which restores focus on this console),
                    // never deeper into the console.
                    libFocusLog("back options(from picker) -> picker (picker restores console focus)")
                    onClose()
                } else {
                    libFocusLog("back options -> landing (body restores game focus)")
                    state = ConsoleShelfState.LANDING
                }
            }
            ConsoleShelfState.LANDING -> {
                libFocusLog("back landing -> picker (picker restores console focus)")
                onClose()
            }
        }
    }
    BackHandler(enabled = !suspended) { stepBack() }
    DualConsoleDetailScene(
        system = system,
        games = games,
        playtime = playtime,
        gameArtwork = gameArtwork,
        gameHeroArtwork = gameHeroArtwork,
        gameLogoArtwork = gameLogoArtwork,
        beatenGameIds = beatenGameIds,
        emulatorLabel = emulatorLabel,
        foldersLabel = when {
            system == GameSystem.MAC -> "Machlator library"
            !system.isRomSystem -> if (droidDeckFolderLinked) "DroidDeck linked" else "Not linked"
            else -> folders.size.toString() + " linked"
        },
        profileLabel = if (system == GameSystem.SWITCH) "Drive mode" else "Performance",
        profileValue = driveMode?.label ?: "Default",
        tileSpan = tileSpan,
        onLaunchGame = onLaunchGame,
        onShelfShift = onYPressGame,
        onToggleBeaten = onToggleBeatenGame,
        onHide = onHideGame,
        onSetup = { state = ConsoleShelfState.OPTIONS },
    )
    val short = consoleShortName(system)
    val isPc = system == GameSystem.PC
    val isMac = system == GameSystem.MAC
    val profileLabel = if (system == GameSystem.SWITCH) "Drive mode" else "Performance"
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ConsolePanelBg)
            // Note 9: while a game detail/menu sits above,
            // this layer cannot take focus at all (cancel enter
            // on the focusGroup without setting canFocus=true on
            // the group node itself).
            .focusProperties {
                enter = {
                    when {
                        suspendedState.value -> FocusRequester.Cancel
                        stateSnapshot.value == ConsoleShelfState.OPTIONS && firstChipAttachedState.value -> firstChipFocus
                        else -> FocusRequester.Default
                    }
                }
            }
            .focusGroup()
            .onPreviewKeyEvent { e ->
                if (suspended) return@onPreviewKeyEvent false
                val down = e.type == KeyEventType.KeyDown
                when {
                    down && e.key == Key.ButtonY && e.nativeKeyEvent.repeatCount == 0 -> {
                        when (state) {
                            // Note 4: on the landing, Y belongs
                            // to the focused control — a game
                            // opens its Shelf Shift V2, a setup
                            // row opens console options. The
                            // root never reroutes a game's Y to
                            // console options.
                            ConsoleShelfState.LANDING -> false
                            ConsoleShelfState.OPTIONS -> {
                                // Y toggles back to wherever
                                // OPTIONS was opened from
                                // (R2 Bug 9 origin rule).
                                if (optionsFromPicker) onClose()
                                else state = ConsoleShelfState.LANDING
                                true
                            }
                        }
                    }
                    down && e.key == Key.ButtonB -> { stepBack(); true }
                    down && state == ConsoleShelfState.OPTIONS && !optionsHasFocusState.value && (
                        e.key == Key.DirectionDown || e.key == Key.DirectionUp ||
                            e.key == Key.DirectionLeft || e.key == Key.DirectionRight
                        ) -> {
                        if (firstChipAttachedState.value) {
                            runCatching { firstChipFocus.requestFocus() }
                                .onFailure { libFocusLog("options stick recovery request failed: ${it.message}") }
                        } else {
                            // Touch scrolled the profile row out
                            // of composition (or touch cleared
                            // focus): bring it back, then claim.
                            libFocusLog("options stick recovery: first chip detached, scrolling profile row back")
                            optionsScope.launch {
                                runCatching { optionsListState.scrollToItem(2) }
                                repeat(10) {
                                    if (optionsHasFocusState.value) return@launch
                                    if (firstChipAttachedState.value) {
                                        runCatching { firstChipFocus.requestFocus() }
                                    }
                                    kotlinx.coroutines.delay(60)
                                }
                                if (!optionsHasFocusState.value) {
                                    android.util.Log.w(
                                        "RiftConsoleOptions",
                                        "stick recovery did not land focus in console options (system=${system.name})"
                                    )
                                }
                            }
                        }
                        true
                    }
                    else -> false
                }
            }
    ) {
        val unit = maxWidth / 100f
        val unitPx = with(density) { unit.toPx() }
        val uSp = with(density) { unit.toSp().value }
        val panelHeight = maxHeight
        // Captured here: inside Row/Box the BoxWithConstraints
        // receiver (maxWidth) is no longer implicit.
        val panelWidth = maxWidth
        Row(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .width(panelWidth * widthAnim.value)
                    .fillMaxHeight()
            ) {
                ConsoleArtColumn(
                    system = system,
                    emulatorLabel = emulatorLabel,
                    gamesCount = games.size,
                    lastPlayedText = consoleLastPlayedText(games, playtime),
                    artworkPath = artworkPath,
                    artworkFit = artworkFit,
                    unit = unit,
                    uSp = uSp
                )
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .focusProperties {
                        exit = { FocusRequester.Cancel }
                        enter = {
                            if (stateSnapshot.value == ConsoleShelfState.OPTIONS && firstChipAttachedState.value) firstChipFocus
                            else FocusRequester.Default
                        }
                    }
                    .focusGroup()
                    .padding(
                        start = unit * 2.8f,
                        end = unit * 2.6f,
                        top = if (state == ConsoleShelfState.LANDING) 36.dp else 64.dp,
                        bottom = unit * 1.6f
                    )
            ) {
                when (state) {
                    ConsoleShelfState.LANDING -> {
                        // Variant A header: console identity +
                        // stats (games / emulator / last played).
                        Column {
                            Text(
                                "CONSOLE · ${system.label.uppercase()}",
                                style = mono(uSp * 1.05f, 700, accent, 0.16f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(unit * 0.2f))
                            Text(
                                system.label,
                                style = riftTitle(uSp * 3.2f, 700, OverclockedColors.TextPrimary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(unit * 0.25f))
                            Text(
                                when {
                                    isMac -> "Opens Machlator. The game does not start from Rift."
                                    isPc -> "All games · via $emulatorLabel"
                                    else -> "All games · ${folders.size} ROM folder${if (folders.size == 1) "" else "s"} · via $emulatorLabel"
                                },
                                style = sans(uSp * 1.25f, 500, OverclockedColors.TextMuted),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(unit * 0.7f))
                        Row(Modifier.weight(1f)) {
                            // Games first: the shared body carries
                            // the toolbar (view / sort / art;
                            // Bug 16: tile ratio derives from
                            // Art) and the all-games grid.
                            Box(Modifier.weight(1f).fillMaxHeight()) { libraryBody() }
                            // 0.6.0 dual screen: Console Setup and Driver move to the bottom screen,
                            // so the top stays games-first (approved dual-screen concept).
                            if (!(dualActive && games.isNotEmpty())) {
                            Spacer(Modifier.width(unit * 2.2f))
                            // Slim right rail: setup, drivers,
                            // hidden games — reachable, never
                            // blocking the games.
                            LazyColumn(
                                modifier = Modifier
                                    // Mockup rail: 27% of the main
                                    // area (77.5% of the panel).
                                    .width(panelWidth * 0.21f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(0.dp)
                            ) {
                                item(key = "rail-setup-label") {
                                    Column {
                                    Row(
                                        Modifier.fillMaxWidth().padding(bottom = unit * 0.55f),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "CONSOLE SETUP",
                                            style = mono(uSp * 1.05f, 700, accent, 0.16f),
                                            maxLines = 1
                                        )
                                        Spacer(Modifier.weight(1f))
                                        Text(
                                            "$yName to edit",
                                            style = sans(uSp * 1.05f, 500, OverclockedColors.TextMuted),
                                            maxLines = 1
                                        )
                                    }
                                    Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.09f)))
                                    }
                                }
                                item(key = "rail-setup-emu") {
                                    ConsoleSetupRow(
                                        label = "Default emulator",
                                        sub = "Launches every $short game",
                                        chip = emulatorLabel,
                                        unit = unit, uSp = uSp,
                                        onClick = { state = ConsoleShelfState.OPTIONS },
                                        onYPress = {
                                            libFocusLog("Y on setup row (emulator) -> console options")
                                            state = ConsoleShelfState.OPTIONS
                                        }
                                    )
                                }
                                item(key = "rail-setup-drive") {
                                    ConsoleSetupRow(
                                        label = profileLabel,
                                        sub = driveMode?.description ?: "Default profile",
                                        chip = driveMode?.label ?: "Default",
                                        unit = unit, uSp = uSp,
                                        onClick = { state = ConsoleShelfState.OPTIONS },
                                        onYPress = {
                                            libFocusLog("Y on setup row ($profileLabel) -> console options")
                                            state = ConsoleShelfState.OPTIONS
                                        }
                                    )
                                }
                                item(key = "rail-setup-folders") {
                                    ConsoleSetupRow(
                                        label = when {
                                            isMac -> "Machlator"
                                            isPc -> "DroidDeck folder"
                                            else -> "ROM folders"
                                        },
                                        sub = when {
                                            isMac -> "Opens the emulator only. The game does not start."
                                            isPc -> "Steam library source"
                                            else -> "Scanned for games & art"
                                        },
                                        chip = when {
                                            isMac -> "Open"
                                            isPc -> if (droidDeckFolderLinked) "Linked" else "Not linked"
                                            else -> "${folders.size} linked"
                                        },
                                        unit = unit, uSp = uSp,
                                        onClick = { state = ConsoleShelfState.OPTIONS },
                                        onYPress = {
                                            libFocusLog("Y on setup row (folders) -> console options")
                                            state = ConsoleShelfState.OPTIONS
                                        }
                                    )
                                }
                                item(key = "rail-setup-tile") {
                                    ConsoleSetupRow(
                                        label = "Tile width",
                                        sub = "Grid density in this console",
                                        chip = "${tileSpan}×",
                                        unit = unit, uSp = uSp,
                                        onClick = { state = ConsoleShelfState.OPTIONS },
                                        onYPress = {
                                            libFocusLog("Y on setup row (tile width) -> console options")
                                            state = ConsoleShelfState.OPTIONS
                                        }
                                    )
                                }
                                item(key = "rail-add-folder") {
                                    var addFocused by remember { mutableStateOf(false) }
                                    Text(
                                        when {
                                            isMac -> "Open Machlator"
                                            isPc -> "+ Add PC game"
                                            else -> "+ Add folder"
                                        },
                                        style = sans(uSp * 1.2f, 600, if (addFocused) Color.White else accent),
                                        modifier = Modifier
                                            .focusRequester(addFolderFocus)
                                            .onFocusChanged {
                                                addFocused = it.isFocused
                                                landingEmptyHasFocus = it.hasFocus
                                            }
                                            .foundationClickable(
                                                indication = null,
                                                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                                            ) {
                                                when {
                                                    isMac -> onOpenMachlator()
                                                    isPc -> onAddPcGame()
                                                    else -> onPickFolder()
                                                }
                                            }
                                            .padding(vertical = unit * 0.7f)
                                    )
                                }
                                item(key = "rail-drivers") { driversContent() }
                                if (hiddenGames.isNotEmpty()) {
                                    item(key = "rail-hidden-label") {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                "Hidden games (${hiddenGames.size})",
                                                style = sans(uSp * 1.2f, 700, OverclockedColors.TextMuted),
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1
                                            )
                                            TextButton(
                                                onClick = { hiddenToggled = true; hiddenShown = !hiddenShown },
                                                modifier = Modifier.focusRequester(showHiddenFocus)
                                            ) {
                                                Text(
                                                    if (hiddenShown) "Hide" else "Show",
                                                    style = sans(uSp * 1.15f, 700, accent)
                                                )
                                            }
                                        }
                                    }
                                    // Note 3: hidden rows compose
                                    // only while shown.
                                    if (hiddenShown) {
                                        items(hiddenGames, key = { "hidden-${it.id}" }, contentType = { "hidden" }) { game ->
                                            // Mockup: hidden games are
                                            // real focus stops — A/Y
                                            // opens Shelf Shift V2
                                            // (Unhide lives there too);
                                            // the Unhide button is the
                                            // one-press route back.
                                            var rowFocused by remember(game.id) { mutableStateOf(false) }
                                            Row(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(unit * 0.8f))
                                                    .background(
                                                        if (rowFocused) accent.copy(alpha = 0.13f)
                                                        else Color.Transparent
                                                    )
                                                    .then(
                                                        if (game == hiddenGames.first()) Modifier.focusRequester(firstHiddenFocus)
                                                        else Modifier
                                                    )
                                                    .onPreviewKeyEvent { e ->
                                                        if (e.key != Key.ButtonY) return@onPreviewKeyEvent false
                                                        if (e.type == KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) {
                                                            libFocusLog("Y on hidden game ${game.id} -> Shelf Shift V2")
                                                            onYPressGame(game)
                                                        }
                                                        true
                                                    }
                                                    .onFocusChanged { rowFocused = it.isFocused }
                                                    .focusOutline()
                                                    .combinedClickable(onClick = { onYPressGame(game) }, onLongClick = { onLongPressGame(game) })
                                                    .padding(horizontal = unit * 0.8f, vertical = unit * 0.4f),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    game.title,
                                                    style = sans(uSp * 1.2f, 600, OverclockedColors.TextPrimary),
                                                    modifier = Modifier.weight(1f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                TextButton(
                                                    onClick = { onUnhideGame(game) }
                                                ) {
                                                    Text("Unhide", style = sans(uSp * 1.15f, 700, accent))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            }
                        }
                        ModalHints(libraryHints(libraryCoverFlow), Modifier.padding(top = unit * 0.4f))
                    }
                    ConsoleShelfState.OPTIONS -> {
                        LazyColumn(
                            state = optionsListState,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .onFocusChanged { optionsHasFocus = it.hasFocus },
                            verticalArrangement = Arrangement.spacedBy(unit * 0.8f)
                        ) {
                            item(key = "options-header") {
                                    Column {
                                        Text(
                                            system.label,
                                            style = riftTitle(uSp * 3.2f, 700, OverclockedColors.TextPrimary),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                            }
                            item(key = "options-defaults") {
                                Text("DEFAULTS", style = mono(uSp * 1.05f, 700, OverclockedColors.TextMuted, 0.2f))
                            }
                            item(key = "options-profile") {
                                DisposableEffect(Unit) {
                                    firstChipAttached = true
                                    onDispose { firstChipAttached = false }
                                }
                                ConsoleUnderlineChoice(
                                    label = "Performance profile",
                                    description = "CPU / GPU profile",
                                    options = listOf("Default") + ClusterTune.DriveMode.entries.map { it.label },
                                    selected = driveMode?.label ?: "Default",
                                    firstFocus = firstChipFocus,
                                    onSelect = { label ->
                                        onDriveModeSelected(ClusterTune.DriveMode.entries.firstOrNull { it.label == label })
                                    },
                                )
                            }
                            item(key = "options-emulator") {
                                if (system == GameSystem.SWITCH) {
                                    SwitchConsoleEmulatorSettings(
                                        installedApps = installedApps,
                                        consoleDefaults = consoleDefaults,
                                        onSwitchDefault = onEmulatorSelected,
                                        onSwitch2Default = onSwitch2EmulatorSelected,
                                        onBothDefault = onSwitchBothEmulatorSelected,
                                        onClearBoth = onSwitchBothEmulatorCleared,
                                        onOpenDownloads = onOpenDownloads,
                                        titleStylePrimary = true,
                                    )
                                } else {
                                    Text("Default emulator", style = sans(16f, 700, OverclockedColors.TextPrimary))
                                    Text("Used when a game has no override", style = sans(12f, 500, OverclockedColors.TextMuted))
                                    DefaultEmulatorChoiceList(
                                        system = system,
                                        choices = emulatorChoices,
                                        selected = emulatorLabel,
                                        onSelect = onEmulatorSelected,
                                        onOpenDownloads = onOpenDownloads,
                                    )
                                }
                            }
                            item(key = "options-manage-label") {
                                Text(
                                    "MANAGE",
                                    style = mono(uSp * 1.05f, 700, OverclockedColors.TextMuted, 0.2f),
                                    maxLines = 1
                                )
                            }
                            val manageItems = buildList {
                                if (isMac) {
                                    add(ShelfManageData(CcIcons.Disk, "Open Machlator", null, false, onOpenMachlator))
                                } else if (isPc) {
                                    add(
                                        ShelfManageData(
                                            CcIcons.Disk, "DroidDeck folder",
                                            if (droidDeckFolderLinked) "Linked" else "Not linked",
                                            false, onPickDroidDeckFolder
                                        )
                                    )
                                    add(ShelfManageData(CcIcons.Plus, "Add PC game", null, false, onAddPcGame))
                                } else {
                                    add(
                                        ShelfManageData(
                                            CcIcons.Disk, "ROM folders", "${folders.size} linked",
                                            false
                                        ) { foldersExpanded = !foldersExpanded }
                                    )
                                    add(ShelfManageData(CcIcons.Plus, "Add folder", null, false, onPickFolder))
                                }
                                val focusedReport = games.firstOrNull { it.id == focusedGameId }
                                add(
                                    ShelfManageData(
                                        CcIcons.Pad,
                                        if (focusedReport != null) "Report how ${focusedReport.title} ran" else "Report how a game ran",
                                        null,
                                        false,
                                    ) {
                                        if (focusedReport != null) onReportCompat(focusedReport)
                                        else reportPickerOpen = true
                                    }
                                )
                                add(ShelfManageData(CcIcons.ImageIcon, "Change artwork", null, false, onChangeArtwork))
                                add(ShelfManageData(Icons.Filled.Search, "Scrape missing art", null, false, onScrapeArtwork))
                                add(ShelfManageData(CcIcons.GridIcon, "Browse artwork", null, false, onBrowseArtwork))
                                add(ShelfManageData(CcIcons.Sliders, "Artwork fit", null, false, onArtworkFit))
                                if (artworkPath != null) {
                                    add(ShelfManageData(CcIcons.Trash, "Remove artwork", null, true, onRemoveArtwork))
                                }
                            }
                            itemsIndexed(manageItems.chunked(2), key = { index, row -> "$index-${row.first().label}" }) { _, row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(unit * 0.7f)) {
                                    ShelfManageRow(row[0], Modifier.weight(1f), unit)
                                    if (row.size > 1) ShelfManageRow(row[1], Modifier.weight(1f), unit)
                                    else Spacer(Modifier.weight(1f))
                                }
                            }
                            if (foldersExpanded && !isPc && !isMac) {
                                item(key = "options-folders") {
                                    Column(
                                        Modifier
                                            .fillMaxWidth()
                                            .background(Color(0xFF1A1A22).copy(alpha = 0.70f), RoundedCornerShape(12.dp))
                                            .border(1.dp, Color.White.copy(alpha = 0.11f), RoundedCornerShape(12.dp))
                                            .padding(horizontal = 13.dp, vertical = 11.dp),
                                        verticalArrangement = Arrangement.spacedBy(unit * 0.5f)
                                    ) {
                                        if (folders.isEmpty()) {
                                            Text(
                                                "No folders linked yet.",
                                                style = sans(uSp * 1.15f, 600, OverclockedColors.TextMuted)
                                            )
                                        }
                                        folders.forEach { folderUri ->
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    RomScanner.folderDisplayName(folderUri),
                                                    style = sans(uSp * 1.2f, 600, OverclockedColors.TextPrimary),
                                                    modifier = Modifier.weight(1f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                ShelfPill(
                                                    label = "Unlink",
                                                    pressed = false,
                                                    unit = unit,
                                                    onClick = { onUnlinkFolder(folderUri) }
                                                )
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                "Scanned for games & art",
                                                style = sans(uSp * 1.1f, 600, OverclockedColors.TextMuted),
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1
                                            )
                                            ShelfPill(label = "Add folder", pressed = false, unit = unit, onClick = onPickFolder)
                                        }
                                    }
                                }
                            }
                            item(key = "options-tile") {
                                ConsoleUnderlineChoice(
                                    label = "Tile width",
                                    description = "How wide each game tile sits",
                                    options = listOf("1x", "2x", "3x"),
                                    selected = "${tileSpan}x",
                                    firstFocus = null,
                                    onSelect = { label -> onTileSpanSelected(label.removeSuffix("x").toInt()) },
                                )
                            }
                        }
                        ModalHints(optionsHints(), Modifier.padding(top = unit * 0.4f))
                    }
                }
            }
        }
    }
    if (reportPickerOpen) {
        CompatReportPicker(
            title = "Report how a game ran",
            games = games,
            playtime = playtime,
            onPick = { game ->
                reportPickerOpen = false
                onReportCompat(game)
            },
            onDismiss = { reportPickerOpen = false },
        )
    }
}

/** Right-aligned meta value + label beside a shelf title. */
@Composable
private fun ConsoleMetaCell(label: String, value: String, unit: Dp, uSp: Float) {
    Column(horizontalAlignment = Alignment.End) {
        Text(
            value,
            style = sans(uSp * 1.5f, 800, OverclockedColors.TextPrimary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            label,
            style = mono(uSp * 0.95f, 600, OverclockedColors.TextMuted, 0.18f),
            maxLines = 1
        )
    }
}

/** One Console setup row in the landing rail: label, sub, value chip. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConsoleSetupRow(
    label: String,
    sub: String,
    chip: String,
    unit: Dp,
    uSp: Float,
    onClick: () -> Unit,
    // Note 4: Y on a setup row is console-level, so it opens
    // console options (Y on a game opens Shelf Shift instead).
    onYPress: () -> Unit = {}
) {
    val accent = LocalAccentColor.current
    var focused by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .onPreviewKeyEvent { e ->
                    if (e.key != Key.ButtonY) return@onPreviewKeyEvent false
                    if (e.type == KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) onYPress()
                    true
                }
                .onFocusChanged { focused = it.isFocused }
                .focusOutline(focused = focused)
                .foundationClickable(
                    indication = null,
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    onClick = onClick
                )
                .padding(vertical = unit * 0.85f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    label,
                    style = sans(uSp * 1.28f, 600, if (focused) Color.White else OverclockedColors.TextPrimary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    sub,
                    style = sans(uSp * 1.05f, 500, OverclockedColors.TextMuted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                chip,
                style = sans(uSp * 1.15f, 600, accent),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "›",
                style = sans(uSp * 1.4f, 500, Color(0xFF77757F)),
                modifier = Modifier.padding(start = unit * 0.45f)
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.07f))
        )
    }
}

/** Builds the dual-screen hero for a game from the library's art and playtime maps. */
internal fun dualHeroFor(
    game: GameEntry,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    gameLogoArtwork: Map<String, String> = emptyMap(),
): com.overclocked.launcher.data.DualHero {
    val pt = if (game.id.startsWith("app:")) playtime[game.id] else playtime["game:" + game.id]
    return com.overclocked.launcher.data.DualHero(
        id = game.id,
        title = game.title,
        platform = game.system.label,
        heroArtPath = gameHeroArtwork[game.id],
        boxArtPath = gameArtwork[game.id],
        logoArtPath = gameLogoArtwork[game.id],
        playtimeMinutes = pt?.totalMinutes ?: 0,
        lastPlayedEpochMs = pt?.lastPlayedEpochMs ?: 0,
    )
}

/** 0.6.0 dual screen: Console Picker publishes its highlighted console while dual screen is active. */
@Composable
private fun DualConsolePickerScene(
    focusedSystem: GameSystem?,
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    consoleArtwork: Map<String, String>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    emulatorLabelForSystem: (GameSystem) -> String,
    onOpen: (GameSystem) -> Unit,
    onOpenOptions: (GameSystem) -> Unit,
) {
    val dualActive by com.overclocked.launcher.data.DualScreenBus.active.collectAsState()
    val system = focusedSystem
    val owner = remember { Any() }
    val open by rememberUpdatedState(onOpen)
    val options by rememberUpdatedState(onOpenOptions)
    val scene = if (!dualActive || system == null) null else {
        val sg = games.filter { it.system == system }
        val recents = consoleRecents(sg, playtime, 4)
        val samples = (recents + sg.filter { it !in recents }).take(4)
        com.overclocked.launcher.data.DualScene.ConsolePicker(
            system = system,
            name = system.label,
            shortName = consoleShortName(system),
            emulatorLabel = emulatorLabelForSystem(system),
            gamesCount = sg.size,
            playtimeMinutes = sg.sumOf { (playtime["game:" + it.id] ?: playtime[it.id])?.totalMinutes ?: 0 },
            lastPlayedText = consoleLastPlayedText(sg, playtime),
            artworkPath = consoleArtwork[system.name],
            samples = samples.map { dualHeroFor(it, playtime, gameArtwork, gameHeroArtwork) },
            onOpen = { open(system) },
            onOptions = { options(system) },
        )
    }
    val key = scene?.copy(onOpen = {}, onOptions = {})
    androidx.compose.runtime.SideEffect {
        if (scene != null) com.overclocked.launcher.data.DualScreenBus.claim(owner, scene)
        else com.overclocked.launcher.data.DualScreenBus.release(owner)
    }
    androidx.compose.runtime.DisposableEffect(owner) {
        onDispose { com.overclocked.launcher.data.DualScreenBus.release(owner) }
    }
}

/** 0.6.0 dual screen: Console Detail publishes the opened console and its focused game. */
@Composable
private fun DualConsoleDetailScene(
    system: GameSystem,
    games: List<GameEntry>,
    playtime: Map<String, PlaytimeEntry>,
    gameArtwork: Map<String, String>,
    gameHeroArtwork: Map<String, String>,
    gameLogoArtwork: Map<String, String>,
    beatenGameIds: Set<String>,
    emulatorLabel: String,
    foldersLabel: String,
    profileLabel: String,
    profileValue: String,
    tileSpan: Int,
    onLaunchGame: (GameEntry) -> Unit,
    onShelfShift: (GameEntry) -> Unit,
    onToggleBeaten: (GameEntry) -> Unit,
    onHide: (GameEntry) -> Unit,
    onSetup: () -> Unit,
) {
    val dualActive by com.overclocked.launcher.data.DualScreenBus.active.collectAsState()
    val hover by com.overclocked.launcher.data.DualScreenBus.hover.collectAsState()
    val owner = remember { Any() }
    val launch by rememberUpdatedState(onLaunchGame)
    val shelf by rememberUpdatedState(onShelfShift)
    val beaten by rememberUpdatedState(onToggleBeaten)
    val hide by rememberUpdatedState(onHide)
    val setup by rememberUpdatedState(onSetup)
    val byId by rememberUpdatedState(games)
    val focusedGame = games.firstOrNull { it.id == hover?.id }
        ?: consoleRecents(games, playtime, 1).firstOrNull()
        ?: games.firstOrNull()
    val scene = if (!dualActive) null else com.overclocked.launcher.data.DualScene.ConsoleDetail(
        system = system,
        name = system.label,
        shortName = consoleShortName(system),
        emulatorLabel = emulatorLabel,
        gamesCount = games.size,
        foldersLabel = foldersLabel,
        profileLabel = profileLabel,
        profileValue = profileValue,
        tileSpan = tileSpan,
        focused = focusedGame?.let { dualHeroFor(it, playtime, gameArtwork, gameHeroArtwork, gameLogoArtwork) },
        focusedBeaten = focusedGame != null && focusedGame.id in beatenGameIds,
        onPlay = { id -> byId.firstOrNull { it.id == id }?.let { launch(it) } },
        onShelfShift = { id -> byId.firstOrNull { it.id == id }?.let { shelf(it) } },
        onToggleBeaten = { id -> byId.firstOrNull { it.id == id }?.let { beaten(it) } },
        onHide = { id -> byId.firstOrNull { it.id == id }?.let { hide(it) } },
        onSetup = { setup() },
    )
    val key = scene?.copy(onPlay = {}, onShelfShift = {}, onToggleBeaten = {}, onHide = {}, onSetup = {})
    androidx.compose.runtime.SideEffect {
        if (scene != null) com.overclocked.launcher.data.DualScreenBus.claim(owner, scene)
        else com.overclocked.launcher.data.DualScreenBus.release(owner)
    }
    androidx.compose.runtime.DisposableEffect(owner) {
        onDispose { com.overclocked.launcher.data.DualScreenBus.release(owner) }
    }
}

@Composable
internal fun ConsoleUnderlineChoice(
    label: String,
    options: List<String>,
    selected: String,
    firstFocus: androidx.compose.ui.focus.FocusRequester?,
    onSelect: (String) -> Unit,
    description: String = "",
) {
    val accent = LocalAccentColor.current
    var rowFocused by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .onFocusChanged { rowFocused = it.hasFocus }
            .background(if (rowFocused) accent.copy(alpha = 0.14f) else Color.Transparent)
            .drawBehind {
                if (rowFocused) drawRect(accent, size = androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height))
                drawLine(Color.White.copy(alpha = 0.08f), androidx.compose.ui.geometry.Offset(0f, size.height), androidx.compose.ui.geometry.Offset(size.width, size.height))
            }
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = sans(16f, 700, OverclockedColors.TextPrimary))
            if (description.isNotBlank()) Text(description, style = sans(12f, 500, OverclockedColors.TextMuted))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            options.forEachIndexed { index, option ->
                val on = option == selected
                androidx.compose.runtime.CompositionLocalProvider(
                    com.overclocked.launcher.ui.theme.LocalFocusOutlineStyle provides com.overclocked.launcher.data.FocusOutlineStyle.CORNERS
                ) {
                    Text(
                        option,
                        style = sans(15f, 600, if (on) accent else OverclockedColors.TextMuted),
                        modifier = Modifier
                            .then(if (index == 0 && firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier)
                            .focusOutline(cornerRadius = 4.dp, outset = 3.dp)
                            .clickable { onSelect(option) }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .then(
                                if (on) Modifier.drawBehind {
                                    drawRect(
                                        accent,
                                        topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - 3.dp.toPx()),
                                        size = androidx.compose.ui.geometry.Size(size.width, 3.dp.toPx()),
                                    )
                                } else Modifier
                            ),
                    )
                }
            }
        }
    }
}
