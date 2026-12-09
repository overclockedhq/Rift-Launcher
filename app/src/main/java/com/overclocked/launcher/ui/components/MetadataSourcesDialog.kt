package com.overclocked.launcher.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.controlcenter.sans
import com.overclocked.launcher.data.MetadataAggregator
import com.overclocked.launcher.data.MetadataCredentials
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Summary for the Settings row: "None set" or "N of 5 set". */
fun metadataSourcesSummary(creds: MetadataCredentials): String =
    if (creds.configuredCount == 0) "None set. Keyless sources only" else "${creds.configuredCount} of 5 set"

/**
 * Settings → Artwork & SteamGridDB → Metadata sources. Every login is
 * optional; with nothing set, the keyless sources still run.
 */
@Composable
fun MetadataSourcesDialog(
    initial: MetadataCredentials,
    onSave: (MetadataCredentials) -> Unit,
    onDismiss: () -> Unit,
) {
    val accent = LocalAccentColor.current
    val scope = rememberCoroutineScope()
    var ssDevId by remember { mutableStateOf(initial.screenScraperDevId) }
    var ssDevPw by remember { mutableStateOf(initial.screenScraperDevPassword) }
    var ssUser by remember { mutableStateOf(initial.screenScraperUser) }
    var ssPw by remember { mutableStateOf(initial.screenScraperPassword) }
    var tgdbKey by remember { mutableStateOf(initial.theGamesDbKey) }
    var mobyKey by remember { mutableStateOf(initial.mobyGamesKey) }
    var igdbId by remember { mutableStateOf(initial.igdbClientId) }
    var igdbSecret by remember { mutableStateOf(initial.igdbClientSecret) }
    var emuUser by remember { mutableStateOf(initial.emuMoviesUser) }
    var emuKey by remember { mutableStateOf(initial.emuMoviesKey) }
    var ssTest by remember { mutableStateOf<String?>(null) }
    var tgdbTest by remember { mutableStateOf<String?>(null) }
    var mobyTest by remember { mutableStateOf<String?>(null) }
    var igdbTest by remember { mutableStateOf<String?>(null) }

    fun current() = MetadataCredentials(
        screenScraperDevId = ssDevId.trim(), screenScraperDevPassword = ssDevPw.trim(),
        screenScraperUser = ssUser.trim(), screenScraperPassword = ssPw,
        theGamesDbKey = tgdbKey.trim(), mobyGamesKey = mobyKey.trim(),
        igdbClientId = igdbId.trim(), igdbClientSecret = igdbSecret.trim(),
        emuMoviesUser = emuUser.trim(), emuMoviesKey = emuKey.trim(),
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OverclockedColors.CardElevated,
        title = { Text("Metadata sources", color = OverclockedColors.TextPrimary) },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
                Hint(
                    "Descriptions, facts & gameplay video for your games. Every login is optional. With nothing set, " +
                        "the keyless sources still run and SteamGridDB keeps handling the artwork."
                )
                Header("ScreenScraper. Primary (descriptions, art, video, manuals)")
                Hint(
                    "Needs Rift's developer credentials. Register Rift free at screenscraper.fr (Developer area). " +
                        "The user login is optional and lifts the daily quota."
                )
                Field("Developer ID", ssDevId) { ssDevId = it }
                Field("Developer password", ssDevPw, secret = true) { ssDevPw = it }
                Field("Username (optional)", ssUser) { ssUser = it }
                Field("Password (optional)", ssPw, secret = true) { ssPw = it }
                TestRow("Test ScreenScraper", ssTest) {
                    ssTest = "Testing…"
                    scope.launch {
                        val c = current()
                        ssTest = if (!c.hasScreenScraper) "Add the developer ID and password first" else
                            when (withContext(Dispatchers.IO) { MetadataAggregator.ScreenScraper.test(c) }) {
                                MetadataAggregator.ScreenScraper.Check.VALID -> "ScreenScraper login works ✓"
                                MetadataAggregator.ScreenScraper.Check.INVALID -> "Login rejected. Check the developer credentials"
                                MetadataAggregator.ScreenScraper.Check.NETWORK_ERROR -> "Couldn't reach ScreenScraper"
                            }
                    }
                }
                Header("TheGamesDB. Descriptions, art, screenshots")
                Hint("Free API key from thegamesdb.net (Account → API).")
                Field("API key", tgdbKey, secret = true) { tgdbKey = it }
                TestRow("Test TheGamesDB", tgdbTest) {
                    tgdbTest = "Testing…"
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { MetadataAggregator.TheGamesDb.test(tgdbKey.trim()) }
                        tgdbTest = if (ok) "TheGamesDB key works ✓" else "Key rejected or unreachable. Check the key"
                    }
                }
                Header("MobyGames. Descriptions, screenshots, covers")
                Hint("Free API key from mobygames.com (API section).")
                Field("API key", mobyKey, secret = true) { mobyKey = it }
                TestRow("Test MobyGames", mobyTest) {
                    mobyTest = "Testing…"
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { MetadataAggregator.MobyGames.test(mobyKey.trim()) }
                        mobyTest = if (ok) "MobyGames key works ✓" else "Key rejected or unreachable. Check the key"
                    }
                }
                Header("IGDB. Descriptions, screenshots, trailers, ratings")
                Hint(
                    "Free Twitch developer app at dev.twitch.tv. Paste its client ID and secret. " +
                        "The token is fetched on-device and never stored."
                )
                Field("Client ID", igdbId) { igdbId = it }
                Field("Client secret", igdbSecret, secret = true) { igdbSecret = it }
                TestRow("Test IGDB", igdbTest) {
                    igdbTest = "Testing…"
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { MetadataAggregator.Igdb.test(current()) }
                        igdbTest = if (ok) "IGDB login works ✓" else "Login rejected or unreachable. Check the client ID and secret"
                    }
                }
                Header("EmuMovies. Gameplay videos & manuals")
                Hint("Member API key from your EmuMovies account page. Full video access is a paid subscription.")
                Field("Username", emuUser) { emuUser = it }
                Field("API key", emuKey, secret = true) { emuKey = it }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(current()); onDismiss() }) { Text("Save", color = accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = OverclockedColors.TextMuted) }
        }
    )
}

@Composable
private fun Header(text: String) {
    Spacer(Modifier.height(14.dp))
    Text(text, style = sans(13.5f, 800, OverclockedColors.TextPrimary))
}

@Composable
private fun Hint(text: String) {
    Text(text, style = sans(11.5f, 600, OverclockedColors.TextMuted), modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun Field(label: String, value: String, secret: Boolean = false, onChange: (String) -> Unit) {
    val accent = LocalAccentColor.current
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, color = OverclockedColors.TextMuted) },
        singleLine = true,
        visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = if (secret) KeyboardOptions(keyboardType = KeyboardType.Password) else KeyboardOptions.Default,
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = OverclockedColors.TextPrimary,
            unfocusedTextColor = OverclockedColors.TextPrimary,
            focusedBorderColor = accent,
            cursorColor = accent,
        )
    )
}

@Composable
private fun TestRow(label: String, result: String?, onTest: () -> Unit) {
    val accent = LocalAccentColor.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        TextButton(onClick = onTest) { Text(label, color = accent) }
        if (result != null) {
            Text(
                result,
                style = sans(11.5f, 700, if (result.contains("✓")) OverclockedColors.Ok else OverclockedColors.TextMuted),
                modifier = Modifier.weight(1f)
            )
        }
    }
}
