package com.overclocked.launcher.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.R
import com.overclocked.launcher.controlcenter.Cc
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.DiscordSocial

/**
 * Xbox-achievement-style toast for an incoming Discord DM that
 * arrived while the social panel is hidden: sender, preview, tap
 * to open the thread. It never takes controller focus — a toast
 * that stole the stick would yank the user out of whatever they
 * were doing — so it is touch-tap only and dismisses itself after
 * a few seconds (MainActivity owns the timer). The Discord logo
 * mark is the same one the social panel's logo tab uses.
 */
@Composable
fun DiscordDmToast(
    event: DiscordSocial.IncomingDmToast,
    accent: Color,
    visible: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .width(460.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Cc.Card2, RoundedCornerShape(16.dp))
                .border(1.dp, accent.copy(alpha = 0.38f), RoundedCornerShape(16.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onOpen() }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Discord mark, same treatment as the social panel's logo tab.
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(Cc.SegBg, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_logo_discord),
                    contentDescription = "Discord",
                    tint = Color(0xFF5865F2),
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "DISCORD · NEW MESSAGE",
                    style = mono(10f, 600, Cc.Faint),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    event.friendName,
                    style = sans(15f, 700, Cc.Ink),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    event.preview,
                    style = sans(13f, 500, Cc.Muted),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
