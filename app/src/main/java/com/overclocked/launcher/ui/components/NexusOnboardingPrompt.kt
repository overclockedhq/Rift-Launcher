package com.overclocked.launcher.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.overclocked.launcher.controlcenter.Cc
import com.overclocked.launcher.controlcenter.ccClick
import com.overclocked.launcher.controlcenter.riftTitle
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.Ochq
import com.overclocked.launcher.ui.theme.LocalAccentColor
import kotlinx.coroutines.delay

/** Signup page verified on https://overclockedhq.com/signup. */
const val NEXUS_SIGNUP_URL = "https://overclockedhq.com/signup"

/** Lets Settings and a launch extra reopen the invite for testers. */
object NexusInvitePreview {
    var requested by mutableStateOf(false)
}

private val CardBg = Color(0xFF18171D)
private val ProfileBg = Color(0xFF1C1B21)
private val Scrim = Color(0xE60D0B0E)
private val PlayGreen = Color(0xFF7FE3B0)

private enum class NexusInvitePane { PITCH, LINK, SIGNUP }

/**
 * One-time invite for existing users to get or link an Overclocked HQ
 * account for Nexus. [preview] skips persistence so a tester can
 * reopen it, including while already linked.
 *
 * Dialog windows use device density. On an Odin 3 that is about
 * 925x520 dp, so this prompt scales from the dialog pixel size the
 * same way the Social hub does, instead of treating mockup pixels
 * as device dp.
 */
