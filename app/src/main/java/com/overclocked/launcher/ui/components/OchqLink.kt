package com.overclocked.launcher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.Cc
import com.overclocked.launcher.controlcenter.ccClick
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.Ochq
import com.overclocked.launcher.ui.theme.LocalAccentColor
import kotlinx.coroutines.delay

/**
 * Overclocked HQ device-code sign-in: user code, rift-link URL, and a
 * QR of verification_uri_complete, then poll until approval or expiry.
 */
@Composable
fun OchqLinkFlow(
    onLinked: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    qrSize: Dp = if (compact) 132.dp else 196.dp,
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    var ui by remember { mutableStateOf<OchqLinkUi>(OchqLinkUi.Starting) }
    var retryTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(retryTick) {
        ui = OchqLinkUi.Starting
        val started = Ochq.requestDeviceCode(context)
        val code = started.getOrElse {
            ui = OchqLinkUi.Failed(it.message ?: "Could not start Nexus sign-in")
            return@LaunchedEffect
        }
        val bitmap = renderLinkQrBitmap(code.verificationUriComplete, 512)
        ui = OchqLinkUi.Showing(code, bitmap)
        var intervalSec = code.interval.coerceAtLeast(Ochq.DEFAULT_INTERVAL_SEC)
        val deadline = System.currentTimeMillis() + code.expiresIn.coerceAtLeast(1) * 1000L
        while (System.currentTimeMillis() < deadline) {
            delay(intervalSec * 1000L)
            when (val poll = Ochq.pollDeviceToken(code.deviceCode)) {
                is Ochq.TokenPoll.Success -> {
                    ui = OchqLinkUi.Finishing
                    val finished = Ochq.finishLink(context, poll)
                    if (finished.isSuccess) {
                        onLinked()
                    } else {
                        ui = OchqLinkUi.Failed(finished.exceptionOrNull()?.message ?: "Could not finish signing in")
                    }
                    return@LaunchedEffect
                }
                Ochq.TokenPoll.Pending -> Unit
                Ochq.TokenPoll.SlowDown -> intervalSec += 5
                is Ochq.TokenPoll.Stopped -> {
                    ui = OchqLinkUi.Failed(poll.message)
                    return@LaunchedEffect
                }
            }
        }
        ui = OchqLinkUi.Failed("This code expired. Request a new one")
    }

    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        when (val state = ui) {
            OchqLinkUi.Starting -> {
                CircularProgressIndicator(color = accent, modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                Spacer(Modifier.height(12.dp))
                Text("Requesting a Nexus code", style = sans(13f, 700, Cc.Muted))
            }
            is OchqLinkUi.Showing -> {
                Text("Sign in to Nexus", style = riftTitle(if (compact) 15f else 16f, 800))
                Spacer(Modifier.height(6.dp))
                Text(
                    "Scan the QR code, or open ${state.code.verificationUri} and enter this code.",
                    style = sans(12.5f, 600, Cc.Muted),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                Spacer(Modifier.height(if (compact) 8.dp else 12.dp))
                val qr = @Composable {
                    if (state.bitmap != null) {
                        Image(
                            bitmap = state.bitmap,
                            contentDescription = "Nexus sign-in QR code",
                            modifier = Modifier
                                .size(qrSize)
                                .background(Color.White, RoundedCornerShape(12.dp))
                                .padding(8.dp),
                        )
                    }
                }
                val details = @Composable {
                    Text(state.code.userCode, style = mono(if (compact) 22f else 28f, 800, Color.White))
                    Spacer(Modifier.height(6.dp))
                    Text(state.code.verificationUri.removePrefix("https://"), style = sans(12.5f, 700, accent))
                    Spacer(Modifier.height(8.dp))
                    Text("Waiting for approval", style = sans(12f, 600, Cc.Muted))
                }
                if (compact) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        qr()
                        Spacer(Modifier.width(14.dp))
                        Column(horizontalAlignment = Alignment.Start) { details() }
                    }
                } else {
                    qr()
                    Spacer(Modifier.height(12.dp))
                    details()
                }
            }
            OchqLinkUi.Finishing -> {
                CircularProgressIndicator(color = accent, modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                Spacer(Modifier.height(12.dp))
                Text("Signing in this handheld", style = sans(13f, 700, Cc.Muted))
            }
            is OchqLinkUi.Failed -> {
                Text("Could not sign in", style = riftTitle(16f, 800))
                Spacer(Modifier.height(6.dp))
                Text(
                    state.message,
                    style = sans(12.5f, 600, Cc.Muted),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    "Try again",
                    style = sans(13f, 800, Color.White),
                    modifier = Modifier
                        .background(accent, RoundedCornerShape(999.dp))
                        .ccClick { retryTick++ }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
    }
}

private sealed interface OchqLinkUi {
    data object Starting : OchqLinkUi
    data class Showing(val code: Ochq.DeviceCode, val bitmap: ImageBitmap?) : OchqLinkUi
    data object Finishing : OchqLinkUi
    data class Failed(val message: String) : OchqLinkUi
}
