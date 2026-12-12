package com.overclocked.launcher.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.overclocked.launcher.controlcenter.Cc
import com.overclocked.launcher.controlcenter.ccClick
import com.overclocked.launcher.controlcenter.mono
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.data.SteamApi
import com.overclocked.launcher.data.SteamAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * v0.4.5 (B48): Cocoon-style Steam sign-in, shared by the L2 Steam
 * tab and the Settings Steam row — one QR code, no API key, no
 * trip to Settings.
 *
 * Starts a QR session with Steam, renders the challenge URL as a
 * QR code, and polls until the user scans it with the Steam Mobile
 * app and approves. On approval the tokens are saved (encrypted)
 * and [onSignedIn] fires with the SteamID64 and the persona name
 * (best-effort) — the caller saves those to DataStore and swaps
 * this UI for the friends list. A QR challenge lives about two
 * minutes; when it expires the user taps for a fresh code.
 *
 * The polling loop is owned by this composable's LaunchedEffect,
 * so leaving the tab (or closing the dialog) cancels it, and
 * coming back starts a fresh code.
 */
@Composable
fun SteamQrSignIn(
    onSignedIn: (steamId: String, displayName: String?) -> Unit,
    modifier: Modifier = Modifier,
    qrSizeDp: Dp = 260.dp,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<QrUiState>(QrUiState.Starting) }

    /** Start (or restart) a QR session and poll it to approval. */
    suspend fun runSession() {
        state = QrUiState.Starting
        when (val start = SteamAuth.beginQrSession()) {
            is SteamAuth.QrStart.Started -> {
                var session = start.session
                val bitmap = renderQrBitmap(session.challengeUrl, 512)
                if (bitmap == null) {
                    state = QrUiState.Failed("Couldn't draw the QR code")
                    return
                }
                state = QrUiState.Showing(session, bitmap)
                // A challenge lives ~2 minutes; poll at Steam's
                // interval until then, refreshing the code if Steam
                // rotates it mid-session.
                val deadline = System.currentTimeMillis() + 150_000L
                while (System.currentTimeMillis() < deadline) {
                    delay((session.intervalSeconds * 1000).toLong().coerceIn(1_000L, 10_000L))
                    when (val outcome = SteamAuth.poll(session)) {
                        is SteamAuth.PollOutcome.Waiting -> {
                            val next = outcome.session
                            if (next.challengeUrl != session.challengeUrl) {
                                renderQrBitmap(next.challengeUrl, 512)?.let { fresh ->
                                    state = QrUiState.Showing(next, fresh)
                                }
                            }
                            session = next
                        }
                        is SteamAuth.PollOutcome.Authenticated -> {
                            SteamAuth.saveTokens(context, outcome.tokens)
                            val name = runCatching {
                                SteamApi.getPersonaNameWithToken(
                                    outcome.tokens.accessToken,
                                    outcome.tokens.steamId,
                                )
                            }.getOrNull()
                            onSignedIn(outcome.tokens.steamId, name)
                            return
                        }
                        SteamAuth.PollOutcome.Expired -> {
                            state = QrUiState.Expired
                            return
                        }
                        // Transient — keep the session and poll again.
                        SteamAuth.PollOutcome.NetworkError,
                        is SteamAuth.PollOutcome.HttpError -> Unit
                    }
                }
                state = QrUiState.Expired
            }
            SteamAuth.QrStart.NetworkError ->
                state = QrUiState.Failed("Couldn't reach Steam — check the connection")
            is SteamAuth.QrStart.HttpError ->
                state = QrUiState.Failed("Steam returned HTTP ${start.code}")
            SteamAuth.QrStart.Failed ->
                state = QrUiState.Failed("Steam wouldn't start a sign-in — try again")
        }
    }

    LaunchedEffect(Unit) { runSession() }

    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        when (val s = state) {
            QrUiState.Starting -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Cc.Bad, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Getting a sign-in code…", style = sans(13f, 600, Cc.Muted))
                }
            }
            is QrUiState.Showing -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.background(androidx.compose.ui.graphics.Color.White, RoundedCornerShape(18.dp))
                            .padding(14.dp),
                    ) {
                        Image(
                            bitmap = s.bitmap,
                            contentDescription = "Steam sign-in QR code",
                            modifier = Modifier.size(qrSizeDp),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("Scan with the Steam app", style = riftTitle(16f, 800))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Open Steam on your phone, scan this code and approve — your friends list shows up here.",
                        style = sans(12.5f, 600, Cc.Muted),
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("Waiting for approval…", style = mono(11f, 600, Cc.Muted, 0.08f))
                }
            }
            QrUiState.Expired -> {
                QrRetry(
                    title = "This code expired",
                    body = "Steam codes last about two minutes — get a fresh one.",
                    buttonText = "Get a new code",
                    onRetry = { scope.launch { runSession() } },
                )
            }
            is QrUiState.Failed -> {
                QrRetry(
                    title = "Couldn't sign in",
                    body = s.message,
                    buttonText = "Try again",
                    onRetry = { scope.launch { runSession() } },
                )
            }
        }
    }
}

private sealed interface QrUiState {
    data object Starting : QrUiState
    data class Showing(val session: SteamAuth.QrSession, val bitmap: ImageBitmap) : QrUiState
    data object Expired : QrUiState
    data class Failed(val message: String) : QrUiState
}

@Composable
private fun QrRetry(title: String, body: String, buttonText: String, onRetry: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = riftTitle(16f, 800))
        Spacer(Modifier.height(6.dp))
        Text(body, style = sans(12.5f, 600, Cc.Muted), modifier = Modifier.padding(horizontal = 24.dp))
        Spacer(Modifier.height(16.dp))
        Text(
            buttonText, style = sans(13f, 800, androidx.compose.ui.graphics.Color.White),
            modifier = Modifier.background(Cc.Bad, RoundedCornerShape(999.dp)).ccClick(onClick = onRetry)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}

/** Render [content] as a black-on-white QR bitmap, off the main thread. */
private suspend fun renderQrBitmap(content: String, sizePx: Int): ImageBitmap? =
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
