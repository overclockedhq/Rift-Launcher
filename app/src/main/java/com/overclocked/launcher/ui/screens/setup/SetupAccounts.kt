package com.overclocked.launcher.ui.screens.setup

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.overclocked.launcher.R
import com.overclocked.launcher.data.DiscordLinkState
import com.overclocked.launcher.data.DiscordSocial
import com.overclocked.launcher.data.Ochq
import com.overclocked.launcher.data.SteamApi
import com.overclocked.launcher.data.SteamAuth
import com.overclocked.launcher.ui.components.NexusLogo
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.clickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class AccountFocus { Nexus, Steam, Discord }

/** Paparazzi-only layout states. Production setup never sets this. */
internal object SetupAccountsPreview {
    var mode: String? = null
}

@Composable
internal fun SetupAccountsPage(reduced: Boolean, compact: Boolean) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val link by Ochq.state.collectAsState()
    val card by Ochq.card.collectAsState()
    val friends by Ochq.friends.collectAsState()
    val discord by DiscordSocial.linkState.collectAsState()
    var steamTokens by remember { mutableStateOf(SteamAuth.loadTokens(context)) }
    var focus by remember { mutableStateOf(AccountFocus.Nexus) }
    val lifecycle = LocalLifecycleOwner.current
    LaunchedEffect(Unit) {
        Ochq.init(context)
        DiscordSocial.init(context)
    }
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) steamTokens = SteamAuth.loadTokens(context)
        }
        lifecycle.lifecycle.addObserver(obs)
        onDispose { lifecycle.lifecycle.removeObserver(obs) }
    }
    val preview = SetupAccountsPreview.mode
    val nexusOn = preview == "linked" || link.linked
    val steamOn = preview == "linked" || steamTokens != null
    val discordOn = preview == "linked" || discord is DiscordLinkState.Linked
    val previewName = if (preview == "linked") "Player One" else link.username
    val linkedCount = listOf(nexusOn, steamOn, discordOn).count { it }

    val body = @Composable {
        Column(Modifier.fillMaxWidth().fillMaxHeight().verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Accounts", style = setupTitle(58f, 600, SetupText))
                Text("ALL OPTIONAL", style = setupMono(15f, SetupMuted))
            }
            Spacer(Modifier.height(12.dp))
            Text("Link Nexus, Steam, and Discord if you want them. Every link is optional, and you can do this later from the Social hub or Settings.", style = setupSans(20f, 500, SetupSecondary, 1.4f))
            Spacer(Modifier.height(18.dp))
            NexusAccountCard(nexusOn, previewName, previewQr = preview == "qr", onFocus = { focus = AccountFocus.Nexus }, focused = focus == AccountFocus.Nexus)
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth().height(280.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                SteamAccountCard(steamOn, previewQr = preview == "qr", onSignedIn = { steamTokens = SteamAuth.loadTokens(context) }, onFocus = { focus = AccountFocus.Steam }, focused = focus == AccountFocus.Steam, modifier = Modifier.weight(1.3f).fillMaxHeight())
                DiscordAccountCard(if (preview == "linked") DiscordLinkState.Linked("sample_player", "preview") else discord, onFocus = { focus = AccountFocus.Discord }, focused = focus == AccountFocus.Discord, modifier = Modifier.weight(1f).fillMaxHeight())
            }
        }
    }

    if (compact) {
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            AccountsHero(focus, nexusOn, steamOn, discordOn, linkedCount, link.username, card, friends.friends.size, reduced, Modifier.fillMaxWidth().height(340.dp))
            Spacer(Modifier.height(16.dp))
            body()
        }
    } else {
        Row(Modifier.fillMaxSize().padding(horizontal = 80.dp), horizontalArrangement = Arrangement.spacedBy(48.dp)) {
            AccountsHero(focus, nexusOn, steamOn, discordOn, linkedCount, previewName, card, friends.friends.size, reduced, Modifier.width(850.dp).fillMaxHeight())
            Box(Modifier.weight(1f).fillMaxHeight()) { body() }
        }
    }
}