@Composable
fun NexusOnboardingPrompt(
    preview: Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val link by Ochq.state.collectAsState()
    var pane by remember { mutableStateOf(NexusInvitePane.PITCH) }
    val linkFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) { Ochq.init(context) }
    LaunchedEffect(pane) {
        delay(80)
        runCatching { linkFocus.requestFocus() }
    }
    LaunchedEffect(link.linked, pane) {
        if (link.linked && pane == NexusInvitePane.LINK && !preview) onDismiss()
    }

    fun later() = onDismiss()

    Dialog(
        onDismissRequest = ::later,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(Scrim)
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (e.key) {
                        Key.ButtonB, Key.Back, Key.Escape -> {
                            if (pane != NexusInvitePane.PITCH) pane = NexusInvitePane.PITCH
                            else later()
                            true
                        }
                        else -> false
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val mockupScale = minOf(widthPx / 1920f, heightPx / 1080f).coerceIn(0.42f, 1.35f)
            val stacked = widthPx / heightPx < 1.35f || widthPx < 1100f
            CompositionLocalProvider(
                LocalDensity provides Density(density = mockupScale, fontScale = 1f),
            ) {
                BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    val compact = stacked
                    val cardMax = if (compact) 920.dp else 1280.dp
                    Column(
                        Modifier
                            .padding(horizontal = 28.dp, vertical = 20.dp)
                            .widthIn(max = cardMax)
                            .fillMaxWidth()
                            .heightIn(max = maxHeight - 24.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(ProfileBg)
                            .border(1.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(24.dp))
                            .drawBehind {
                                drawRect(
                                    brush = Brush.linearGradient(
                                        colors = listOf(accent.copy(alpha = 0.30f), accent.copy(alpha = 0.08f), Color.Transparent),
                                        start = Offset.Zero,
                                        end = Offset(size.width * 0.75f, size.height),
                                    ),
                                )
                            }
                            .verticalScroll(rememberScrollState())
                            .padding(if (compact) 18.dp else 26.dp),
                    ) {
                        when (pane) {
                            NexusInvitePane.PITCH -> PitchPane(
                                accent = accent,
                                compact = compact,
                                linked = link.linked,
                                username = link.username,
                                preview = preview,
                                linkFocus = linkFocus,
                                onLinkNow = { pane = NexusInvitePane.LINK },
                                onSignup = { pane = NexusInvitePane.SIGNUP },
                                onLater = ::later,
                            )
                            NexusInvitePane.LINK -> LinkPane(
                                accent = accent,
                                compact = compact,
                                linked = link.linked,
                                username = link.username,
                                linkFocus = linkFocus,
                                onLinked = onDismiss,
                                onBack = { pane = NexusInvitePane.PITCH },
                            )
                            NexusInvitePane.SIGNUP -> SignupPane(
                                accent = accent,
                                compact = compact,
                                linkFocus = linkFocus,
                                onHaveAccount = { pane = NexusInvitePane.LINK },
                                onBack = { pane = NexusInvitePane.PITCH },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PitchPane(
    accent: Color,
    compact: Boolean,
    linked: Boolean,
    username: String?,
    preview: Boolean,
    linkFocus: FocusRequester,
    onLinkNow: () -> Unit,
    onSignup: () -> Unit,
    onLater: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier
                .size(if (compact) 44.dp else 56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(CardBg)
                .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            NexusLogo(tint = accent, size = if (compact) 28.dp else 34.dp)
        }
        Column(Modifier.weight(1f)) {
            Text("Nexus", style = riftTitle(if (compact) 22f else 26f, 800, Cc.Ink))
            Text("Uses your Overclocked HQ account", style = sans(13f, 600, Cc.Muted))
        }
    }
    Spacer(Modifier.height(if (compact) 10.dp else 14.dp))
    Text(
        "Get or link an Overclocked HQ account to bring Nexus to this handheld.",
        style = riftTitle(if (compact) 16f else 18f, 700, Cc.Ink),
    )
    Spacer(Modifier.height(if (compact) 8.dp else 12.dp))
    val benefits = listOf(
        "Stats and Rift Score synced across handhelds",
        "Your Gamer Card",
        "The Social hub",
        "Add friends and see what they are playing",
        "Messages and leaderboards",
    )
    benefits.forEach { line ->
        Row(
            Modifier.padding(bottom = if (compact) 4.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier
                    .size(7.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(accent),
            )
            Text(line, style = sans(14f, 600, Cc.Muted))
        }
    }
    if (preview && linked) {
        Spacer(Modifier.height(8.dp))
        Text(
            if (!username.isNullOrBlank()) "Preview: already signed in as $username."
            else "Preview: this handheld is already linked.",
            style = sans(12.5f, 600, PlayGreen),
        )
    }
    Spacer(Modifier.height(if (compact) 12.dp else 18.dp))
    if (compact) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            InviteButton("Link now", accent, filled = true, modifier = Modifier.fillMaxWidth().focusRequester(linkFocus), onClick = onLinkNow)
            InviteButton("Maybe later", accent, filled = false, modifier = Modifier.fillMaxWidth(), onClick = onLater)
            InviteButton("Create an account", accent, filled = false, modifier = Modifier.fillMaxWidth(), onClick = onSignup)
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            InviteButton("Link now", accent, filled = true, modifier = Modifier.focusRequester(linkFocus), onClick = onLinkNow)
            InviteButton("Maybe later", accent, filled = false, onClick = onLater)
            InviteButton("Create an account", accent, filled = false, onClick = onSignup)
        }
    }
}

@Composable
private fun LinkPane(
    accent: Color,
    compact: Boolean,
    linked: Boolean,
    username: String?,
    linkFocus: FocusRequester,
    onLinked: () -> Unit,
    onBack: () -> Unit,
) {
    Text("Link this handheld", style = riftTitle(20f, 800, Cc.Ink))
    Spacer(Modifier.height(6.dp))
    Text(
        "Scan the QR code, or open the Nexus link page and enter the code.",
        style = sans(13.5f, 600, Cc.Muted),
    )
    Spacer(Modifier.height(if (compact) 10.dp else 16.dp))
    if (linked) {
        Text(
            if (!username.isNullOrBlank()) "Signed in as $username" else "Signed in to Nexus",
            style = riftTitle(16f, 800, PlayGreen),
        )
        Spacer(Modifier.height(16.dp))
        InviteButton("Done", accent, filled = true, modifier = Modifier.focusRequester(linkFocus), onClick = onLinked)
    } else {
        OchqLinkFlow(onLinked = onLinked, compact = compact)
        Spacer(Modifier.height(if (compact) 10.dp else 16.dp))
        InviteButton("Back", accent, filled = false, modifier = Modifier.focusRequester(linkFocus), onClick = onBack)
    }
}

@Composable
private fun SignupPane(
    accent: Color,
    compact: Boolean,
    linkFocus: FocusRequester,
    onHaveAccount: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var qr by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(Unit) { qr = renderLinkQrBitmap(NEXUS_SIGNUP_URL, 512) }

    Text("Create an Overclocked HQ account", style = riftTitle(20f, 800, Cc.Ink))
    Spacer(Modifier.height(6.dp))
    Text(
        "Scan the QR code, or open the signup page on a phone or computer. Then come back and link this handheld.",
        style = sans(13.5f, 600, Cc.Muted),
    )
    Spacer(Modifier.height(if (compact) 10.dp else 14.dp))
    val qrBlock = @Composable {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            qr?.let { bitmap ->
                Image(
                    bitmap = bitmap,
                    contentDescription = "Overclocked HQ signup QR code",
                    modifier = Modifier
                        .size(if (compact) 132.dp else 196.dp)
                        .background(Color.White, RoundedCornerShape(12.dp))
                        .padding(8.dp),
                )
                Spacer(Modifier.height(8.dp))
            }
            Text(
                NEXUS_SIGNUP_URL.removePrefix("https://"),
                style = sans(13f, 700, accent),
                textAlign = TextAlign.Center,
            )
        }
    }
    if (compact) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            qrBlock()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InviteButton(
                    "Open signup page",
                    accent,
                    filled = true,
                    modifier = Modifier.fillMaxWidth().focusRequester(linkFocus),
                ) {
                    openSignup(context)
                }
                InviteButton("I have an account", accent, filled = false, modifier = Modifier.fillMaxWidth(), onClick = onHaveAccount)
                InviteButton("Back", accent, filled = false, modifier = Modifier.fillMaxWidth(), onClick = onBack)
            }
        }
    } else {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            qrBlock()
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InviteButton(
                    "Open signup page",
                    accent,
                    filled = true,
                    modifier = Modifier.focusRequester(linkFocus),
                ) {
                    openSignup(context)
                }
                InviteButton("I have an account", accent, filled = false, onClick = onHaveAccount)
                InviteButton("Back", accent, filled = false, onClick = onBack)
            }
        }
    }
}

@Composable
private fun InviteButton(
    label: String,
    accent: Color,
    filled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Text(
        label,
        style = sans(13.5f, 800, if (filled) Color.White else Cc.Ink),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (filled) accent else CardBg)
            .border(1.dp, if (filled) accent else Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
            .ccClick(14.dp, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

private fun openSignup(context: android.content.Context) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(NEXUS_SIGNUP_URL))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val opened = runCatching { context.startActivity(intent) }.isSuccess
    if (!opened) {
        Toast.makeText(context, "Open $NEXUS_SIGNUP_URL to create an account", Toast.LENGTH_LONG).show()
    }
}
