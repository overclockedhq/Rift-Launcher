package com.overclocked.launcher.ui.screens.setup

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.readableOn

@Composable
internal fun PermissionArt(id: String, reduced: Boolean) {
    when (id) {
        "home" -> HomeArt()
        "overlay", "lock" -> LockArt()
        "notifications" -> NoticeArt()
        "settings" -> BrightnessArt()
        "dnd" -> QuietArt()
        "bluetooth" -> BluetoothArt(reduced)
        "driver" -> Unit
        "fingerprint" -> CentralIcon(SetupIcon.Finger)
        else -> CentralIcon(SetupIcon.Plus)
    }
}

@Composable
private fun HomeArt() {
    val accent = LocalAccentColor.current
    Box(Modifier.size(440.dp, 320.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(390.dp, 202.dp)
                .rotate(-5f)
                .shadow(28.dp, RoundedCornerShape(48.dp))
                .clip(RoundedCornerShape(48.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF393640), Color(0xFF24232B))))
                .border(1.dp, Color.White.copy(alpha = 0.17f), RoundedCornerShape(48.dp))
                .padding(horizontal = 65.dp, vertical = 18.dp)
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF151419))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Rift", style = setupTitle(15f, 700, SetupText))
                    Box(Modifier.size(7.dp).background(accent, CircleShape))
                }
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1.3f).fillMaxSize().clip(RoundedCornerShape(10.dp)).background(Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.35f)))))
                    Box(Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(10.dp)).background(Brush.linearGradient(listOf(Color(0xFF62596A), Color(0xFF34313E)))))
                    Box(Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(10.dp)).background(Color(0xFF302E39)))
                }
                Row(Modifier.weight(0.35f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(3) { Box(Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(10.dp)).background(Color(0xFF302E39))) }
                }
            }
            Box(Modifier.align(Alignment.CenterStart).offset(x = (-49).dp).size(34.dp).border(5.dp, Color(0xFF17161B), CircleShape).background(Color(0xFF56515E), CircleShape))
            Box(Modifier.align(Alignment.CenterEnd).offset(x = 49.dp).size(34.dp).border(5.dp, Color(0xFF17161B), CircleShape).background(Color(0xFF56515E), CircleShape))
        }
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-8).dp, y = 16.dp)
                .size(70.dp)
                .clip(RoundedCornerShape(23.dp))
                .background(accent)
                .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(23.dp)),
            contentAlignment = Alignment.Center,
        ) { SetupGlyph(SetupIcon.Home, Color(0xFF17151B), size = 34.dp) }
    }
}

@Composable
private fun LockArt() {
    val accent = LocalAccentColor.current
    Box(Modifier.size(440.dp, 320.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .offset(x = (-78).dp, y = (-18).dp)
                .rotate(-13f)
                .size(230.dp, 270.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xFF292630))
                .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(28.dp))
        )
        Column(
            Modifier
                .offset(x = 48.dp, y = 10.dp)
                .rotate(5f)
                .size(230.dp, 270.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.45f).let { Color(0xFF292630) }, Color(0xFF24232B))))
                .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(28.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            SetupGlyph(SetupIcon.Lock, SetupText, size = 40.dp)
            Spacer(Modifier.height(18.dp))
            Text("12:30", style = setupTitle(64f, 600, SetupText))
            Spacer(Modifier.height(18.dp))
            Box(Modifier.size(70.dp, 5.dp).clip(RoundedCornerShape(5.dp)).background(Color.White.copy(alpha = 0.4f)))
        }
    }
}

@Composable
private fun NoticeArt() {
    val accent = LocalAccentColor.current
    Box(Modifier.size(440.dp, 320.dp)) {
        NoticeCard("Notification", 190.dp, SetupIcon.Bell, accent, Modifier.align(Alignment.TopCenter).offset(y = 26.dp).graphicsLayer { scaleX = 0.86f; scaleY = 0.86f; alpha = 0.48f })
        NoticeCard("Notification", 140.dp, SetupIcon.Game, accent, Modifier.align(Alignment.TopCenter).offset(y = 94.dp).graphicsLayer { scaleX = 0.93f; scaleY = 0.93f; alpha = 0.75f })
        NoticeCard("Your notifications", 220.dp, SetupIcon.Bell, accent, Modifier.align(Alignment.TopCenter).offset(y = 171.dp), Color(0xFF34313C))
    }
}

