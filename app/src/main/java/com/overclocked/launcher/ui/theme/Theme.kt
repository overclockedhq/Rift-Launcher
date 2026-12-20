package com.overclocked.launcher.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp

/** Overclocked house palette (matches overclockedhq.com). */
object OverclockedColors {
    val Background = Color(0xFF121116)
    val Card = Color(0xFF1C1B21)
    val CardElevated = Color(0xFF24232B)
    /** Default accent — the user can change it in Settings → Colors. */
    val Pink = Color(0xFFC258A0)
    val TextPrimary = Color(0xFFF2F0F5)
    val TextMuted = Color(0xFF9A98A6)
    val Ok = Color(0xFF57C785)
    val Warn = Color(0xFFE8C15A)
    val Bad = Color(0xFFE05C5C)
}

/**
 * The live accent color, provided by MainActivity from the persisted
 * Settings choice (default [OverclockedColors.Pink]). Every accent
 * surface in the app reads this, so changing the color in Settings
 * restyles the whole launcher at once.
 */
val LocalAccentColor = staticCompositionLocalOf { OverclockedColors.Pink }

/**
 * Tile transparency (v0.1.7, item 9): 1.0 is fully solid, 0.0 fully
 * see-through. Provided by MainActivity around the home and Games-tab
 * content only, from the persisted Settings choice. ONLY tile
 * backgrounds read this (via [tileCardColor] /
 * [tileCardElevatedColor]) — screens, sheets, dialogs and the dock
 * keep their own solid colors, so the setting can never leak into a
 * full screen: the Permissions & Setup screen stays opaque (item 2).
 */
// B63: compositionLocalOf (not static) so a change reaches readers inside
// dialogs (the social panel) without a full recomposition.
val LocalTileAlpha = androidx.compose.runtime.compositionLocalOf { 1f }

/** Build 37: the "Reduce effects" setting. Tiles draw fully solid (no blending over the wallpaper). */
val LocalReduceEffects = staticCompositionLocalOf { false }

/**
 * Solid tiles setting: tiles render fully opaque (alpha 1.0),
 * ignoring the tile-transparency slider. Provided by
 * MainActivity at the root; read by the tile color helpers and
 * the social panel background — the same surfaces
 * [LocalTileAlpha] reaches.
 */
val LocalSolidTiles = staticCompositionLocalOf { false }

/** Tile background color: the card color at the tile-transparency setting. */
@Composable
fun tileCardColor(): Color =
    if (LocalReduceEffects.current || LocalSolidTiles.current) GlassTile.copy(alpha = 1f)
    else GlassTile.copy(alpha = GlassTile.alpha * LocalTileAlpha.current)

/**
 * v0.3.0 glass tile: the redesign's rgba(22,21,27,.78) over the wallpaper.
 * Tile transparency still scales it (1.0 = this glass, 0 = see-through).
 */
val GlassTile = Color(0xC716151B)

/** v0.3.0 hairline tile border, rgba(255,255,255,.08). */
val TileBorder = androidx.compose.foundation.BorderStroke(1.dp, Color(0x14FFFFFF))

/**
 * Home refresh glass frame (Dec 19, 2026): the shared widget
 * surface from the approved mockup — a 160° linear gradient
 * rgba(28,28,37,.88) -> rgba(17,17,23,.92), a white 11%
 * hairline, and a 16dp radius. Home-only: [tileCardColor] and
 * [TileBorder] stay as they are for the Games tab and every
 * other tile surface, so this restyle cannot leak off Home.
 * The gradient's alpha scales with [LocalTileAlpha] exactly
 * like [tileCardColor] does (solid under [LocalReduceEffects]
 * / [LocalSolidTiles]).
 */
val HomeWidgetRadius = 20.dp

/** Glass gradient stops at their mockup alphas (before tile-transparency scaling). */
val HomeGlassTop = Color(0xE01C1C25)
val HomeGlassBottom = Color(0xEB111117)

/** Glass hairline, rgba(255,255,255,.11). */
val HomeGlassBorder = androidx.compose.foundation.BorderStroke(1.dp, Color(0x1CFFFFFF))

/** Glass gradient top stop at the tile-transparency setting. */
@Composable
fun homeGlassTopColor(): Color =
    if (LocalReduceEffects.current || LocalSolidTiles.current) HomeGlassTop.copy(alpha = 1f)
    else HomeGlassTop.copy(alpha = HomeGlassTop.alpha * LocalTileAlpha.current)

/** Glass gradient bottom stop at the tile-transparency setting. */
@Composable
fun homeGlassBottomColor(): Color =
    if (LocalReduceEffects.current || LocalSolidTiles.current) HomeGlassBottom.copy(alpha = 1f)
    else HomeGlassBottom.copy(alpha = HomeGlassBottom.alpha * LocalTileAlpha.current)

/**
 * The glass fill: the mockup's 160° gradient (mostly downward,
 * leaning right) plus the top highlight hairline. Drawn behind
 * the card's content; pair with [HomeGlassBorder] on the card
 * itself (or [homeGlassBorderOverlay] over full-bleed art).
 */