@Composable
private fun AccountsHero(
    focus: AccountFocus,
    nexusOn: Boolean,
    steamOn: Boolean,
    discordOn: Boolean,
    linkedCount: Int,
    username: String?,
    card: Ochq.GamerCard?,
    friendCount: Int,
    reduced: Boolean,
    modifier: Modifier,
) {
    val accent = LocalAccentColor.current
    Box(modifier.clip(RoundedCornerShape(32.dp)).background(SetupCard).border(1.dp, SetupLine, RoundedCornerShape(32.dp))) {
        Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(accent.copy(alpha = 0.22f), Color.Transparent), radius = 620f)))
        Box(Modifier.align(Alignment.Center).size(600.dp), contentAlignment = Alignment.Center) {
            SetupRing(
                listOf(SetupRingSeg(nexusOn, selected = focus == AccountFocus.Nexus), SetupRingSeg(steamOn, selected = focus == AccountFocus.Steam), SetupRingSeg(discordOn, selected = focus == AccountFocus.Discord)),
                null, accent, reduced, sizeDp = 600.dp, radiusDp = 250.dp, startAngle = -150f,
            )
            when (focus) {
                AccountFocus.Nexus -> GamerPreview(nexusOn, username, card, friendCount)
                AccountFocus.Steam -> ServicePreview(true, steamOn)
                AccountFocus.Discord -> ServicePreview(false, discordOn)
            }
            Text("NEXUS", style = setupMono(14f, SetupSecondary), modifier = Modifier.align(Alignment.Center).offset(y = (-332).dp))
            AccountNode(nexusOn, Modifier.align(Alignment.Center).offset(y = (-250).dp)) { NexusLogo(if (nexusOn) SetupText else SetupSecondary, size = 34.dp) }
            AccountNode(steamOn, Modifier.align(Alignment.Center).offset(x = 216.dp, y = 125.dp)) {
                Image(painterResource(R.drawable.ic_logo_steam), null, Modifier.size(34.dp))
            }
            Text("STEAM", style = setupMono(14f, SetupSecondary), modifier = Modifier.align(Alignment.Center).offset(x = 292.dp, y = 125.dp))
            AccountNode(discordOn, Modifier.align(Alignment.Center).offset(x = (-216).dp, y = 125.dp)) {
                Image(painterResource(R.drawable.ic_logo_discord), null, Modifier.size(34.dp))
            }
            Text("DISCORD", style = setupMono(14f, SetupSecondary), modifier = Modifier.align(Alignment.Center).offset(x = (-300).dp, y = 125.dp))
        }
        Row(Modifier.align(Alignment.TopStart).padding(32.dp, 28.dp).fillMaxWidth()) {
            Text("YOUR ACCOUNTS", style = setupMono(15f, SetupSecondary))
            Spacer(Modifier.weight(1f))
            Text("$linkedCount / 3 LINKED", style = setupMono(15f, SetupSecondary))
        }
        Row(Modifier.align(Alignment.BottomStart).padding(32.dp, 22.dp).fillMaxWidth()) {
            Text("Each part of the ring is one optional account.", style = setupSans(16f, 600, SetupSecondary), modifier = Modifier.weight(1f))
            Text("08", style = setupMono(15f, SetupSecondary))
        }
    }
}