@Composable
private fun NoticeCard(title: String, bar: androidx.compose.ui.unit.Dp, icon: SetupIcon, accent: Color, modifier: Modifier, bg: Color = Color(0xFF2B2932)) {
    Row(
        modifier
            .width(365.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(bg)
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(22.dp))
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(accent.copy(alpha = 0.20f)), contentAlignment = Alignment.Center) {
            SetupGlyph(icon, accent, size = 27.dp)
        }
        Column {
            Text(title, style = setupTitle(21f, 600, SetupText))
            Spacer(Modifier.height(9.dp))
            Box(Modifier.width(bar).height(7.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.15f)))
        }
    }
}

@Composable
private fun BrightnessArt() {
    val accent = LocalAccentColor.current
    Box(Modifier.size(440.dp, 320.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.align(Alignment.TopCenter).padding(top = 18.dp).size(200.dp)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(accent, 49.dp.toPx(), c)
            repeat(8) { i ->
                val a = Math.toRadians((i * 45).toDouble())
                val inner = 76.dp.toPx()
                val outer = 92.dp.toPx()
                drawLine(
                    accent,
                    Offset(c.x + kotlin.math.cos(a).toFloat() * inner, c.y + kotlin.math.sin(a).toFloat() * inner),
                    Offset(c.x + kotlin.math.cos(a).toFloat() * outer, c.y + kotlin.math.sin(a).toFloat() * outer),
                    8.dp.toPx(),
                    StrokeCap.Round,
                )
            }
        }
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 22.dp)
                .size(350.dp, 72.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(Color(0xFF302E38))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(99.dp))
                .padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SetupGlyph(SetupIcon.Sun, SetupText, size = 28.dp)
            Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(9.dp)).background(Color(0xFF494550))) {
                Box(Modifier.fillMaxWidth(0.68f).height(10.dp).background(accent))
                Box(Modifier.align(Alignment.CenterStart).offset(x = 226.dp).size(24.dp).background(SetupText, CircleShape))
            }
        }
    }
}

@Composable
private fun QuietArt() {
    Box(Modifier.size(440.dp, 320.dp), contentAlignment = Alignment.Center) {
        CentralIcon(SetupIcon.Moon, moon = true)
        Text("✦", color = SetupSecondary, modifier = Modifier.align(Alignment.TopStart).offset(72.dp, 65.dp), style = setupSans(30f, 500, SetupSecondary))
        Text("✦", color = SetupSecondary, modifier = Modifier.align(Alignment.TopEnd).offset((-65).dp, 105.dp), style = setupSans(20f, 500, SetupSecondary))
        Text("✦", color = SetupSecondary, modifier = Modifier.align(Alignment.BottomEnd).offset((-105).dp, (-40).dp), style = setupSans(14f, 500, SetupSecondary))
    }
}

@Composable
private fun BluetoothArt(reduced: Boolean) {
    val accent = LocalAccentColor.current
    val wave = rememberInfiniteTransition(label = "wave")
    val t by wave.animateFloat(0.8f, 1.4f, infiniteRepeatable(tween(if (reduced) 1 else 2800, easing = LinearEasing), RepeatMode.Restart), label = "w")
    Box(Modifier.size(440.dp, 320.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(270.dp).graphicsLayer { scaleX = if (reduced) 1f else t; scaleY = if (reduced) 1f else t; alpha = if (reduced) 0.4f else (1.6f - t) }.border(1.dp, accent.copy(alpha = 0.35f), CircleShape))
        CentralIcon(SetupIcon.Bluetooth)
        Box(Modifier.align(Alignment.CenterStart).size(68.dp).clip(CircleShape).background(SetupElevated).border(1.dp, Color.White.copy(alpha = 0.13f), CircleShape), contentAlignment = Alignment.Center) {
            SetupGlyph(SetupIcon.Game, SetupSecondary, size = 29.dp)
        }
        Box(Modifier.align(Alignment.CenterEnd).size(68.dp).clip(CircleShape).background(SetupElevated).border(1.dp, Color.White.copy(alpha = 0.13f), CircleShape), contentAlignment = Alignment.Center) {
            SetupGlyph(SetupIcon.Bluetooth, SetupSecondary, size = 29.dp)
        }
    }
}

