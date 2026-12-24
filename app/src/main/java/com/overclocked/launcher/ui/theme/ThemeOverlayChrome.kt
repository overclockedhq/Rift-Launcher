package com.overclocked.launcher.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.data.RiftThemePack

/**
 * Friends and Notifications overlay chrome. Stock Rift Glass keeps the
 * existing glass panel. Every other theme, including widget-only layouts
 * and remixes, restyles these two menus in that theme's own language.
 */
data class OverlayChrome(
    val themed: Boolean,
    val base: String,
    val panelShape: Shape,
    val rowShape: Shape,
    val chipShape: Shape,
    val panelFill: Color,
    val rowFill: Color,
    val border: Color,
    val borderWidth: Dp,
    val ink: Color,
    val muted: Color,
    val themeAccent: Color,
    val scrim: Color,
    val morphRadius: Dp,
    val friendsTitle: String,
    val friendsHint: String,
    val notesTitle: String,
    val notesFooterClear: String,
    val friendsFooter: String,
    val monoTitles: Boolean,
)

val LocalOverlayChrome = staticCompositionLocalOf { glassOverlayChrome() }

fun glassOverlayChrome(): OverlayChrome = OverlayChrome(
    themed = false,
    base = "glass",
    panelShape = RoundedCornerShape(28.dp),
    rowShape = RoundedCornerShape(14.dp),
    chipShape = RoundedCornerShape(14.dp),
    panelFill = Color(0xFF121116),
    rowFill = Color(0x8C1C1B21),
    border = Color(0x1CFFFFFF),
    borderWidth = 1.dp,
    ink = Color(0xFFF3F3F6),
    muted = Color(0xFFA6A8B3),
    themeAccent = Color(0xFFE05C5C),
    scrim = Color(0x80080710),
    morphRadius = 28.dp,
    friendsTitle = "Friends",
    friendsHint = "L2 or B to close · L1 / R1 to switch tabs",
    notesTitle = "Notifications",
    notesFooterClear = "Clear all",
    friendsFooter = "L2 · Friends",
    monoTitles = false,
)

