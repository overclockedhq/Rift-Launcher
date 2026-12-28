package com.overclocked.launcher.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.overclocked.launcher.controlcenter.Cc
import com.overclocked.launcher.controlcenter.ccClick
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.Retroshelf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Retroshelf device-code linking: show the 6-character user code,
 * the verification URL, and a QR for verification_uri_complete,
 * then poll until the player approves or the code stops.
 */
@Composable
fun RetroshelfLinkFlow(
    onLinked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var ui by remember { mutableStateOf<LinkUi>(LinkUi.Starting) }
    var retryTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(retryTick) {
        ui = LinkUi.Starting
        val started = Retroshelf.requestDeviceCode()
        val code = started.getOrElse {
            ui = LinkUi.Failed(it.message ?: "Could not start Retroshelf linking")
            return@LaunchedEffect
        }
        val bitmap = renderLinkQrBitmap(code.verificationUriComplete, 512)
        ui = LinkUi.Showing(code, bitmap)
        var intervalSec = code.interval.coerceAtLeast(Retroshelf.DEFAULT_INTERVAL_SEC)
        val deadline = System.currentTimeMillis() + code.expiresIn.coerceAtLeast(1) * 1000L
        while (System.currentTimeMillis() < deadline) {
            delay(intervalSec * 1000L)
            when (val poll = Retroshelf.pollDeviceToken(code.deviceCode)) {
                is Retroshelf.TokenPoll.Success -> {
                    ui = LinkUi.Finishing
                    val finished = Retroshelf.finishLink(context, poll.accessToken)
                    if (finished.isSuccess) {
                        onLinked()
                    } else {
                        ui = LinkUi.Failed(finished.exceptionOrNull()?.message ?: "Could not finish linking")
                    }
                    return@LaunchedEffect
                }
                Retroshelf.TokenPoll.Pending -> Unit
                Retroshelf.TokenPoll.SlowDown -> intervalSec += 5
                is Retroshelf.TokenPoll.Stopped -> {
                    ui = LinkUi.Failed(poll.message)
                    return@LaunchedEffect
                }
            }
        }
        ui = LinkUi.Failed("This code expired. Request a new one")
    }

    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        when (val state = ui) {
            LinkUi.Starting -> {
                CircularProgressIndicator(color = Cc.DefaultAccent, modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                Spacer(Modifier.height(12.dp))
                Text("Requesting a Retroshelf code", style = sans(13f, 700, Cc.Muted))
            }
            is LinkUi.Showing -> {
                Text("Link Retroshelf", style = riftTitle(16f, 800))
                Spacer(Modifier.height(6.dp))
                Text(
                    "Scan the QR code, or open ${state.code.verificationUri} and enter this code.",
                    style = sans(12.5f, 600, Cc.Muted),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                Spacer(Modifier.height(12.dp))
                if (state.bitmap != null) {
                    Image(
                        bitmap = state.bitmap,
                        contentDescription = "Retroshelf link QR code",
                        modifier = Modifier
                            .size(196.dp)
                            .background(Color.White, RoundedCornerShape(12.dp))
                            .padding(8.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                }
                Text(state.code.userCode, style = mono(28f, 800, Color.White))
                Spacer(Modifier.height(6.dp))
                Text(state.code.verificationUri, style = sans(12.5f, 700, Cc.DefaultAccent))
                Spacer(Modifier.height(10.dp))
                Text("Waiting for approval", style = sans(12f, 600, Cc.Muted))
            }
            LinkUi.Finishing -> {
                CircularProgressIndicator(color = Cc.DefaultAccent, modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                Spacer(Modifier.height(12.dp))
                Text("Registering this handheld", style = sans(13f, 700, Cc.Muted))
            }
            is LinkUi.Failed -> {
                Text("Could not link Retroshelf", style = riftTitle(16f, 800))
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
                        .background(Cc.DefaultAccent, RoundedCornerShape(999.dp))
                        .ccClick { retryTick++ }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
    }
}

private sealed interface LinkUi {
    data object Starting : LinkUi
    data class Showing(val code: Retroshelf.DeviceCode, val bitmap: ImageBitmap?) : LinkUi
    data object Finishing : LinkUi
    data class Failed(val message: String) : LinkUi
}

internal suspend fun renderLinkQrBitmap(content: String, sizePx: Int): ImageBitmap? =
    withContext(Dispatchers.Default) {
        runCatching {
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bitmap.setPixel(
                        x, y,
                        if (matrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE,
                    )
                }
            }
            bitmap.asImageBitmap()
        }.getOrNull()
    }