@Composable
private fun AccountNode(linked: Boolean, modifier: Modifier, icon: @Composable () -> Unit) {
    val accent = LocalAccentColor.current
    Box(
        modifier.size(70.dp).clip(CircleShape).background(if (linked) accent.copy(alpha = 0.28f) else SetupElevated).border(1.dp, if (linked) accent else Color.White.copy(alpha = 0.15f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        icon()
        if (linked) {
            Box(Modifier.align(Alignment.BottomEnd).size(24.dp).background(SetupSuccess, CircleShape).border(3.dp, SetupCard, CircleShape), contentAlignment = Alignment.Center) {
                SetupGlyph(SetupIcon.Check, Color(0xFF121116), size = 13.dp, stroke = 3.5f)
            }
        }
    }
}

@Composable
private fun GamerPreview(linked: Boolean, username: String?, card: Ochq.GamerCard?, friendCount: Int) {
    val accent = LocalAccentColor.current
    val name = card?.displayName?.takeIf { it.isNotBlank() } ?: username?.takeIf { it.isNotBlank() }
    Column(
        Modifier.width(330.dp).graphicsLayer { rotationZ = -4f }.clip(RoundedCornerShape(30.dp)).background(Brush.linearGradient(listOf(accent.copy(alpha = 0.30f).compositeAcc(Color(0xFF2D2933)), Color(0xFF26242D), Color(0xFF222127)))).border(1.dp, Color.White.copy(alpha = 0.17f), RoundedCornerShape(30.dp)).padding(26.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("GAMER CARD", style = setupMono(12f, SetupSecondary))
            Text(if (linked) "SYNCED" else "PREVIEW", style = setupMono(12f, SetupSecondary))
        }
        Spacer(Modifier.height(22.dp))
        NexusLogo(accent, size = 86.dp)
        Spacer(Modifier.height(14.dp))
        Text(
            if (linked && name != null) name else "Your games, together",
            style = setupTitle(26f, 600, SetupText),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        Text(if (linked) "Signed in to Nexus" else "Nexus on this handheld", style = setupSans(16f, 500, SetupSecondary))
        val score = card?.riftScore?.takeIf { linked && it > 0 }
        val friendsLabel = if (linked && friendCount > 0) friendCount.toString() else if (!linked) "Friends" else null
        if (score != null || friendsLabel != null || !linked) {
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!linked || score != null) StatCell("Rift Score", score?.toString() ?: "Synced", Modifier.weight(1f))
                if (!linked || friendsLabel != null) StatCell("Social hub", friendsLabel ?: "Friends", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatCell(label: String, value: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(Color(0x6B121116)).border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(14.dp)).padding(12.dp, 14.dp)) {
        Text(label, style = setupSans(12f, 500, SetupSecondary))
        Text(value, style = setupTitle(20f, 600, SetupText))
    }
}

@Composable
private fun ServicePreview(steam: Boolean, linked: Boolean) {
    Column(Modifier.width(340.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(104.dp).clip(RoundedCornerShape(32.dp)).background(SetupElevated).border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(32.dp)), contentAlignment = Alignment.Center) {
            Image(painterResource(if (steam) R.drawable.ic_logo_steam else R.drawable.ic_logo_discord), null, Modifier.size(58.dp))
        }
        Text(if (steam) "Steam" else "Discord", style = setupTitle(28f, 600, SetupText))
        Text(
            if (linked) if (steam) "Steam is signed in on this handheld." else "Discord is linked on this handheld."
            else if (steam) "Optional. Sign in with the Steam app to see friends in the Social hub."
            else "Optional. Link Discord to see friends and messages in the Social hub.",
            style = setupSans(16f, 500, SetupSecondary),
        )
    }
}

@Composable
private fun NexusAccountCard(linked: Boolean, username: String?, previewQr: Boolean, onFocus: () -> Unit, focused: Boolean) {
    val accent = LocalAccentColor.current
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.14f), SetupCard))).border(1.dp, if (focused) accent.copy(alpha = 0.65f) else accent.copy(alpha = 0.40f), RoundedCornerShape(24.dp)).clickable(onClick = onFocus).padding(20.dp, 24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(SetupBg), contentAlignment = Alignment.Center) { NexusLogo(accent, size = 32.dp) }
            Column(Modifier.weight(1f)) {
                Text("Nexus", style = setupTitle(28f, 600, SetupText))
                Text("Uses your Overclocked HQ account", style = setupSans(15f, 500, SetupSecondary))
            }
            StatusChip(if (linked) "Signed in" else "Not signed in", if (linked) "granted" else "")
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Benefit("Synced stats", "Sync stats and Rift Score across handhelds.", SetupIcon.Sun, Modifier.weight(1f))
            Benefit("Gamer Card", "Keep your Gamer Card with you.", SetupIcon.User, Modifier.weight(1f))
            Benefit("Social hub", "Friends, messages, and leaderboards.", SetupIcon.Game, Modifier.weight(1f))
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(SetupLine))
        Spacer(Modifier.height(14.dp))
        if (linked) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SetupSuccess.copy(alpha = 0.08f)).border(1.dp, SetupSuccess.copy(alpha = 0.28f), RoundedCornerShape(16.dp)).padding(18.dp, 22.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Box(Modifier.size(58.dp).background(SetupSuccess, CircleShape), contentAlignment = Alignment.Center) {
                    SetupGlyph(SetupIcon.Check, Color(0xFF121116), size = 30.dp, stroke = 3f)
                }
                Column {
                    Text(if (!username.isNullOrBlank()) "Signed in as $username" else "Signed in to Nexus", style = setupTitle(27f, 600, SetupText))
                    Text("This handheld is linked. Continue when you are ready.", style = setupSans(17f, 500, SetupSecondary))
                }
            }
        } else if (previewQr) PreviewNexusQr() else SetupNexusSignIn()
    }
}