fun overlayChromeFor(pack: RiftThemePack, userAccent: Color): OverlayChrome {
    return when (themeBaseId(pack)) {
        "cyber" -> OverlayChrome(
            themed = true,
            base = "cyber",
            panelShape = ChamferShape(14.dp),
            rowShape = ChamferShape(8.dp),
            chipShape = ChamferShape(6.dp),
            panelFill = Color(0xF207060F),
            rowFill = Color(0xE0121026),
            border = Color(0xFF00F0FF).copy(alpha = 0.62f),
            borderWidth = 1.5.dp,
            ink = Color(0xFFF4F6FF),
            muted = Color(0xFF9AA3C7),
            themeAccent = userAccent,
            scrim = Color(0xCC07060F),
            morphRadius = 0.dp,
            friendsTitle = "// FRIENDS_NET",
            friendsHint = "L2 or B closes. L1 / R1 switches Steam and Discord",
            notesTitle = "// NOTIF_QUEUE",
            notesFooterClear = "PURGE",
            friendsFooter = "L2  FRIENDS_NET",
            monoTitles = true,
        )
        "aero" -> OverlayChrome(
            themed = true,
            base = "aero",
            panelShape = RoundedCornerShape(22.dp),
            rowShape = RoundedCornerShape(16.dp),
            chipShape = RoundedCornerShape(18.dp),
            panelFill = Color(0xF00C2348),
            rowFill = Color(0xCC143C6E),
            border = Color(0xD6E8F7FF),
            borderWidth = 1.dp,
            ink = Color(0xFFF4FBFF),
            muted = Color(0xFFB9D4EA),
            themeAccent = userAccent,
            scrim = Color(0x9908162E),
            morphRadius = 22.dp,
            friendsTitle = "Friends",
            friendsHint = "L2 or B to close. L1 / R1 to switch lists",
            notesTitle = "Notifications",
            notesFooterClear = "Clear all",
            friendsFooter = "L2  Friends",
            monoTitles = false,
        )
        "bit" -> OverlayChrome(
            themed = true,
            base = "bit",
            panelShape = RoundedCornerShape(0.dp),
            rowShape = RoundedCornerShape(0.dp),
            chipShape = RoundedCornerShape(0.dp),
            panelFill = Color(0xFF161C40),
            rowFill = Color(0xFF1F2755),
            border = Color(0xFFF2E9C9),
            borderWidth = 2.dp,
            ink = Color(0xFFFFF7DC),
            muted = Color(0xFFB9C0E6),
            themeAccent = userAccent,
            scrim = Color(0xCC0D1126),
            morphRadius = 0.dp,
            friendsTitle = "FRIENDS",
            friendsHint = "L2 OR B TO CLOSE. L1 / R1 TO SWITCH",
            notesTitle = "ALERTS",
            notesFooterClear = "CLEAR ALL",
            friendsFooter = "L2  FRIENDS",
            monoTitles = true,
        )
        "field" -> OverlayChrome(
            themed = true,
            base = "field",
            panelShape = RoundedCornerShape(4.dp),
            rowShape = RoundedCornerShape(4.dp),
            chipShape = RoundedCornerShape(4.dp),
            panelFill = Color(0xFF222428),
            rowFill = Color(0xFF2A2D31),
            border = Color(0x33FFFFFF),
            borderWidth = 1.dp,
            ink = Color(0xFFECEAE4),
            muted = Color(0xFFA3A29C),
            themeAccent = userAccent,
            scrim = Color(0xCC151618),
            morphRadius = 4.dp,
            friendsTitle = "CONTACTS",
            friendsHint = "L2 or B to close. L1 / R1 to switch channels",
            notesTitle = "ALERT LOG",
            notesFooterClear = "CLEAR LOG",
            friendsFooter = "L2  CONTACTS",
            monoTitles = true,
        )
        "zine" -> OverlayChrome(
            themed = true,
            base = "zine",
            panelShape = RoundedCornerShape(0.dp),
            rowShape = RoundedCornerShape(0.dp),
            chipShape = RoundedCornerShape(0.dp),
            panelFill = Color(0xFFFBF8F2),
            rowFill = Color(0xFFFFFFFF),
            border = Color(0xFF141311),
            borderWidth = 2.dp,
            ink = Color(0xFF141311),
            muted = Color(0xFF4A4740),
            themeAccent = userAccent,
            scrim = Color(0x99141311),
            morphRadius = 0.dp,
            friendsTitle = "Friends",
            friendsHint = "L2 or B to close. L1 / R1 to switch pages",
            notesTitle = "Notices",
            notesFooterClear = "Clear all",
            friendsFooter = "L2  Friends",
            monoTitles = false,
        )
        else -> glassOverlayChrome()
    }
}

@Composable
fun rememberOverlayChrome(
    pack: RiftThemePack = LocalRiftTheme.current,
    userAccent: Color = LocalAccentColor.current,
): OverlayChrome = overlayChromeFor(pack, userAccent)

@Composable
fun overlayCardShape(fallbackRadius: Dp): Shape {
    val chrome = LocalOverlayChrome.current
    return if (chrome.themed) chrome.rowShape else RoundedCornerShape(fallbackRadius)
}

@Composable
fun Modifier.themedOverlayCard(
    fallbackRadius: Dp,
    fallbackFill: Color,
    fallbackBorder: Color,
): Modifier {
    val chrome = LocalOverlayChrome.current
    val shape = if (chrome.themed) chrome.rowShape else RoundedCornerShape(fallbackRadius)
    val fill = if (chrome.themed) chrome.rowFill else fallbackFill
    val line = if (chrome.themed) chrome.border else fallbackBorder
    val width = if (chrome.themed) chrome.borderWidth else 1.dp
    return this.background(fill, shape).border(width, line, shape)
}
