package com.overclocked.launcher.controlcenter

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.overclocked.overlaycore.R

/**
 * Control center design tokens, copied 1:1 from
 * overclocked-launcher-design/control-center/styles.css. The panel is laid
 * out in "mockup pixels": [ControlCenterScale] swaps LocalDensity so that
 * 1.dp == 1 CSS px of the 1920x1080 mockup on any screen, which is what
 * makes the on-device panel match the reference PNGs.
 */
object Cc {
    val Bg = Color(0xFF121116)
    val Card = Color(0xFF1C1B21)
    val Card2 = Color(0xFF24232B)
    val Ink = Color(0xFFF2F0F5)
    val Muted = Color(0xFF9A98A6)
    val Faint = Color(0xFF6F6880)
    val Line = Color(0x14FFFFFF) // rgba(255,255,255,.08)
    val Ok = Color(0xFF57C785)
    val Warn = Color(0xFFE8C15A)
    val Bad = Color(0xFFE05C5C)
    val Blue = Color(0xFF5B8DEF)
    val Fan = Color(0xFF7EC8FF)
    val Track = Color(0xFF141318)
    val SegBg = Color(0xFF18171D)
    val OrbOff = Color(0xFF2C2B33)
    val Inner = Color(0xFF17161C)
    /** Rift coral #E05A4E — the fresh-install default accent. */
    val DefaultAccent = Color(0xFFE05A4E)

    /** Accent swatches offered in edit mode, in mockup order. */
    val Swatches = listOf(
        Color(0xFFE05A4E), Color(0xFFC258A0), Color(0xFFE05C5C), Color(0xFFE8C15A),
        Color(0xFF57C785), Color(0xFF5B8DEF), Color(0xFFF27A4C),
    )
}

val LocalCcAccent = staticCompositionLocalOf { Cc.DefaultAccent }

/** True while the glass-theme Control Center refresh is drawing. */
val LocalCcRefresh = staticCompositionLocalOf { false }

/** Reduce effects / reduced motion: skip Control Center entrance and tick animations. */
val LocalCcReduceMotion = staticCompositionLocalOf { false }

/** Live host flags used by the Control Center window scale and glass refresh. */
object CcRefreshFlags {
    @Volatile var glass: Boolean = true
    @Volatile var uiSize: Float = 1f
    @Volatile var reduceMotion: Boolean = false
}

fun ccMockScale(dm: android.util.DisplayMetrics): Float {
    val base = maxOf(dm.widthPixels, dm.heightPixels) / 1920f
    return if (CcRefreshFlags.glass) base * CcRefreshFlags.uiSize.coerceAtLeast(0.1f)
    else base * 1.45f
}

/** Dual screen: false hides the control center's own status pill when it is embedded on the bottom screen. */
val LocalCcShowStatusPill = staticCompositionLocalOf { true }

val Manrope = FontFamily(
    Font(R.font.manrope_400, FontWeight.Normal),
    Font(R.font.manrope_500, FontWeight.Medium),
    Font(R.font.manrope_600, FontWeight.SemiBold),
    Font(R.font.manrope_700, FontWeight.Bold),
    Font(R.font.manrope_800, FontWeight.ExtraBold),
)

val PlexMono = FontFamily(
    Font(R.font.ibm_plex_mono_400, FontWeight.Normal),
    Font(R.font.ibm_plex_mono_500, FontWeight.Medium),
    Font(R.font.ibm_plex_mono_600, FontWeight.SemiBold),
)

/**
 * Font system C (picked from the Rift font mockups, Dec 2026):
 * Space Grotesk for titles, Plus Jakarta Sans for buttons and body,
 * JetBrains Mono for numbers and kickers.
 *
 * Bundled as TTFs in res/font (same pattern as [Manrope] and
 * [PlexMono]), so the house fonts render instantly at first paint
 * and on devices without Google Play services — no runtime
 * download. All three families are SIL OFL 1.1; license texts live
 * in the repo-root licenses/ folder. Space Grotesk tops out at
 * Bold (700); ExtraBold requests resolve to Bold.
 */

/** Title role: screen/widget/game headings. */
val DefaultRiftTitleFont = FontFamily(
    Font(R.font.space_grotesk_400, FontWeight.Normal),
    Font(R.font.space_grotesk_500, FontWeight.Medium),
    Font(R.font.space_grotesk_600, FontWeight.SemiBold),
    Font(R.font.space_grotesk_700, FontWeight.Bold),
)

/** Button + body role: pill/chip labels, settings text, paragraphs. */
val DefaultRiftBodyFont = FontFamily(
    Font(R.font.plus_jakarta_sans_400, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_500, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_600, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_700, FontWeight.Bold),
    Font(R.font.plus_jakarta_sans_800, FontWeight.ExtraBold),
)

/** Live title family. Font system C until a custom title font is applied. */
var RiftTitleFont: FontFamily = DefaultRiftTitleFont

/** Live body family. Font system C until a custom body font is applied. */
var RiftBodyFont: FontFamily = DefaultRiftBodyFont

/** Mono role: stats, numbers, kickers, axis labels. */
val RiftMonoFont = FontFamily(
    Font(R.font.jetbrains_mono_400, FontWeight.Normal),
    Font(R.font.jetbrains_mono_500, FontWeight.Medium),
    Font(R.font.jetbrains_mono_600, FontWeight.SemiBold),
    Font(R.font.jetbrains_mono_700, FontWeight.Bold),
)

/** Title style (Space Grotesk): headings, widget titles, game titles. */
fun riftTitle(size: Float, weight: Int, color: Color = Cc.Ink, lineHeight: Float? = null) = TextStyle(
    fontFamily = RiftTitleFont,
    fontSize = size.sp,
    fontWeight = FontWeight(weight),
    color = color,
    lineHeight = lineHeight?.let { (size * it).sp } ?: TextUnit.Unspecified,
)

fun sans(size: Float, weight: Int, color: Color = Cc.Ink, lineHeight: Float? = null) = TextStyle(
    fontFamily = RiftBodyFont,
    fontSize = size.sp,
    fontWeight = FontWeight(weight),
    color = color,
    lineHeight = lineHeight?.let { (size * it).sp } ?: TextUnit.Unspecified,
)

fun mono(size: Float, weight: Int = 500, color: Color = Cc.Muted, spacingEm: Float = 0f) = TextStyle(
    fontFamily = RiftMonoFont,
    fontSize = size.sp,
    fontWeight = FontWeight(weight),
    color = color,
    letterSpacing = spacingEm.em,
)