@Composable
internal fun CentralIcon(icon: SetupIcon, moon: Boolean = false) {
    val accent = LocalAccentColor.current
    Box(
        Modifier
            .size(190.dp)
            .clip(RoundedCornerShape(58.dp))
            .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.35f).let { Color(0xFF302C36) }, Color(0xFF25232C))))
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(58.dp)),
        contentAlignment = Alignment.Center,
    ) {
        SetupGlyph(icon, accent, size = 94.dp, modifier = if (moon) Modifier.rotate(-12f) else Modifier)
    }
}

@Composable
internal fun DriverFolderArt(linkedNames: List<String>, destLinked: Boolean) {
    val accent = LocalAccentColor.current
    val linked = linkedNames.isNotEmpty()
    Row(Modifier.size(500.dp, 280.dp), horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
        FolderCard("Rift drivers", "Created automatically", save = !destLinked || !linked, linkedStyle = true, accent = accent)
        if (linked) {
            FolderCard(linkedNames.first(), "Linked folder", save = destLinked, linkedStyle = true, accent = accent)
        } else {
            FolderCard("Your own folder", "Optional to link", save = false, linkedStyle = false, accent = accent)
        }
    }
}

@Composable
private fun FolderCard(title: String, sub: String, save: Boolean, linkedStyle: Boolean, accent: Color) {
    Box(
        Modifier
            .size(218.dp, 224.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(
                if (linkedStyle) Brush.linearGradient(listOf(accent.copy(alpha = 0.32f).let { Color(0xFF2B2932) }, Color(0xFF25232C)))
                else Brush.linearGradient(listOf(Color(0xCC1C1B21), Color(0xCC1C1B21)))
            )
            .border(if (linkedStyle) 1.dp else 1.5.dp, if (save) accent.copy(alpha = 0.85f) else if (linkedStyle) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.23f), RoundedCornerShape(24.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (save) {
            Box(Modifier.align(Alignment.TopEnd).padding(12.dp).size(28.dp).background(accent, CircleShape), contentAlignment = Alignment.Center) {
                SetupGlyph(SetupIcon.Check, accent.readableOn(), size = 17.dp, stroke = 3f)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SetupGlyph(if (linkedStyle) SetupIcon.Folder else SetupIcon.Plus, if (linkedStyle) accent else SetupMuted, size = 76.dp)
            Text(title, style = setupTitle(24f, 600, SetupText), textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 12.dp))
            Text(sub, style = setupSans(15f, 600, SetupSecondary))
        }
    }
}

@Composable
internal fun ControlCenterArt(on: Boolean) {
    val accent = LocalAccentColor.current
    Box(
        Modifier
            .size(500.dp, 300.dp)
            .graphicsLayer { rotationY = -8f; rotationX = 3f; cameraDistance = 1200f }
            .clip(RoundedCornerShape(40.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF38343F), Color(0xFF222128))))
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(40.dp))
            .padding(20.dp)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF3C3448), Color(0xFF17161D))))
        ) {
            Box(Modifier.offset((-30).dp, 130.dp).size(360.dp, 240.dp).rotate(-18f).clip(RoundedCornerShape(45)).background(Color(0xFF292532)))
            Box(Modifier.offset(80.dp, 190.dp).size(360.dp, 240.dp).rotate(20f).clip(RoundedCornerShape(45)).background(Color(0xFF201E28)))
            Box(Modifier.offset(65.dp, 55.dp).size(90.dp).background(accent.copy(alpha = 0.65f), CircleShape))
            Column(
                Modifier
                    .align(Alignment.CenterEnd)
                    .padding(12.dp)
                    .width(194.dp)
                    .fillMaxSize()
                    .graphicsLayer { translationX = if (on) 0f else 220f; alpha = if (on) 1f else 0f }
                    .clip(RoundedCornerShape(17.dp))
                    .background(Color(0xF71C1B21))
                    .border(1.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(17.dp))
                    .padding(16.dp)
            ) {
                Text("Control center", style = setupTitle(18f, 600, SetupText))
                Spacer(Modifier.height(15.dp))
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        CcTile("Performance", SetupIcon.Sliders, true, accent, Modifier.weight(1f))
                        CcTile("Fan", SetupIcon.Fan, false, accent, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        CcTile("Quiet", SetupIcon.Moon, false, accent, Modifier.weight(1f))
                        CcTile("Bluetooth", SetupIcon.Bluetooth, false, accent, Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(15.dp))
                Box(Modifier.fillMaxWidth().height(18.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFF3B3844))) {
                    Box(Modifier.fillMaxWidth(0.65f).height(18.dp).background(accent))
                }
            }
            Box(Modifier.align(Alignment.CenterEnd).padding(end = 4.dp).size(5.dp, 54.dp).clip(RoundedCornerShape(5.dp)).background(accent))
        }
    }
}