@Composable
fun Modifier.homeGlassBackground(): Modifier {
    val top = homeGlassTopColor()
    val bottom = homeGlassBottomColor()
    return this.drawBehind {
        drawRect(
            brush = androidx.compose.ui.graphics.Brush.linearGradient(
                colors = listOf(top, bottom),
                start = androidx.compose.ui.geometry.Offset(0f, 0f),
                end = androidx.compose.ui.geometry.Offset(size.width * 0.36f, size.height),
            )
        )
        // Top highlight: a hairline of light along the top edge,
        // inset past the corner radius so it reads as a sheen,
        // not a second border.
        val inset = HomeWidgetRadius.toPx() * 0.7f
        drawRect(
            color = Color.White.copy(alpha = 0.14f),
            topLeft = androidx.compose.ui.geometry.Offset(inset, 0f),
            size = androidx.compose.ui.geometry.Size(size.width - inset * 2f, 1.5f),
        )
    }
}

/**
 * The glass hairline + top highlight drawn OVER content, for
 * art tiles whose full-bleed artwork would otherwise cover
 * the card border.
 */
fun Modifier.homeGlassBorderOverlay(cornerRadius: androidx.compose.ui.unit.Dp = HomeWidgetRadius): Modifier = this.drawWithContent {
    drawContent()
    val radius = cornerRadius.toPx()
    drawRoundRect(
        color = Color.White.copy(alpha = 0.11f),
        topLeft = androidx.compose.ui.geometry.Offset(0.5f, 0.5f),
        size = androidx.compose.ui.geometry.Size(size.width - 1f, size.height - 1f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius),
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1f),
    )
    val inset = radius * 0.7f
    drawRect(
        color = Color.White.copy(alpha = 0.14f),
        topLeft = androidx.compose.ui.geometry.Offset(inset, 0f),
        size = androidx.compose.ui.geometry.Size(size.width - inset * 2f, 1.5f),
    )
}

/** Elevated tile background color, at the tile-transparency setting. */
@Composable
fun tileCardElevatedColor(): Color =
    Color(0xD024232B).copy(alpha = if (LocalReduceEffects.current || LocalSolidTiles.current) 1f else 0.82f * LocalTileAlpha.current)

/** A darker shade of a color (used for icon tiles / secondary accent). */
fun Color.darker(factor: Float = 0.55f): Color =
    Color(red * factor, green * factor, blue * factor, alpha)

/** Text color that stays readable on top of an accent background (dark text on light accents). */
fun Color.readableOn(): Color =
    if (luminance() > 0.6f) Color(0xFF121116) else Color.White

/** The launcher color scheme for a given accent color. */
fun overclockedColorScheme(accent: Color): ColorScheme = darkColorScheme(
    primary = accent,
    onPrimary = accent.readableOn(),
    background = OverclockedColors.Background,
    onBackground = OverclockedColors.TextPrimary,
    surface = OverclockedColors.Card,
    onSurface = OverclockedColors.TextPrimary,
    surfaceVariant = OverclockedColors.CardElevated,
    onSurfaceVariant = OverclockedColors.TextMuted,
    secondary = accent.darker()
)

/**
 * Font system C (Dec 2026): Space Grotesk for display/headline/title,
 * Plus Jakarta Sans for body and button labels, JetBrains Mono
 * (uppercase, tracked) for kickers and small labels. Sizes and
 * weights are unchanged from the previous system; Space Grotesk has
 * no ExtraBold, so title weights resolve to its Bold.
 */
private val Base = Typography()
private fun TextStyle.riftTitle() = copy(fontFamily = com.overclocked.launcher.controlcenter.RiftTitleFont)
private fun TextStyle.riftBody() = copy(fontFamily = com.overclocked.launcher.controlcenter.RiftBodyFont)
val OverclockedTypography = Typography(
    displayLarge = Base.displayLarge.riftTitle().copy(fontWeight = FontWeight.ExtraBold),
    displayMedium = Base.displayMedium.riftTitle().copy(fontWeight = FontWeight.ExtraBold),
    displaySmall = Base.displaySmall.riftTitle().copy(fontWeight = FontWeight.ExtraBold),
    headlineLarge = Base.headlineLarge.riftTitle().copy(fontWeight = FontWeight.ExtraBold),
    headlineMedium = Base.headlineMedium.riftTitle().copy(fontWeight = FontWeight.ExtraBold),
    headlineSmall = Base.headlineSmall.riftTitle().copy(fontWeight = FontWeight.ExtraBold),
    titleLarge = TextStyle(
        fontFamily = com.overclocked.launcher.controlcenter.RiftTitleFont,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 26.sp,
        letterSpacing = 0.3.sp
    ),
    titleMedium = TextStyle(
        fontFamily = com.overclocked.launcher.controlcenter.RiftTitleFont,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 18.sp
    ),
    titleSmall = Base.titleSmall.riftTitle().copy(fontWeight = FontWeight.ExtraBold),
    bodyLarge = TextStyle(fontFamily = com.overclocked.launcher.controlcenter.RiftBodyFont, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    bodyMedium = TextStyle(fontFamily = com.overclocked.launcher.controlcenter.RiftBodyFont, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    bodySmall = Base.bodySmall.riftBody().copy(fontWeight = FontWeight.SemiBold),
    labelLarge = Base.labelLarge.riftBody().copy(fontWeight = FontWeight.ExtraBold),
    labelSmall = TextStyle(
        fontFamily = com.overclocked.launcher.controlcenter.RiftMonoFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        letterSpacing = 1.5.sp
    ),
    labelMedium = TextStyle(
        fontFamily = com.overclocked.launcher.controlcenter.RiftMonoFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        letterSpacing = 1.6.sp
    )
)
