package com.overclocked.launcher.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.overclocked.launcher.controlcenter.Cc
import com.overclocked.launcher.controlcenter.Pill
import com.overclocked.launcher.controlcenter.ccClick
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.SteamAuth
import com.overclocked.launcher.ui.theme.LocalAccentColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Steam QR codes stop working after about two and a half minutes. */
private const val QR_LIFETIME_MS = 150_000L

private sealed interface QrUi {
    data object Starting : QrUi
    data class Showing(val bitmap: ImageBitmap) : QrUi
    data object Expired : QrUi
    data class Failed(val message: String) : QrUi
}

/**
 * Steam QR sign-in: begins a session, draws the challenge URL as a QR
 * (ZXing), polls at Steam's interval until the user approves in the
 * Steam app, then saves the tokens (encrypted) and calls [onSignedIn].
 * Used by the L2 Steam tab when signed out and by Settings > Accounts.
 */
@Composable
fun SteamQrSignIn(
    onSignedIn: (SteamAuth.SteamTokens) -> Unit,
    modifier: Modifier = Modifier,
    qrSize: Dp = 200.dp,
) {
    val context = LocalContext.current
    var ui by remember { mutableStateOf<QrUi>(QrUi.Starting) }
    var waiting by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    val retryFocus = remember { FocusRequester() }
    val accent = LocalAccentColor.current

    LaunchedEffect(attempt) {
        ui = QrUi.Starting
        waiting = false
        val start = SteamAuth.beginQrSession()
        if (start !is SteamAuth.QrStart.Ok) {
            ui = QrUi.Failed("Steam wouldn't start a sign-in. Try again")
            return@LaunchedEffect
        }
        var session = start.session
        var drawnUrl = ""
        val deadline = System.currentTimeMillis() + QR_LIFETIME_MS
        val intervalMs = (session.intervalSeconds * 1000).toLong().coerceIn(1_000L, 10_000L)
        while (true) {
            if (session.challengeUrl != drawnUrl) {
                val bmp = renderQrBitmap(session.challengeUrl, 512)
                if (bmp == null) {
                    ui = QrUi.Failed("Couldn't draw the QR code"); return@LaunchedEffect
                }
                drawnUrl = session.challengeUrl
                ui = QrUi.Showing(bmp)
            }
            if (System.currentTimeMillis() > deadline) {
                ui = QrUi.Expired; return@LaunchedEffect
            }
            delay(intervalMs)
            when (val outcome = SteamAuth.poll(session)) {
                is SteamAuth.PollOutcome.Waiting -> {
                    // Steam swaps in a new client id once the code is scanned.
                    if (outcome.session.clientId != session.clientId) waiting = true
                    session = outcome.session
                }
                is SteamAuth.PollOutcome.Authenticated -> {
                    SteamAuth.saveTokens(context, outcome.tokens)
                    onSignedIn(outcome.tokens)
                    return@LaunchedEffect
                }
                SteamAuth.PollOutcome.Expired -> {
                    ui = QrUi.Expired; return@LaunchedEffect
                }
                // Transient: keep polling until the deadline.
                SteamAuth.PollOutcome.NetworkError, is SteamAuth.PollOutcome.HttpError -> Unit
            }
        }
    }

    LaunchedEffect(ui) {
        if (ui is QrUi.Expired || ui is QrUi.Failed) runCatching { retryFocus.requestFocus() }
    }

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Scan with the Steam app", style = sans(16f, 800))
        Spacer(Modifier.height(10.dp))
        when (val state = ui) {
            QrUi.Starting -> {
                Box(Modifier.size(qrSize), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = accent, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("Getting a sign-in code…", style = sans(12.5f, 600, Cc.Muted))
                    }
                }
            }
            is QrUi.Showing -> {
                Box(
                    Modifier.size(qrSize).background(Color.White, RoundedCornerShape(12.dp)).padding(10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = state.bitmap,
                        contentDescription = "Steam sign-in QR code",
                        filterQuality = FilterQuality.None,
                        modifier = Modifier.size(qrSize - 20.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    if (waiting) "Waiting for approval…"
                    else "Open Steam on your phone, scan this code and approve. Your friends list shows up here.",
                    style = sans(12.5f, 600, Cc.Muted), textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            QrUi.Expired -> QrRetry(
                title = "This code expired",
                body = "Steam codes last about two minutes. Get a fresh one.",
                focus = retryFocus,
                accent = accent,
            ) { attempt++ }
            is QrUi.Failed -> QrRetry(
                title = "Couldn't sign in",
                body = state.message,
                focus = retryFocus,
                accent = accent,
            ) { attempt++ }
        }
    }
}

@Composable
private fun QrRetry(title: String, body: String, focus: FocusRequester, accent: Color, onRetry: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = sans(14f, 800))
        Spacer(Modifier.height(6.dp))
        Text(body, style = sans(12.5f, 600, Cc.Muted), textAlign = TextAlign.Center)
        Spacer(Modifier.height(14.dp))
        Text(
            "Get a new code", style = sans(13f, 800, Color.White),
            modifier = Modifier.focusRequester(focus).background(accent, Pill).ccClick(onClick = onRetry)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}

/** Black-on-white QR for [text], [size] px square; null if ZXing fails. */
private suspend fun renderQrBitmap(text: String, size: Int): ImageBitmap? = withContext(Dispatchers.Default) {
    runCatching {
        val matrix = QRCodeWriter().encode(
            text, BarcodeFormat.QR_CODE, size, size,
            mapOf(EncodeHintType.MARGIN to 1),
        )
        val pixels = IntArray(size * size) { i ->
            if (matrix[i % size, i / size]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        }
        Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888).asImageBitmap()
    }.getOrNull()
}