@Composable
private fun CcTile(label: String, icon: SetupIcon, primary: Boolean, accent: Color, modifier: Modifier) {
    Column(
        modifier.height(67.dp).clip(RoundedCornerShape(12.dp)).background(if (primary) accent else SetupElevated),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SetupGlyph(icon, if (primary) accent.readableOn() else SetupSecondary, size = 23.dp)
        Text(label, style = setupSans(11f, 600, if (primary) accent.readableOn() else SetupSecondary))
    }
}

@Composable
internal fun LanguageArt(selected: String) {
    val accent = LocalAccentColor.current
    Box(Modifier.size(500.dp, 340.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(260.dp, 220.dp)
                .rotate(-5f)
                .clip(RoundedCornerShape(topStart = 48.dp, topEnd = 48.dp, bottomEnd = 48.dp, bottomStart = 12.dp))
                .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.42f).compositeSpeech(Color(0xFF302C36)), Color(0xFF29262F))))
                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(48.dp)),
            contentAlignment = Alignment.Center,
        ) { Text("Aa", style = setupTitle(118f, 600, SetupText)) }
        Column(
            Modifier.align(Alignment.TopStart).offset((-18).dp, 12.dp).rotate(-8f).clip(RoundedCornerShape(22.dp)).background(SetupElevated).border(1.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(22.dp)).padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            Text("MENUS", style = setupMono(13f, SetupMuted))
            Text("Hello", style = setupTitle(27f, 600, SetupText))
        }
        Column(
            Modifier.align(Alignment.BottomEnd).offset(20.dp, (-20).dp).clip(RoundedCornerShape(22.dp)).background(SetupElevated).border(1.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(22.dp)).padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            Text("SELECTED", style = setupMono(13f, SetupMuted))
            Text(selected, style = setupTitle(27f, 600, SetupText))
        }
    }
}

@Composable
internal fun ProfileArt(name: String) {
    val accent = LocalAccentColor.current
    val trimmed = name.trim()
    val initials = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2).joinToString("") { it.first().uppercase() }
    Box(Modifier.size(500.dp, 340.dp), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .width(330.dp)
                .rotate(-3f)
                .clip(RoundedCornerShape(32.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF34303C), Color(0xFF222127))))
                .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(32.dp))
                .padding(30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(112.dp).clip(RoundedCornerShape(36.dp)).background(Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.45f)))).border(10.dp, accent.copy(alpha = 0.12f), RoundedCornerShape(36.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (trimmed.isEmpty()) SetupGlyph(SetupIcon.User, accent.readableOn(), size = 52.dp)
                else Text(initials, style = setupTitle(46f, 600, accent.readableOn()))
            }
            Spacer(Modifier.height(20.dp))
            Text(
                if (trimmed.isEmpty()) "Hello" else "Hello, $trimmed",
                style = setupTitle(if (trimmed.length > 12) 26f else 34f, 600, SetupText),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f).height(54.dp).clip(RoundedCornerShape(12.dp)).background(accent.copy(alpha = 0.35f)))
                Box(Modifier.weight(1f).height(54.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.07f)))
                Box(Modifier.weight(1f).height(54.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.07f)))
            }
        }
        Row(
            Modifier.align(Alignment.TopEnd).offset(x = 8.dp).clip(RoundedCornerShape(22.dp)).background(SetupElevated).border(1.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(22.dp)).padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SetupGlyph(SetupIcon.Home, SetupText, size = 22.dp)
            Text("Home screen", style = setupTitle(18f, 600, SetupText))
        }
    }
}

