package com.overclocked.launcher.ui.screens

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.ui.theme.ChamferShape
import com.overclocked.launcher.ui.theme.OverclockedColors

/** Skin used when Settings is hosted inside Cyberpunk or Y2K full layouts. */
enum class HostedSettingsSkin { None, Cyber, Y2k }

internal val LocalHostedSettingsSkin = compositionLocalOf { HostedSettingsSkin.None }

@Composable
internal fun hostedSettingsSkin(): HostedSettingsSkin = LocalHostedSettingsSkin.current

internal fun HostedSettingsSkin.cardColor(): Color = when (this) {
    HostedSettingsSkin.Cyber -> Color(0xEE121026)
    HostedSettingsSkin.Y2k -> Color(0xCC0C2348)
    HostedSettingsSkin.None -> OverclockedColors.Card
}

internal fun HostedSettingsSkin.cardBorder(): Color = when (this) {
    HostedSettingsSkin.Cyber -> Color(0x6600F0FF)
    HostedSettingsSkin.Y2k -> Color.White.copy(alpha = 0.35f)
    HostedSettingsSkin.None -> Color.White.copy(alpha = 0.08f)
}

internal fun HostedSettingsSkin.hairline(): Color = when (this) {
    HostedSettingsSkin.Cyber -> Color(0x3300F0FF)
    HostedSettingsSkin.Y2k -> Color.White.copy(alpha = 0.18f)
    HostedSettingsSkin.None -> Color.White.copy(alpha = 0.08f)
}

internal fun HostedSettingsSkin.textPrimary(): Color = when (this) {
    HostedSettingsSkin.Cyber -> Color.White
    HostedSettingsSkin.Y2k -> Color.White
    HostedSettingsSkin.None -> OverclockedColors.TextPrimary
}

internal fun HostedSettingsSkin.textMuted(): Color = when (this) {
    HostedSettingsSkin.Cyber -> Color(0xFF9AA3C7)
    HostedSettingsSkin.Y2k -> Color(0xFFB9D4EA)
    HostedSettingsSkin.None -> OverclockedColors.TextMuted
}

internal fun HostedSettingsSkin.textFaint(): Color = when (this) {
    HostedSettingsSkin.Cyber -> Color(0xFF7E86A8)
    HostedSettingsSkin.Y2k -> Color(0xFF8FB4D4)
    HostedSettingsSkin.None -> SettingsFaint
}

internal fun HostedSettingsSkin.elevated(): Color = when (this) {
    HostedSettingsSkin.Cyber -> Color(0xFF1A2744)
    HostedSettingsSkin.Y2k -> Color(0x66304E78)
    HostedSettingsSkin.None -> SettingsElevated2
}

internal fun HostedSettingsSkin.pageBackground(): Color = when (this) {
    HostedSettingsSkin.Cyber -> Color(0xFF07060F)
    HostedSettingsSkin.Y2k -> Color(0xFF08162E)
    HostedSettingsSkin.None -> OverclockedColors.Background
}

internal fun HostedSettingsSkin.cardShape(): Shape = when (this) {
    HostedSettingsSkin.Cyber -> ChamferShape(10.dp)
    HostedSettingsSkin.Y2k -> RoundedCornerShape(18.dp)
    HostedSettingsSkin.None -> RoundedCornerShape(16.dp)
}

internal fun HostedSettingsSkin.controlShape(): Shape = when (this) {
    HostedSettingsSkin.Cyber -> ChamferShape(6.dp)
    HostedSettingsSkin.Y2k -> RoundedCornerShape(999.dp)
    HostedSettingsSkin.None -> RoundedCornerShape(999.dp)
}

internal fun HostedSettingsSkin.rowShape(): Shape = when (this) {
    HostedSettingsSkin.Cyber -> ChamferShape(0.dp)
    HostedSettingsSkin.Y2k -> RoundedCornerShape(12.dp)
    HostedSettingsSkin.None -> RoundedCornerShape(0.dp)
}

internal fun HostedSettingsSkin.accentFallback(): Color = when (this) {
    HostedSettingsSkin.Cyber -> Color(0xFF00F0FF)
    HostedSettingsSkin.Y2k -> Color(0xFF38E4FF)
    HostedSettingsSkin.None -> Color.Unspecified
}

internal fun HostedSettingsSkin.titleStyle(size: Float, color: Color = textPrimary()): TextStyle = when (this) {
    HostedSettingsSkin.Cyber -> mono(size, 800, color)
    HostedSettingsSkin.Y2k -> sans(size, 800, color)
    HostedSettingsSkin.None -> sans(size, 800, color)
}

internal fun HostedSettingsSkin.bodyStyle(size: Float, weight: Int, color: Color): TextStyle = when (this) {
    HostedSettingsSkin.Cyber -> mono(size, weight, color)
    else -> sans(size, weight, color)
}

internal fun HostedSettingsSkin.groupHeadStyle(accent: Color): TextStyle = when (this) {
    HostedSettingsSkin.Cyber -> mono(10.5f, 800, Color(0xFF00F0FF), spacingEm = 0.12f)
    HostedSettingsSkin.Y2k -> sans(11f, 800, Color(0xFFB9D4EA))
    HostedSettingsSkin.None -> sans(10.5f, 800, accent)
}

internal fun HostedSettingsSkin.searchShape(): Shape = when (this) {
    HostedSettingsSkin.Cyber -> ChamferShape(8.dp)
    HostedSettingsSkin.Y2k -> RoundedCornerShape(999.dp)
    HostedSettingsSkin.None -> RoundedCornerShape(999.dp)
}

internal fun HostedSettingsSkin.toggleTrack(checked: Boolean, accent: Color): Color = when {
    this == HostedSettingsSkin.Cyber && checked -> Color(0xFFFFE14A)
    this == HostedSettingsSkin.Y2k && checked -> Color(0xFF38E4FF)
    checked -> accent
    else -> elevated()
}

internal fun HostedSettingsSkin.selectedRowFill(accent: Color): Color = when (this) {
    HostedSettingsSkin.Cyber -> accent.copy(alpha = 0.16f)
    HostedSettingsSkin.Y2k -> Color(0x8838E4FF)
    HostedSettingsSkin.None -> accent.copy(alpha = 0.16f)
}

internal fun HostedSettingsSkin.rowFocusRadius(): Dp = when (this) {
    HostedSettingsSkin.Cyber -> 0.dp
    HostedSettingsSkin.Y2k -> 12.dp
    HostedSettingsSkin.None -> 0.dp
}

internal const val Y2K_PREFS = "rift_y2k"
internal const val Y2K_EXPANDED_CATEGORIES = "expanded_categories"
internal const val Y2K_STATUS_RADIO = "status_radio"
