package com.overclocked.launcher.controlcenter

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.overclocked.launcher.R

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
    val DefaultAccent = Color(0xFFC258A0)

    /** Accent swatches offered in edit mode, in mockup order. */
    val Swatches = listOf(
        Color(0xFFC258A0), Color(0xFFE05C5C), Color(0xFFE8C15A),
        Color(0xFF57C785), Color(0xFF5B8DEF), Color(0xFFF27A4C),
    )
}

val LocalCcAccent = staticCompositionLocalOf { Cc.DefaultAccent }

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
 * Loaded through the downloadable Google Fonts provider, so the APK
 * carries no extra font binaries; the fonts download once through
 * Google Play services and are cached after that. Until a download
 * lands (or on a device without Play services) Compose falls back to
 * the platform sans, so first paint after an update can briefly show
 * the fallback before the house fonts swap in. [Manrope] and
 * [PlexMono] stay bundled in res/font as the previous system and as
 * the swap-in target if bundled files are preferred later.
 * Space Grotesk tops out at Bold (700); ExtraBold requests resolve
 * to Bold.
 */
val RiftFontProvider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs
)

/** Title role: screen/widget/game headings. */
val RiftTitleFont = FontFamily(
    Font(GoogleFont("Space Grotesk"), RiftFontProvider, FontWeight.Normal),
    Font(GoogleFont("Space Grotesk"), RiftFontProvider, FontWeight.Medium),
    Font(GoogleFont("Space Grotesk"), RiftFontProvider, FontWeight.SemiBold),
    Font(GoogleFont("Space Grotesk"), RiftFontProvider, FontWeight.Bold),
)

/** Button + body role: pill/chip labels, settings text, paragraphs. */
val RiftBodyFont = FontFamily(
    Font(GoogleFont("Plus Jakarta Sans"), RiftFontProvider, FontWeight.Normal),
    Font(GoogleFont("Plus Jakarta Sans"), RiftFontProvider, FontWeight.Medium),
    Font(GoogleFont("Plus Jakarta Sans"), RiftFontProvider, FontWeight.SemiBold),
    Font(GoogleFont("Plus Jakarta Sans"), RiftFontProvider, FontWeight.Bold),
    Font(GoogleFont("Plus Jakarta Sans"), RiftFontProvider, FontWeight.ExtraBold),
)

/** Mono role: stats, numbers, kickers, axis labels. */
val RiftMonoFont = FontFamily(
    Font(GoogleFont("JetBrains Mono"), RiftFontProvider, FontWeight.Normal),
    Font(GoogleFont("JetBrains Mono"), RiftFontProvider, FontWeight.Medium),
    Font(GoogleFont("JetBrains Mono"), RiftFontProvider, FontWeight.SemiBold),
    Font(GoogleFont("JetBrains Mono"), RiftFontProvider, FontWeight.Bold),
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