@Composable
internal fun RomFolderArt(
    folderName: String?,
    systems: List<GameSystem>,
    scanning: Boolean,
) {
    val accent = LocalAccentColor.current
    val linked = folderName != null
    val maxTiles = 5
    val shown = systems.take(if (systems.size > maxTiles) maxTiles - 1 else maxTiles)
    val extra = (systems.size - shown.size).coerceAtLeast(0)
    Box(Modifier.size(500.dp, 340.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val color = if (linked && systems.isNotEmpty()) accent else Color(0xFF55515E)
            val stroke = Stroke(2.dp.toPx(), cap = StrokeCap.Round)
            val path = Path().apply {
                moveTo(250.dp.toPx(), 128.dp.toPx())
                lineTo(250.dp.toPx(), 178.dp.toPx())
                moveTo(44.dp.toPx(), 178.dp.toPx())
                lineTo(456.dp.toPx(), 178.dp.toPx())
                listOf(44f, 147f, 250f, 353f, 456f).forEach { x ->
                    moveTo(x.dp.toPx(), 178.dp.toPx())
                    lineTo(x.dp.toPx(), 228.dp.toPx())
                }
            }
            drawPath(path, color, style = stroke)
        }
        Row(
            Modifier
                .align(Alignment.TopCenter)
                .width(290.dp)
                .height(128.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.40f).compositeSetup(Color(0xFF302C36)), Color(0xFF28252E))))
                .border(1.dp, Color.White.copy(alpha = 0.17f), RoundedCornerShape(26.dp))
                .padding(horizontal = 26.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SetupGlyph(SetupIcon.Folder, accent, size = 58.dp)
            Text(folderName ?: "Pick a folder", style = setupTitle(25f, 600, SetupText), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        val centers = listOf(44, 147, 250, 353, 456)
        if (linked && !scanning && systems.isEmpty()) {
            Text("No console folders detected", style = setupSans(16f, 600, SetupMuted), modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 36.dp))
        }
        val slotCount = when {
            !linked || scanning -> 5
            systems.isEmpty() -> 0
            else -> shown.size + if (extra > 0) 1 else 0
        }
        repeat(slotCount) { i ->
            Box(Modifier.offset(x = (centers[i] - 44).dp, y = 228.dp)) {
                when {
                    !linked || scanning -> GhostTile()
                    i < shown.size -> ConsoleTile(shown[i])
                    else -> PlusTile(extra)
                }
            }
        }
    }
}