@Composable
private fun Benefit(title: String, desc: String, icon: SetupIcon, modifier: Modifier) {
    val accent = LocalAccentColor.current
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(Color(0x59121116)).border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(14.dp)).padding(12.dp, 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            SetupGlyph(icon, accent, size = 22.dp)
            Text(title, style = setupTitle(18f, 600, SetupText))
        }
        Spacer(Modifier.height(7.dp))
        Text(desc, style = setupSans(14f, 500, SetupSecondary, 1.35f))
    }
}

@Composable
private fun SetupNexusSignIn() {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    var ui by remember { mutableStateOf<NexusUi>(NexusUi.Starting) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(retry) {
        ui = NexusUi.Starting
        val started = Ochq.requestDeviceCode(context)
        val code = started.getOrElse {
            ui = NexusUi.Failed(it.message ?: "Could not start Nexus sign-in")
            return@LaunchedEffect
        }
        val bitmap = renderQr(code.verificationUriComplete)
        ui = NexusUi.Showing(code, bitmap)
        var interval = code.interval.coerceAtLeast(Ochq.DEFAULT_INTERVAL_SEC)
        val deadline = System.currentTimeMillis() + code.expiresIn.coerceAtLeast(1) * 1000L
        while (System.currentTimeMillis() < deadline) {
            delay(interval * 1000L)
            when (val poll = Ochq.pollDeviceToken(code.deviceCode)) {
                is Ochq.TokenPoll.Success -> {
                    ui = NexusUi.Finishing
                    val finished = Ochq.finishLink(context, poll)
                    if (finished.isFailure) ui = NexusUi.Failed(finished.exceptionOrNull()?.message ?: "Could not finish signing in")
                    return@LaunchedEffect
                }
                Ochq.TokenPoll.Pending -> Unit
                Ochq.TokenPoll.SlowDown -> interval += 5
                is Ochq.TokenPoll.Stopped -> {
                    ui = NexusUi.Failed(poll.message)
                    return@LaunchedEffect
                }
            }
        }
        ui = NexusUi.Failed("This code expired. Request a new one")
    }
    when (val state = ui) {
        NexusUi.Starting -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(color = accent, modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
            Text("Requesting a Nexus code", style = setupSans(15f, 600, SetupMuted))
        }
        is NexusUi.Showing -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            state.bitmap?.let {
                Image(it, "Nexus sign-in QR code", Modifier.size(156.dp).background(Color.White, RoundedCornerShape(12.dp)).padding(9.dp))
            }
            Column {
                Text("Sign in to Nexus", style = setupTitle(23f, 600, SetupText))
                NexusScanHint(state.code.verificationUri.removePrefix("https://"))
                Spacer(Modifier.height(12.dp))
                Text(state.code.userCode, style = setupMono(30f, SetupText))
                Spacer(Modifier.height(10.dp))
                Text("Waiting for approval", style = setupSans(14f, 500, SetupMuted))
            }
        }
        NexusUi.Finishing -> Text("Signing in this handheld", style = setupSans(15f, 600, SetupMuted))
        is NexusUi.Failed -> Column {
            Text("Could not sign in", style = setupTitle(20f, 600, SetupText))
            Text(state.message, style = setupSans(15f, 500, SetupMuted))
            Spacer(Modifier.height(12.dp))
            SetupPill("Try again", { retry++ }, primary = true)
        }
    }
}

private sealed interface NexusUi {
    data object Starting : NexusUi
    data class Showing(val code: Ochq.DeviceCode, val bitmap: ImageBitmap?) : NexusUi
    data object Finishing : NexusUi
    data class Failed(val message: String) : NexusUi
}

@Composable
private fun SteamAccountCard(linked: Boolean, previewQr: Boolean, onSignedIn: () -> Unit, onFocus: () -> Unit, focused: Boolean, modifier: Modifier) {
    val accent = LocalAccentColor.current
    Column(
        modifier.clip(RoundedCornerShape(24.dp)).background(if (linked) Brush.horizontalGradient(listOf(SetupSuccess.copy(alpha = 0.06f), SetupCard)) else Brush.horizontalGradient(listOf(SetupCard, SetupCard))).border(1.dp, if (focused) accent.copy(alpha = 0.45f) else SetupLine, RoundedCornerShape(24.dp)).clickable(onClick = onFocus).padding(18.dp, 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(SetupElevated), contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.ic_logo_steam), null, Modifier.size(23.dp))
            }
            Text("Steam", style = setupTitle(23f, 600, SetupText), modifier = Modifier.weight(1f))
            Text(if (linked) "Signed in" else "Optional", style = setupSans(13f, 600, if (linked) SetupSuccess else SetupMuted))
        }
        Spacer(Modifier.height(14.dp))
        if (linked) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SetupGlyph(SetupIcon.Check, SetupSuccess, size = 24.dp)
                Text("Steam is signed in on this handheld.", style = setupSans(18f, 700, SetupSuccess))
            }
        } else if (previewQr) PreviewSteamQr() else SetupSteamSignIn(onSignedIn)
    }
}

