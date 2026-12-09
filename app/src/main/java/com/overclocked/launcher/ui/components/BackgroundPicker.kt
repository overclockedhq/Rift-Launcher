package com.overclocked.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.overclocked.launcher.data.BackgroundTarget
import com.overclocked.launcher.data.BuiltInBackground
import com.overclocked.launcher.data.HomeBackground
import com.overclocked.launcher.data.STOCK_WALLPAPERS
import com.overclocked.launcher.data.STOCK_WALLPAPER_CREDIT
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.focusOutline
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * B70 background picker: one wide split dialog (about 94% of the screen).
 *
 * LEFT is a single LazyColumn (stock wallpapers in plain rows of two,
 * built-in colours, custom image / GIF buttons, notes) with no nested
 * scrolling anywhere. RIGHT is a live preview of the mock home AND a mock
 * Rift lock screen, the Both / Home only / Lock only pill, and the Accept
 * button pinned at the bottom outside any scroll so it can never clip.
 *
 * Picking a stock wallpaper only updates the previews and moves focus to
 * Accept; Left from Accept returns to the previewed wallpaper. Cancel /
 * Back leaves the current backgrounds untouched.
 */
@Composable
fun BackgroundPickerDialog(
    homeBackground: HomeBackground,
    lockBackground: HomeBackground,
    onDismiss: () -> Unit,
    onApplyStock: (String, BackgroundTarget) -> Unit,
    onBuiltInSelected: (BuiltInBackground) -> Unit,
    onPickImage: () -> Unit,
    onPickGif: () -> Unit,
    onRemoveImage: () -> Unit,
    onRemoveGif: () -> Unit,
) {
    val accent = LocalAccentColor.current
    var picked by remember { mutableStateOf<String?>(null) }
    var target by remember { mutableStateOf(BackgroundTarget.BOTH) }
    val acceptFocus = remember { FocusRequester() }
    val tileFocus = remember { STOCK_WALLPAPERS.associate { it.assetUri to FocusRequester() } }
    var focusAccept by remember { mutableStateOf(0) }
    LaunchedEffect(focusAccept) {
        if (focusAccept > 0) runCatching { acceptFocus.requestFocus() }
    }

    val previewHome = when {
        picked == null -> homeBackground
        target == BackgroundTarget.LOCK_ONLY -> homeBackground
        else -> homeBackground.copy(customImageUri = null, gifUri = picked)
    }
    val previewLock = when {
        picked == null -> lockBackground
        target == BackgroundTarget.HOME_ONLY -> lockBackground
        else -> homeBackground.copy(customImageUri = null, gifUri = picked)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.9f)
                .clip(RoundedCornerShape(22.dp))
                .background(SheetGlass)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // LEFT: the backgrounds list, one LazyColumn top to bottom.
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text("Backgrounds", color = OverclockedColors.TextPrimary, style = OverclockedTypography.headlineSmall)
                    Spacer(Modifier.height(8.dp))
                    Text("Stock live wallpapers", color = OverclockedColors.TextPrimary, style = OverclockedTypography.titleSmall)
                    Text(STOCK_WALLPAPER_CREDIT, color = OverclockedColors.TextMuted, style = OverclockedTypography.labelSmall)
                }
                STOCK_WALLPAPERS.chunked(2).forEach { row ->
                    item(key = row.first().assetPath) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            row.forEach { wp ->
                                val selected = (picked ?: homeBackground.gifUri) == wp.assetUri
                                val shape = RoundedCornerShape(10.dp)
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(shape)
                                        .then(if (selected) Modifier.border(2.dp, accent, shape) else Modifier)
                                        .focusRequester(tileFocus.getValue(wp.assetUri))
                                        .clickable {
                                            picked = wp.assetUri
                                            focusAccept++
                                        }
                                        .focusOutline()
                                ) {
                                    AnimatedGifView(
                                        uriString = wp.assetUri,
                                        modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                                    )
                                    Text(
                                        wp.label,
                                        color = if (selected) accent else OverclockedColors.TextMuted,
                                        style = OverclockedTypography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                item {
                    Spacer(Modifier.height(8.dp))
                    Text("Colors", color = OverclockedColors.TextPrimary, style = OverclockedTypography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        BuiltInBackground.entries.forEach { bg ->
                            val selected = homeBackground.customImageUri == null &&
                                homeBackground.gifUri == null && homeBackground.builtIn == bg
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Color(bg.argb))
                                        .then(if (selected) Modifier.border(2.dp, Color.White, CircleShape) else Modifier)
                                        .clickable { onBuiltInSelected(bg) }
                                        .focusOutline(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) Text("✓", color = Color.White, style = OverclockedTypography.labelMedium)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(bg.label, style = OverclockedTypography.labelSmall, color = OverclockedColors.TextMuted)
                            }
                        }
                    }
                }
                item {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PickerButton(if (homeBackground.customImageUri != null) "Change custom image" else "Use a custom image", onPickImage)
                        PickerButton(if (homeBackground.gifUri != null) "Change GIF" else "Pick a GIF", onPickGif)
                    }
                    if (homeBackground.customImageUri != null || homeBackground.gifUri != null) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (homeBackground.gifUri != null) PickerButton("Remove GIF", onRemoveGif)
                            if (homeBackground.customImageUri != null) PickerButton("Remove image", onRemoveImage)
                        }
                    }
                }
                item {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Backgrounds show behind the home screen and the Games tab. Colors, custom images and picked GIFs apply to both screens.",
                        style = OverclockedTypography.bodyMedium,
                        color = OverclockedColors.TextMuted
                    )
                }
            }

            // RIGHT: live previews + target + pinned Accept.
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PreviewFrame("Home", Modifier.weight(1f)) { MockHome(previewHome) }
                    PreviewFrame("Lock screen", Modifier.weight(1f)) { MockLock(previewLock) }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BackgroundTarget.entries.forEach { t ->
                        val on = t == target
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (on) accent else OverclockedColors.CardElevated)
                                .clickable { target = t }
                                .focusOutline()
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(t.label, color = if (on) Color.White else OverclockedColors.TextPrimary, style = OverclockedTypography.labelMedium)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val p = picked
                    Button(
                        enabled = p != null,
                        onClick = { if (p != null) onApplyStock(p, target) },
                        colors = ButtonDefaults.buttonColors(containerColor = accent, disabledContainerColor = OverclockedColors.CardElevated),
                        modifier = Modifier
                            .focusRequester(acceptFocus)
                            .focusProperties {
                                val back = p?.let { tileFocus[it] }
                                if (back != null) left = back
                            }
                            .focusOutline()
                    ) {
                        Text("Use this wallpaper", color = Color.White, style = OverclockedTypography.labelLarge)
                    }
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = OverclockedColors.CardElevated)
                    ) { Text("Cancel", color = OverclockedColors.TextPrimary, style = OverclockedTypography.labelLarge) }
                }
            }
        }
    }
}