@Composable
private fun ConsoleTile(system: GameSystem) {
    val accent = LocalAccentColor.current
    Column(
        Modifier.size(88.dp, 112.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF29262F)).border(1.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(18.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SetupGlyph(SetupIcon.Game, accent, size = 34.dp)
        Spacer(Modifier.height(12.dp))
        Text(system.tileLabel(), style = setupMono(13f, SetupText), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PlusTile(extra: Int) {
    Column(
        Modifier.size(88.dp, 112.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF29262F)).border(1.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(18.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("+$extra", style = setupTitle(22f, 700, SetupText))
    }
}

@Composable
private fun GhostTile() {
    Column(
        Modifier.size(88.dp, 112.dp).graphicsLayer { alpha = 0.4f }.clip(RoundedCornerShape(18.dp)).border(1.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(18.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) { SetupGlyph(SetupIcon.Game, SetupMuted, size = 34.dp) }
}

internal fun GameSystem.tileLabel(): String = when (this) {
    GameSystem.SWITCH -> "switch"
    GameSystem.PS2 -> "ps2"
    GameSystem.PSP -> "psp"
    GameSystem.GAMECUBE -> "gc"
    GameSystem.WII -> "wii"
    GameSystem.PS1 -> "psx"
    GameSystem.N64 -> "n64"
    GameSystem.GBA -> "gba"
    GameSystem.DS -> "nds"
    GameSystem.N3DS -> "3ds"
    else -> name.lowercase().replace('_', ' ')
}

@Composable
internal fun DataFolderArt(linked: Boolean, name: String?) {
    val accent = LocalAccentColor.current
    Box(Modifier.size(480.dp, 340.dp)) {
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = if (linked) 5.dp else 45.dp)
                .size(280.dp, 245.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF3B3542), Color(0xFF222027))))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(30.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(88.dp).clip(RoundedCornerShape(26.dp)).background(accent.copy(alpha = 0.20f)), contentAlignment = Alignment.Center) {
                SetupGlyph(if (linked) SetupIcon.Folder else SetupIcon.Lock, accent, size = 48.dp)
            }
            Spacer(Modifier.height(18.dp))
            val shortName = name?.substringAfterLast('/')?.substringAfterLast(':')?.ifBlank { name }
            Text(if (linked) (shortName ?: "Rift Launcher") else "Private storage", style = setupTitle(24f, 600, SetupText), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 28.dp))
            Spacer(Modifier.height(8.dp))
            Text(if (linked) "Selected folder" else "Internal storage (built-in)", style = setupSans(15f, 500, SetupSecondary))
        }
        if (linked) {
            DataTag("Emulators", Modifier.align(Alignment.CenterStart).offset(y = (-20).dp))
            DataTag("Drivers", Modifier.align(Alignment.CenterEnd).offset(y = 20.dp))
            DataTag("Live Wallpapers", Modifier.align(Alignment.BottomCenter), SetupIcon.Image)
        }
    }
}

@Composable
private fun DataTag(label: String, modifier: Modifier, icon: SetupIcon = SetupIcon.Folder) {
    val accent = LocalAccentColor.current
    Row(
        modifier.clip(RoundedCornerShape(15.dp)).background(SetupElevated).border(1.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(15.dp)).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SetupGlyph(icon, accent, size = 21.dp)
        Text(label, style = setupSans(16f, 600, SetupText))
    }
}

@Composable
internal fun ScraperArt(source: String, scanning: Boolean) {
    val accent = LocalAccentColor.current
    Box(Modifier.size(560.dp, 350.dp)) {
        CoverCard(Modifier.align(Alignment.CenterStart).offset(x = (-28).dp, y = 8.dp).rotate(-12f), Color(0xFF77718E), Color(0xFF3E394F))
        CoverCard(Modifier.align(Alignment.CenterEnd).offset(x = 28.dp, y = 8.dp).rotate(12f), Color(0xFF6E8B83), Color(0xFF354A49))
        CoverCard(
            Modifier.align(Alignment.Center).offset(y = (-10).dp).graphicsLayer { if (scanning) translationY = -6f },
            accent.copy(alpha = 0.85f),
            Color(0xFF4B3548),
            title = source,
        )
    }
}

@Composable
private fun CoverCard(modifier: Modifier, top: Color, mid: Color, title: String? = null) {
    Box(
        modifier
            .size(190.dp, 270.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(top, mid, Color(0xFF211E28))))
            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(20.dp))
    ) {
        Box(Modifier.offset(50.dp, 45.dp).size(90.dp).background(Color(0xA6FFF0E1), CircleShape))
        Box(Modifier.offset((-50).dp, 130.dp).size(260.dp, 180.dp).rotate(-20f).background(Color(0x8C191620), RoundedCornerShape(30)))
        if (title != null) {
            Text(title.uppercase(), style = setupMono(11f, SetupText), modifier = Modifier.padding(16.dp))
            Text(title, style = setupTitle(21f, 600, SetupText), modifier = Modifier.align(Alignment.BottomStart).padding(16.dp))
        }
    }
}

private fun Color.compositeSpeech(over: Color): Color {
    val a = alpha
    return Color(red * a + over.red * (1 - a), green * a + over.green * (1 - a), blue * a + over.blue * (1 - a), 1f)
}

private fun Color.compositeSetup(over: Color): Color {
    val a = alpha
    return Color(red * a + over.red * (1 - a), green * a + over.green * (1 - a), blue * a + over.blue * (1 - a), 1f)
}