@Composable
private fun SetupSteamSignIn(onSignedIn: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<SteamUi>(SteamUi.Starting) }
    suspend fun run() {
        state = SteamUi.Starting
        when (val start = SteamAuth.beginQrSession()) {
            is SteamAuth.QrStart.Started -> {
                var session = start.session
                val bitmap = renderQr(session.challengeUrl)
                if (bitmap == null) {
                    state = SteamUi.Failed("Couldn't draw the QR code")
                    return
                }
                state = SteamUi.Showing(bitmap)
                val deadline = System.currentTimeMillis() + 150_000L
                while (System.currentTimeMillis() < deadline) {
                    delay((session.intervalSeconds * 1000).toLong().coerceIn(1_000L, 10_000L))
                    when (val outcome = SteamAuth.poll(session)) {
                        is SteamAuth.PollOutcome.Waiting -> {
                            val next = outcome.session
                            if (next.challengeUrl != session.challengeUrl) renderQr(next.challengeUrl)?.let { state = SteamUi.Showing(it) }
                            session = next
                        }
                        is SteamAuth.PollOutcome.Authenticated -> {
                            SteamAuth.saveTokens(context, outcome.tokens)
                            runCatching { SteamApi.getPersonaNameWithToken(outcome.tokens.accessToken, outcome.tokens.steamId) }
                            onSignedIn()
                            return
                        }
                        SteamAuth.PollOutcome.Expired -> {
                            state = SteamUi.Expired
                            return
                        }
                        SteamAuth.PollOutcome.NetworkError, is SteamAuth.PollOutcome.HttpError -> Unit
                    }
                }
                state = SteamUi.Expired
            }
            SteamAuth.QrStart.NetworkError -> state = SteamUi.Failed("Couldn't reach Steam. Check the connection")
            is SteamAuth.QrStart.HttpError -> state = SteamUi.Failed("Steam returned HTTP ${start.code}")
            SteamAuth.QrStart.Failed -> state = SteamUi.Failed("Steam wouldn't start a sign-in. Try again")
        }
    }
    LaunchedEffect(Unit) { run() }
    when (val s = state) {
        SteamUi.Starting -> Text("Getting a sign-in code", style = setupSans(15f, 500, SetupMuted))
        is SteamUi.Showing -> Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(s.bitmap, "Steam sign-in QR code", Modifier.size(146.dp).background(Color.White, RoundedCornerShape(12.dp)).padding(7.dp))
            Column {
                Text("Optional. Sign in with the Steam app to see friends in the Social hub.", style = setupSans(15f, 500, SetupSecondary, 1.4f))
                Spacer(Modifier.height(8.dp))
                Text("Scan with the Steam app", style = setupSans(15f, 600, SetupText))
                Text("Waiting for approval", style = setupSans(14f, 500, SetupMuted))
            }
        }
        SteamUi.Expired -> Column {
            Text("This code expired", style = setupTitle(18f, 600, SetupText))
            Text("Steam codes last about two minutes. Get a fresh one.", style = setupSans(15f, 500, SetupMuted))
            Spacer(Modifier.height(10.dp))
            SetupPill("Get a new code", { scope.launch { run() } }, primary = true)
        }
        is SteamUi.Failed -> Column {
            Text("Couldn't sign in", style = setupTitle(18f, 600, SetupText))
            Text(s.message, style = setupSans(15f, 500, SetupMuted))
            Spacer(Modifier.height(10.dp))
            SetupPill("Try again", { scope.launch { run() } }, primary = true)
        }
    }
}

private sealed interface SteamUi {
    data object Starting : SteamUi
    data class Showing(val bitmap: ImageBitmap) : SteamUi
    data object Expired : SteamUi
    data class Failed(val message: String) : SteamUi
}