@Composable
private fun PickerButton(label: String, onClick: () -> Unit) {
    Button(onClick = onClick, colors = ButtonDefaults.buttonColors(containerColor = OverclockedColors.CardElevated)) {
        Text(label, color = OverclockedColors.TextPrimary, style = OverclockedTypography.labelLarge)
    }
}

@Composable
private fun PreviewFrame(label: String, modifier: Modifier, content: @Composable () -> Unit) {
    Column(modifier) {
        Text(label, color = OverclockedColors.TextMuted, style = OverclockedTypography.labelSmall)
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
        ) { content() }
    }
}

/** A tiny home screen: the background, a few glass tiles and the dock. */
@Composable
private fun MockHome(background: HomeBackground) {
    Box(Modifier.fillMaxSize()) {
        HomeBackgroundLayer(background = background, modifier = Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().padding(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(3) { Box(Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(6.dp)).background(Color.White.copy(alpha = 0.10f))) }
            }
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth(0.66f).height(46.dp).clip(RoundedCornerShape(6.dp)).background(Color.White.copy(alpha = 0.10f)))
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.align(Alignment.CenterHorizontally).width(110.dp).height(14.dp)
                    .clip(CircleShape).background(Color.Black.copy(alpha = 0.45f))
            )
        }
    }
}

/** A tiny Rift lock screen: big clock, date, battery chip and the unlock hint. */
@Composable
private fun MockLock(background: HomeBackground) {
    val now = remember { LocalDateTime.now() }
    Box(Modifier.fillMaxSize()) {
        HomeBackgroundLayer(background = background, modifier = Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(0.6f))
            Text(now.format(DateTimeFormatter.ofPattern("h:mm")), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text(now.format(DateTimeFormatter.ofPattern("EEEE, MMMM d")), color = Color.White.copy(alpha = 0.8f), fontSize = 10.sp)
            Spacer(Modifier.height(6.dp))
            Box(
                Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.4f)).padding(horizontal = 8.dp, vertical = 2.dp)
            ) { Text("100%", color = Color.White, fontSize = 9.sp) }
            Spacer(Modifier.weight(1f))
            Text("Swipe up to unlock", color = Color.White.copy(alpha = 0.7f), fontSize = 9.sp)
        }
    }
}