@Composable
private fun DiscordAccountCard(state: DiscordLinkState, onFocus: () -> Unit, focused: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val linked = state is DiscordLinkState.Linked
    Column(
        modifier.clip(RoundedCornerShape(24.dp)).background(if (linked) Brush.horizontalGradient(listOf(SetupSuccess.copy(alpha = 0.06f), SetupCard)) else Brush.horizontalGradient(listOf(SetupCard, SetupCard))).border(1.dp, if (focused) accent.copy(alpha = 0.45f) else SetupLine, RoundedCornerShape(24.dp)).clickable(onClick = onFocus).padding(18.dp, 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(SetupElevated), contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.ic_logo_discord), null, Modifier.size(23.dp))
            }
            Text("Discord", style = setupTitle(23f, 600, SetupText), modifier = Modifier.weight(1f))
            Text(if (linked) "Linked" else "Optional", style = setupSans(13f, 600, if (linked) SetupSuccess else SetupMuted))
        }
        Spacer(Modifier.height(14.dp))
        when (state) {
            is DiscordLinkState.Linked -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SetupGlyph(SetupIcon.Check, SetupSuccess, size = 24.dp)
                Text("Linked as ${state.username}", style = setupSans(18f, 700, SetupSuccess))
            }
            DiscordLinkState.NotConfigured -> Text("Discord is not ready to link on this build. You can try later from the Social hub.", style = setupSans(15f, 500, SetupSecondary, 1.4f))
            is DiscordLinkState.Error -> Column {
                Text(state.message, style = setupSans(15f, 500, SetupMuted))
                Spacer(Modifier.height(10.dp))
                SetupPill("Link Discord", { DiscordSocial.beginLink(context) }, primary = true)
            }
            DiscordLinkState.NotLinked -> Column {
                Text("Optional. Link Discord to see friends and messages in the Social hub.", style = setupSans(15f, 500, SetupSecondary, 1.4f))
                Spacer(Modifier.height(14.dp))
                SetupPill("Link Discord", { DiscordSocial.beginLink(context) }, primary = true)
            }
        }
    }
}

@Composable
private fun NexusScanHint(url: String) {
    val accent = LocalAccentColor.current
    Row {
        Text("Scan the QR code, or open ", style = setupSans(15f, 500, SetupSecondary, 1.4f))
        Text(url, style = setupSans(15f, 700, accent, 1.4f))
        Text(" and enter this code.", style = setupSans(15f, 500, SetupSecondary, 1.4f))
    }
}

@Composable
private fun PreviewNexusQr() {
    val bitmap = remember { renderQrNow("https://overclockedhq.com/rift-link") }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        bitmap?.let { Image(it, "Nexus sign-in QR code", Modifier.size(146.dp).background(Color.White, RoundedCornerShape(12.dp)).padding(9.dp)) }
        Column {
            Text("Sign in to Nexus", style = setupTitle(23f, 600, SetupText))
            NexusScanHint("overclockedhq.com/rift-link")
            Spacer(Modifier.height(12.dp))
            Text("PREVIEW", style = setupMono(30f, SetupText))
            Spacer(Modifier.height(10.dp))
            Text("Waiting for approval", style = setupSans(14f, 500, SetupMuted))
        }
    }
}

@Composable
private fun PreviewSteamQr() {
    val bitmap = remember { renderQrNow("https://steamcommunity.com") }
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        bitmap?.let { Image(it, "Steam sign-in QR code", Modifier.size(132.dp).background(Color.White, RoundedCornerShape(12.dp)).padding(7.dp)) }
        Column {
            Text("Optional. Sign in with the Steam app to see friends in the Social hub.", style = setupSans(15f, 500, SetupSecondary, 1.4f))
            Spacer(Modifier.height(8.dp))
            Text("Scan with the Steam app", style = setupSans(15f, 600, SetupText))
            Text("Waiting for approval", style = setupSans(14f, 500, SetupMuted))
        }
    }
}

private fun Color.compositeAcc(over: Color): Color {
    val a = alpha
    return Color(red * a + over.red * (1 - a), green * a + over.green * (1 - a), blue * a + over.blue * (1 - a), 1f)
}

private fun renderQrNow(content: String): ImageBitmap? = runCatching {
    val sizePx = 512
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    for (x in 0 until sizePx) for (y in 0 until sizePx) {
        bitmap.setPixel(x, y, if (matrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
    }
    bitmap.asImageBitmap()
}.getOrNull()

private suspend fun renderQr(content: String): ImageBitmap? = withContext(Dispatchers.Default) {
    runCatching {
        val sizePx = 512
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        for (x in 0 until sizePx) for (y in 0 until sizePx) {
            bitmap.setPixel(x, y, if (matrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
        }
        bitmap.asImageBitmap()
    }.getOrNull()
}
