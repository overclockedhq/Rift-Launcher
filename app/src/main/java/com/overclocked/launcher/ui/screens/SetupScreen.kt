package com.overclocked.launcher.ui.screens

import com.overclocked.launcher.ui.components.consumeAllPointers
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import com.overclocked.launcher.ui.theme.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import com.overclocked.launcher.controlcenter.glow
import com.overclocked.launcher.ui.components.glassPanel
import androidx.compose.ui.draw.clip
import com.overclocked.launcher.ui.theme.focusOutline
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.overclocked.launcher.data.AppLanguages
import com.overclocked.launcher.data.DiscordLinkState
import com.overclocked.launcher.data.DiscordSocial
import com.overclocked.launcher.data.LauncherDataFolder
import com.overclocked.launcher.data.MetadataAggregator
import com.overclocked.launcher.data.MetadataCredentials
import com.overclocked.launcher.data.Permissions
import com.overclocked.launcher.data.RomScanner
import com.overclocked.launcher.data.ScreenScraperCreds
import com.overclocked.launcher.data.SteamAuth
import com.overclocked.launcher.data.SteamGridDb
import com.overclocked.launcher.ui.components.Kicker
import com.overclocked.launcher.ui.components.NexusSetupStep
import com.overclocked.launcher.ui.components.StableTextField
import com.overclocked.launcher.ui.components.SteamQrSignIn
import com.overclocked.launcher.ui.theme.LocalAccentColor
import com.overclocked.launcher.ui.theme.OverclockedColors
import com.overclocked.launcher.ui.theme.OverclockedTypography
import com.overclocked.launcher.ui.theme.readableOn
import kotlinx.coroutines.launch

/**
 * First-run setup flow — a step-by-step onboarding wizard (v0.1.8,
 * item 9), replacing the v0.1.6 permissions-only screen. Steps, in
 * order (v0.2.0: permissions FIRST — picking the default home app
 * used to restart the wizard from step 1, so the grants now come
 * before anything the user has typed):
 *
 * 1. Permissions — the v0.1.6 checklist, plus "Display over other
 *    apps" for the custom lock screen (v0.2.0, item 10), the
 *    lock-screen note (item 11), and the optional fingerprint
 *    accessibility opt-in beside it (0.5.2, fingerprint devices
 *    only).
 * 2. Language — what the launcher ships with (English only for now;
 *    the choice is stored so it applies when translations land).
 * 3. Profile name — the "Hello, [name]" greeting.
 * 4. ROM folder — one parent folder; console subfolders are
 *    detected and linked automatically (ES-DE layout).
 * 5. Launcher data folder — where scraped images and launcher files
 *    live (item 8): any folder, internal or SD. The launcher creates
 *    its subfolders (scraped-images, etc.) inside it.
 * 7. Scrapers — every metadata source's optional key/account in
 *    one place (SteamGridDB with a Test key check and an optional
 *    scrape right here, plus ScreenScraper, TheGamesDB, MobyGames,
 *    IGDB and EmuMovies). Same storage as Settings → Artwork &
 *    SteamGridDB, so entering a key here is entering it there.
 * 8. Accounts — optional Nexus sign-in (Overclocked HQ), plus
 *    Steam and Discord linking. Nexus lives in [NexusSetupStep]
 *    so a later wizard redesign can keep that piece unchanged.
 *
 * Every step is skippable (Skip on each step), nothing blocks the
 * launcher, and the whole wizard re-runs from Settings
 * ("Permissions & setup"). Status is live: returning from a system
 * page refreshes the permissions checklist on resume. The wizard
 * step itself survives the activity being recreated (e.g. coming
 * back from the system home-app picker) — `rememberSaveable` —
 * so it resumes where the user left off instead of jumping back
 * to step 1 (v0.2.0, item 4).
 *
 * Only grants the launcher actually uses are listed. Storage /
 * media permissions are deliberately absent — backgrounds, GIF live
 * wallpapers, photos and ROM folders all go through the system file
 * picker (SAF), which grants per-file access with no runtime
 * permission — and the launcher never posts its own notifications,
 * so POST_NOTIFICATIONS is not needed either.
 */
@Composable
fun SetupScreen(
    isFirstRun: Boolean,
    onDone: () -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    onRequestHomeRole: () -> Unit,
    // Wizard state (v0.1.8, item 9) — all optional, with sensible
    // defaults, so the screen still works as a plain checklist.
    languageCode: String = AppLanguages.ENGLISH,
    onLanguageSelected: (String) -> Unit = {},
    userName: String = "",
    onProfileNameChanged: (String) -> Unit = {},
    parentRomFolder: String? = null,
    parentMatchedSystems: Set<String> = emptySet(),
    onPickParentFolder: () -> Unit = {},
    dataFolderUri: String? = null,
    onDataFolderPicked: (Uri?) -> Unit = {},
    steamGridDbKey: String = "",
    onSteamGridDbKeyChanged: (String) -> Unit = {},
    onTestApiKey: (String, (SteamGridDb.KeyCheck) -> Unit) -> Unit = { _, _ -> },
    // Scrapers step: the metadata sources' optional logins/keys,
    // the exact same state Settings edits (MainActivity wires both
    // to repository.metadataCredentials).
    metadataCreds: MetadataCredentials = MetadataCredentials(),
    onMetadataCredsChanged: (MetadataCredentials) -> Unit = {},
    scrapingArtwork: Boolean = false,
    scrapeProgress: String? = null,
    onScrapeAll: () -> Unit = {},
    // Custom lock screen (v0.2.0, items 10 + 11): the overlay grant
    // lives in the permissions step now, so the lock screen can be
    // switched on right here in first-run setup.
    overlayGranted: Boolean = false,
    onOpenOverlaySettings: () -> Unit = {},
    lockScreenEnabled: Boolean = false,
    onLockScreenChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    /** Preview only: the step to open on. */
    initialStep: Int = 0
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Live status, refreshed whenever we come back to the launcher
    // (e.g. after flipping a toggle in system Settings).
    var refreshTick by remember { mutableStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    @Suppress("UNUSED_EXPRESSION")
    refreshTick

    // The data-folder picker (v0.1.8, item 8): OpenDocumentTree gives
    // a persistable tree URI — MainActivity takes the permission and
    // stores it when it comes back.
    val dataFolderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> onDataFolderPicked(uri) }

    val stepTitles = listOf(
        "Permissions",
        // v0.4.0 (31): control center permissions, on/off, AYN side bar, beta notice.
        "Control center",
        "Language",
        "Profile name",
        "ROM folder",
        "Launcher data folder",
        "Scrapers",
        "Accounts"
    )
    // v0.2.0, item 4: saveable, so returning from a system page
    // (e.g. the default-home picker) resumes the wizard where the
    // user left off instead of restarting it at step 1.
    var step by rememberSaveable { mutableStateOf(initialStep) }
    fun next() { step = (step + 1).coerceAtMost(stepTitles.size - 1) }
    fun back() { step = (step - 1).coerceAtLeast(0) }
    val lastStep = step == stepTitles.size - 1

    BackHandler(enabled = true) {
        if (step > 0) back() else onDone()
    }

    fun openIntent(intent: Intent, label: String) {
        val resolved = intent.resolveActivity(context.packageManager) != null
        if (resolved) {
            runCatching { context.startActivity(intent) }
        } else {
            Toast.makeText(context, "Couldn't open $label", Toast.LENGTH_SHORT).show()
        }
    }

    val permissionItems = listOf(
        SetupItem(
            title = "Default home app",
            description = "Makes this launcher your home screen, so the Home key always comes back here.",
            granted = Permissions.isDefaultHome(context),
            actionLabel = "Choose default home app",
            onAction = onRequestHomeRole
        ),
        // v0.2.0, item 10: the lock screen needs "Display over
        // other apps" — without it the lock screen simply never
        // appears. Granted here in setup, not only in Settings.
        SetupItem(
            title = "Display over other apps",
            description = "Lets the custom lock screen show over the system lock screen.",
            granted = overlayGranted,
            actionLabel = "Open display over other apps",
            onAction = onOpenOverlaySettings
        ),
        SetupItem(
            title = "Notification access",
            description = "Lets the Notifications panel (${com.overclocked.launcher.ui.components.controllerKeyName("R2", com.overclocked.launcher.ui.components.LocalControllerType.current)}) list your device notifications.",
            granted = Permissions.hasNotificationAccess(context),
            actionLabel = "Open notification access",
            onAction = { openIntent(Permissions.notificationAccessIntent(), "Notification access") }
        ),
        SetupItem(
            title = "Modify system settings",
            description = "Lets the brightness slider in the control center actually change brightness.",
            granted = Permissions.canWriteSettings(context),
            actionLabel = "Open system settings",
            onAction = { openIntent(Permissions.writeSettingsIntent(context), "System settings") }
        ),
        SetupItem(
            title = "Do Not Disturb access",
            description = "Lets the Do Not Disturb toggle in the control center switch it on and off.",
            granted = Permissions.hasDndAccess(context),
            actionLabel = "Open Do Not Disturb access",
            onAction = { openIntent(Permissions.dndAccessIntent(), "Do Not Disturb access") }
        ),
        SetupItem(
            title = "Bluetooth",
            description = "Lets the Bluetooth toggle in the control center switch Bluetooth on and off.",
            granted = Permissions.hasBluetoothConnect(context),
            actionLabel = "Grant Bluetooth permission",
            onAction = onRequestBluetoothPermission
        )
    )
    val grantedCount = permissionItems.count { it.granted }

    // v0.1.7: this screen is an overlay on top of the home content,
    // so it must paint its own opaque background — without one the
    // home screen showed straight through it and it looked broken.
    // Always the solid default surface, independent of the dock
    // transparency slider (that only tints the dock's own Surface).
    Column(
        modifier = modifier
            .fillMaxSize()
            // B77: taps on empty space never reach the launcher underneath.
            .consumeAllPointers()
            .background(OverclockedColors.Background)
            // v0.3.0: the redesign's soft accent wash, still opaque.
            .background(
                androidx.compose.ui.graphics.Brush.radialGradient(
                    listOf(accent.copy(alpha = 0.10f), androidx.compose.ui.graphics.Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(0f, 0f),
                    radius = 1400f
                )
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 36.dp, vertical = 28.dp)
    ) {
        Text(
            text = if (isFirstRun) "First-run setup" else "Setup wizard",
            style = com.overclocked.launcher.controlcenter.riftTitle(26f, 800, OverclockedColors.TextPrimary)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Step ${step + 1} of ${stepTitles.size}: ${stepTitles[step]}. " +
                "Skip anything. The launcher still works, and you can re-run this wizard from Settings any time.",
            style = OverclockedTypography.bodyMedium,
            color = OverclockedColors.TextMuted
        )
        Spacer(modifier = Modifier.height(14.dp))
        // v0.3.0: numbered step pills (tap to jump) and a progress bar.
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            stepTitles.forEachIndexed { index, title ->
                com.overclocked.launcher.ui.components.SegPill(
                    label = "${index + 1} · $title",
                    selected = index == step,
                    onClick = { step = index },
                    modifier = Modifier
                        .background(
                            androidx.compose.ui.graphics.Color(0x8C1E1D24),
                            androidx.compose.foundation.shape.RoundedCornerShape(999.dp)
                        )
                        .border(
                            1.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.07f),
                            androidx.compose.foundation.shape.RoundedCornerShape(999.dp)
                        )
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        androidx.compose.foundation.layout.Box(
            Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(androidx.compose.ui.graphics.Color(0xFF24232B), androidx.compose.foundation.shape.RoundedCornerShape(2.dp))
        ) {
            androidx.compose.foundation.layout.Box(
                Modifier
                    .fillMaxWidth((step + 1f) / stepTitles.size)
                    .height(4.dp)
                    .background(accent, androidx.compose.foundation.shape.RoundedCornerShape(2.dp))
            )
        }
        Spacer(modifier = Modifier.height(20.dp))

        Column(
            Modifier
                .fillMaxWidth()
                .glassPanel(accent, androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                .padding(horizontal = 28.dp, vertical = 24.dp)
        ) {
        when (step) {
            0 -> WizardStepPermissions(
                items = permissionItems,
                grantedCount = grantedCount,
                lockScreenEnabled = lockScreenEnabled,
                overlayGranted = overlayGranted,
                onLockScreenChanged = onLockScreenChanged,
                onOpenOverlaySettings = onOpenOverlaySettings
            )
            1 -> {
                val (ccCfg, ccPerms, ccActions) = rememberCcPanelState()
                ControlCenterSetupStep(ccCfg, ccPerms, ccActions)
            }
            2 -> WizardStepLanguage(
                languageCode = languageCode,
                onLanguageSelected = onLanguageSelected
            )
            3 -> WizardStepProfileName(
                userName = userName,
                onProfileNameChanged = onProfileNameChanged
            )
            4 -> WizardStepRomFolder(
                parentRomFolder = parentRomFolder,
                parentMatchedSystems = parentMatchedSystems,
                onPickParentFolder = onPickParentFolder
            )
            5 -> WizardStepDataFolder(
                dataFolderUri = dataFolderUri,
                onPickDataFolder = { dataFolderPicker.launch(null) }
            )
            6 -> WizardStepScrapers(
                steamGridDbKey = steamGridDbKey,
                onSteamGridDbKeyChanged = onSteamGridDbKeyChanged,
                onTestApiKey = onTestApiKey,
                metadataCreds = metadataCreds,
                onMetadataCredsChanged = onMetadataCredsChanged,
                scrapingArtwork = scrapingArtwork,
                scrapeProgress = scrapeProgress,
                onScrapeAll = onScrapeAll
            )
            else -> WizardStepAccounts()
        }
        }

        Spacer(modifier = Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (step > 0) {
                com.overclocked.launcher.ui.components.PillButton("Back", onClick = ::back)
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!lastStep) {
                    com.overclocked.launcher.ui.components.PillButton("Skip this step", onClick = ::next)
                    com.overclocked.launcher.ui.components.PillButton("Next  ›", onClick = ::next, primary = true)
                } else {
                    com.overclocked.launcher.ui.components.PillButton("Skip", onClick = onDone)
                    com.overclocked.launcher.ui.components.PillButton(
                        if (isFirstRun) "Done. Start using the launcher" else "Done",
                        onClick = onDone,
                        primary = true
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun WizardStepLanguage(
    languageCode: String,
    onLanguageSelected: (String) -> Unit
) {
    val accent = LocalAccentColor.current
    Text(
        "Pick a language",
        style = com.overclocked.launcher.controlcenter.riftTitle(22f, 800, OverclockedColors.TextPrimary)
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        "The language the launcher shows its menus in.",
        style = OverclockedTypography.bodyMedium,
        color = OverclockedColors.TextMuted
    )
    Spacer(modifier = Modifier.height(12.dp))
    // v0.3.0: language chips in a row; the chosen one has an accent ring.
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AppLanguages.ALL.forEach { (code, label) ->
            val on = languageCode == code
            val shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
            Text(
                text = label,
                style = com.overclocked.launcher.controlcenter.riftTitle(16f, 800, OverclockedColors.TextPrimary),
                modifier = Modifier
                    .then(if (on) Modifier.glow(accent.copy(alpha = 0.35f), 14.dp, shape) else Modifier)
                    .background(androidx.compose.ui.graphics.Color(0xFF1E1D24), shape)
                    .border(if (on) 2.dp else 1.dp, if (on) accent else androidx.compose.ui.graphics.Color.White.copy(alpha = 0.08f), shape)
                    .clip(shape)
                    .clickable { onLanguageSelected(code) }
                    .focusOutline()
                    .padding(horizontal = 26.dp, vertical = 14.dp)
            )
        }
    }
    Text(
        "English is the only language shipped so far. More are coming, and your choice is saved for when they land.",
        style = OverclockedTypography.bodyMedium,
        color = OverclockedColors.TextMuted
    )
}

@Composable
private fun WizardStepProfileName(
    userName: String,
    onProfileNameChanged: (String) -> Unit
) {
    Text(
        "Profile name",
        style = com.overclocked.launcher.controlcenter.riftTitle(22f, 800, OverclockedColors.TextPrimary)
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        "The home screen greets you with it: “Hello, $userName” when set, plain “Hello” when blank.",
        style = OverclockedTypography.bodyMedium,
        color = OverclockedColors.TextMuted
    )
    Spacer(modifier = Modifier.height(12.dp))
    // v0.2.0, item 1: StableTextField keeps its own cursor state —
    // the old plain field was driven straight from the DataStore
    // flow, so every keystroke reset the cursor behind the letter
    // just typed.
    StableTextField(
        value = userName,
        onValueChange = onProfileNameChanged,
        label = "Your name"
    )
}

@Composable
private fun WizardStepRomFolder(
    parentRomFolder: String?,
    parentMatchedSystems: Set<String>,
    onPickParentFolder: () -> Unit
) {
    val accent = LocalAccentColor.current
    Text(
        "ROM folder",
        style = com.overclocked.launcher.controlcenter.riftTitle(22f, 800, OverclockedColors.TextPrimary)
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        "Pick one folder. Your console subfolders inside it are detected and linked automatically (the standard ES-DE layout: ps2, psp, switch, gc, wii, and the rest), and their games show up in the Games tab.",
        style = OverclockedTypography.bodyMedium,
        color = OverclockedColors.TextMuted
    )
    Spacer(modifier = Modifier.height(12.dp))
    Text(
        parentRomFolder?.let { RomScanner.folderDisplayName(it) } ?: "No folder linked yet.",
        style = OverclockedTypography.bodyLarge,
        color = if (parentRomFolder != null) accent else OverclockedColors.TextMuted
    )
    if (parentRomFolder != null && parentMatchedSystems.isNotEmpty()) {
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            "${parentMatchedSystems.size} console folders detected.",
            style = OverclockedTypography.bodyMedium,
            color = OverclockedColors.TextMuted
        )
    }
    Spacer(modifier = Modifier.height(12.dp))
    Button(
        onClick = onPickParentFolder,
        colors = ButtonDefaults.buttonColors(containerColor = accent)
    ) {
        Text(
            if (parentRomFolder != null) "Change folder" else "Pick a ROM folder",
            color = accent.readableOn(),
            style = OverclockedTypography.labelLarge
        )
    }
}

@Composable
private fun WizardStepDataFolder(
    dataFolderUri: String?,
    onPickDataFolder: () -> Unit
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    Text(
        "Launcher data folder",
        style = com.overclocked.launcher.controlcenter.riftTitle(22f, 800, OverclockedColors.TextPrimary)
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        "Where Rift keeps everything it downloads. Create or pick a folder named Rift Launcher (internal storage or an SD card) and Rift sets up its subfolders inside it: Emulators, Drivers, Live Wallpapers, SteamGridDB, ScreenScraperDB and more. Leave it unset to keep downloads in Rift's private storage; you can pick a folder later in Settings.",
        style = OverclockedTypography.bodyMedium,
        color = OverclockedColors.TextMuted
    )
    Spacer(modifier = Modifier.height(12.dp))
    Text(
        LauncherDataFolder.displayName(dataFolderUri) ?: "Internal storage (built-in)",
        style = OverclockedTypography.bodyLarge,
        color = if (dataFolderUri != null) accent else OverclockedColors.TextMuted
    )
    Spacer(modifier = Modifier.height(12.dp))
    Button(
        onClick = onPickDataFolder,
        colors = ButtonDefaults.buttonColors(containerColor = accent)
    ) {
        Text(
            if (dataFolderUri != null) "Change folder" else "Pick a folder",
            color = accent.readableOn(),
            style = OverclockedTypography.labelLarge
        )
    }
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        "If you change it later, art you already scraped stays where it is. Nothing is lost, and new art goes to the new folder.",
        style = OverclockedTypography.bodyMedium,
        color = OverclockedColors.TextMuted
    )
}

/**
 * Step 7, Scrapers: every metadata source's optional key/account
 * in one place, so first-run users don't have to find them later
 * in Settings. One card per source that has credential fields in
 * Settings → Artwork & SteamGridDB (SteamGridDB, ScreenScraper,
 * TheGamesDB, MobyGames, IGDB, EmuMovies), reusing the exact same
 * storage — fields write through on every change, saved keys
 * prefill when the wizard re-runs, and secret fields are masked
 * the same way the Settings dialogs mask them. Test buttons match
 * Settings (EmuMovies has none — its endpoint is unverified).
 * Account linking lives on the Accounts step. The whole step is
 * skippable like every other.
 */
@Composable
private fun WizardStepScrapers(
    steamGridDbKey: String,
    onSteamGridDbKeyChanged: (String) -> Unit,
    onTestApiKey: (String, (SteamGridDb.KeyCheck) -> Unit) -> Unit,
    metadataCreds: MetadataCredentials,
    onMetadataCredsChanged: (MetadataCredentials) -> Unit,
    scrapingArtwork: Boolean,
    scrapeProgress: String?,
    onScrapeAll: () -> Unit
) {
    val accent = LocalAccentColor.current
    val scope = rememberCoroutineScope()
    var testingKey by remember { mutableStateOf(false) }
    var keyTestResult by remember { mutableStateOf<String?>(null) }
    // One test at a time across the metadata sources, like Settings.
    var testing by remember { mutableStateOf<String?>(null) }
    var ssTest by remember { mutableStateOf<String?>(null) }
    var tgdbTest by remember { mutableStateOf<String?>(null) }
    var mobyTest by remember { mutableStateOf<String?>(null) }
    var igdbTest by remember { mutableStateOf<String?>(null) }
    val hasSharedScreenScraper = remember { ScreenScraperCreds.sharedCreds() != null }
    // Local draft, seeded from the saved credentials (so re-running
    // the wizard prefills) and written through on every change.
    // Editing from the draft instead of the flow prop means hopping
    // between fields quickly can't revert the previous field while
    // the DataStore round-trip is still in flight.
    var creds by remember { mutableStateOf(metadataCreds) }
    var credsEdited by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(metadataCreds) {
        if (!credsEdited) creds = metadataCreds
    }
    fun updateCreds(new: MetadataCredentials) {
        credsEdited = true
        creds = new
        onMetadataCredsChanged(new)
    }

    Text(
        "Scrapers",
        style = com.overclocked.launcher.controlcenter.riftTitle(22f, 800, OverclockedColors.TextPrimary)
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        "Where game art, descriptions and videos come from. Every key here is optional and free to get, and anything you skip can be added later in Settings. Keys are stored on this device only and are never logged or shared.",
        style = OverclockedTypography.bodyMedium,
        color = OverclockedColors.TextMuted
    )
    Spacer(modifier = Modifier.height(16.dp))

    // SteamGridDB first: it was this step's original content, and
    // the scrape-now button is the visible first-run payoff.
    ScraperCard(
        title = "SteamGridDB",
        description = "Game artwork (grids, heroes, logos). A free key at steamgriddb.com (Profile → API). Without one, games show no art."
    ) {
        // v0.2.0, item 3: StableTextField keeps its own cursor state
        // — a plain field driven from the DataStore flow made pastes
        // vanish and typing jump back.
        StableTextField(
            value = steamGridDbKey,
            onValueChange = { onSteamGridDbKeyChanged(it); keyTestResult = null },
            label = "API key"
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    if (steamGridDbKey.isBlank() || testingKey) return@Button
                    testingKey = true
                    keyTestResult = null
                    onTestApiKey(steamGridDbKey) { result ->
                        testingKey = false
                        keyTestResult = when (result) {
                            SteamGridDb.KeyCheck.VALID -> "Key is valid ✓"
                            SteamGridDb.KeyCheck.INVALID -> "Key was rejected. Check the key"
                            SteamGridDb.KeyCheck.NETWORK_ERROR -> "Couldn't reach SteamGridDB. Check the connection and try again"
                        }
                    }
                },
                enabled = steamGridDbKey.isNotBlank() && !testingKey,
                colors = ButtonDefaults.buttonColors(containerColor = OverclockedColors.CardElevated)
            ) {
                Text(if (testingKey) "Testing…" else "Test key", color = OverclockedColors.TextPrimary, style = OverclockedTypography.labelLarge)
            }
            Button(
                onClick = onScrapeAll,
                enabled = steamGridDbKey.isNotBlank() && !scrapingArtwork,
                colors = ButtonDefaults.buttonColors(containerColor = accent)
            ) {
                Text(
                    if (scrapingArtwork) (scrapeProgress ?: "Scraping…") else "Scrape artwork now",
                    color = accent.readableOn(),
                    style = OverclockedTypography.labelLarge
                )
            }
        }
        keyTestResult?.let { result ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                result,
                style = OverclockedTypography.bodyMedium,
                color = if (result.startsWith("Key is valid")) accent else OverclockedColors.TextMuted
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "“Scrape artwork now” is optional. It fills in your library's art right here, so the home screen already has pictures the first time you see it.",
            style = OverclockedTypography.bodyMedium,
            color = OverclockedColors.TextMuted
        )
    }

    ScraperCard(
        title = "ScreenScraper",
        description = "The main metadata source: descriptions, art, video, manuals and box spines. " +
            if (hasSharedScreenScraper) {
                "Rift already includes shared access, so there's nothing to enter — add your own developer credentials only to use your own account instead. Clearing them goes back to the shared access. The user login is optional and lifts the daily quota."
            } else {
                "This build has no shared access. Enter your developer ID and password from screenscraper.fr (Developer area). The user login is optional and lifts the daily quota."
            }
    ) {
        StableTextField(
            value = creds.screenScraperDevId,
            onValueChange = { updateCreds(creds.copy(screenScraperDevId = it)); ssTest = null },
            label = if (hasSharedScreenScraper) "Your developer ID (optional)" else "Developer ID"
        )
        Spacer(modifier = Modifier.height(8.dp))
        StableTextField(
            value = creds.screenScraperDevPassword,
            onValueChange = { updateCreds(creds.copy(screenScraperDevPassword = it)); ssTest = null },
            label = if (hasSharedScreenScraper) "Your developer password (optional)" else "Developer password",
            password = true
        )
        Spacer(modifier = Modifier.height(8.dp))
        StableTextField(
            value = creds.screenScraperUser,
            onValueChange = { updateCreds(creds.copy(screenScraperUser = it)); ssTest = null },
            label = "Your ScreenScraper username (optional)"
        )
        Spacer(modifier = Modifier.height(8.dp))
        StableTextField(
            value = creds.screenScraperPassword,
            onValueChange = { updateCreds(creds.copy(screenScraperPassword = it)); ssTest = null },
            label = "Your ScreenScraper password (optional)",
            password = true
        )
        Spacer(modifier = Modifier.height(12.dp))
        ScraperTestButton(
            label = "Test ScreenScraper",
            testing = testing == "ss",
            // Test works with blank fields too when shared build credentials exist.
            enabled = testing == null,
            result = ssTest
        ) {
            testing = "ss"; ssTest = null
            scope.launch {
                ssTest = when (MetadataAggregator.ScreenScraper.test(creds)) {
                    MetadataAggregator.ScreenScraper.Check.VALID -> "ScreenScraper login works ✓"
                    MetadataAggregator.ScreenScraper.Check.INVALID -> "Login rejected. Check your developer ID/password or ScreenScraper login"
                    MetadataAggregator.ScreenScraper.Check.BUSY_OR_LIMIT -> "ScreenScraper is busy or rate-limited right now. Try again shortly (or add a ScreenScraper login)"
                    MetadataAggregator.ScreenScraper.Check.NETWORK_ERROR -> "Could not reach ScreenScraper"
                }
                testing = null
            }
        }
    }

    ScraperCard(
        title = "TheGamesDB",
        description = "Descriptions, art and screenshots. Free API key from thegamesdb.net (Account → API)."
    ) {
        StableTextField(
            value = creds.theGamesDbKey,
            onValueChange = { updateCreds(creds.copy(theGamesDbKey = it)); tgdbTest = null },
            label = "TheGamesDB API key"
        )
        Spacer(modifier = Modifier.height(12.dp))
        ScraperTestButton(
            label = "Test TheGamesDB",
            testing = testing == "tgdb",
            enabled = creds.theGamesDbKey.isNotBlank() && testing == null,
            result = tgdbTest
        ) {
            testing = "tgdb"; tgdbTest = null
            scope.launch {
                tgdbTest = if (MetadataAggregator.TheGamesDb.test(creds.theGamesDbKey.trim())) {
                    "TheGamesDB key works ✓"
                } else {
                    "Key rejected or unreachable. Check the key"
                }
                testing = null
            }
        }
    }

    ScraperCard(
        title = "MobyGames",
        description = "Descriptions, screenshots and covers. Free API key from mobygames.com (API section)."
    ) {
        StableTextField(
            value = creds.mobyGamesKey,
            onValueChange = { updateCreds(creds.copy(mobyGamesKey = it)); mobyTest = null },
            label = "MobyGames API key"
        )
        Spacer(modifier = Modifier.height(12.dp))
        ScraperTestButton(
            label = "Test MobyGames",
            testing = testing == "moby",
            enabled = creds.mobyGamesKey.isNotBlank() && testing == null,
            result = mobyTest
        ) {
            testing = "moby"; mobyTest = null
            scope.launch {
                mobyTest = if (MetadataAggregator.MobyGames.test(creds.mobyGamesKey.trim())) {
                    "MobyGames key works ✓"
                } else {
                    "Key rejected or unreachable. Check the key"
                }
                testing = null
            }
        }
    }

    ScraperCard(
        title = "IGDB",
        description = "Descriptions, screenshots, trailers and ratings. Free Twitch developer app at dev.twitch.tv — paste its client ID and secret. The token is fetched on-device and never stored."
    ) {
        StableTextField(
            value = creds.igdbClientId,
            onValueChange = { updateCreds(creds.copy(igdbClientId = it)); igdbTest = null },
            label = "Twitch client ID"
        )
        Spacer(modifier = Modifier.height(8.dp))
        StableTextField(
            value = creds.igdbClientSecret,
            onValueChange = { updateCreds(creds.copy(igdbClientSecret = it)); igdbTest = null },
            label = "Twitch client secret",
            password = true
        )
        Spacer(modifier = Modifier.height(12.dp))
        ScraperTestButton(
            label = "Test IGDB",
            testing = testing == "igdb",
            enabled = creds.igdbClientId.isNotBlank() &&
                creds.igdbClientSecret.isNotBlank() && testing == null,
            result = igdbTest
        ) {
            testing = "igdb"; igdbTest = null
            scope.launch {
                igdbTest = if (MetadataAggregator.Igdb.test(creds)) {
                    "IGDB login works ✓"
                } else {
                    "Login rejected or unreachable. Check the client ID and secret"
                }
                testing = null
            }
        }
    }

    ScraperCard(
        title = "EmuMovies",
        description = "Gameplay videos and manuals. Member API key from your EmuMovies account page. Full video access is a paid subscription."
    ) {
        StableTextField(
            value = creds.emuMoviesUser,
            onValueChange = { updateCreds(creds.copy(emuMoviesUser = it)) },
            label = "EmuMovies username (optional)"
        )
        Spacer(modifier = Modifier.height(8.dp))
        StableTextField(
            value = creds.emuMoviesKey,
            onValueChange = { updateCreds(creds.copy(emuMoviesKey = it)) },
            label = "EmuMovies API key"
        )
        // No Test button: the EmuMovies endpoint is unverified, same
        // as in Settings — see MetadataSources.EmuMovies.
    }
}

/** One source's card in the Scrapers step, matching the permissions step's cards. */
@Composable
private fun ScraperCard(
    title: String,
    description: String,
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = com.overclocked.launcher.ui.theme.tileCardColor()),
        border = com.overclocked.launcher.ui.theme.TileBorder,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                title,
                style = com.overclocked.launcher.controlcenter.riftTitle(22f, 800, OverclockedColors.TextPrimary)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                description,
                style = OverclockedTypography.bodyMedium,
                color = OverclockedColors.TextMuted
            )
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

/** Test button + result line, mirroring the Settings metadata dialogs. */
@Composable
private fun ScraperTestButton(
    label: String,
    testing: Boolean,
    enabled: Boolean,
    result: String?,
    onTest: () -> Unit
) {
    val accent = LocalAccentColor.current
    Button(
        onClick = onTest,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = OverclockedColors.CardElevated)
    ) {
        Text(
            if (testing) "Testing…" else label,
            color = OverclockedColors.TextPrimary,
            style = OverclockedTypography.labelLarge
        )
    }
    result?.let {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            it,
            style = OverclockedTypography.bodyMedium,
            color = if (it.endsWith("✓")) accent else OverclockedColors.TextMuted
        )
    }
}

@Composable
private fun WizardStepPermissions(
    items: List<SetupItem>,
    grantedCount: Int,
    lockScreenEnabled: Boolean = false,
    overlayGranted: Boolean = false,
    onLockScreenChanged: (Boolean) -> Unit = {},
    onOpenOverlaySettings: () -> Unit = {}
) {
    val accent = LocalAccentColor.current
    Text(
        "Permissions",
        style = com.overclocked.launcher.controlcenter.riftTitle(22f, 800, OverclockedColors.TextPrimary)
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        "A few grants make everything work. Skip anything. The launcher still works, and anything you skip just shows as not granted.",
        style = OverclockedTypography.bodyMedium,
        color = OverclockedColors.TextMuted
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = "$grantedCount of ${items.size} granted",
        style = OverclockedTypography.labelMedium,
        color = accent
    )
    Spacer(modifier = Modifier.height(16.dp))

    items.forEach { item ->
        Card(
            colors = CardDefaults.cardColors(containerColor = com.overclocked.launcher.ui.theme.tileCardColor()), border = com.overclocked.launcher.ui.theme.TileBorder,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        item.title,
                        style = com.overclocked.launcher.controlcenter.riftTitle(22f, 800, OverclockedColors.TextPrimary),
                        modifier = Modifier.weight(1f)
                    )
                    // v0.2.0, item 7: the mockup's permission pills —
                    // granted is a green pill, not granted a small
                    // orange-yellow oval.
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier
                            .background(
                                color = if (item.granted) OverclockedColors.Ok.copy(alpha = 0.18f)
                                else OverclockedColors.Warn.copy(alpha = 0.18f),
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            if (item.granted) "✓ Granted" else "Not granted",
                            style = OverclockedTypography.labelMedium,
                            color = if (item.granted) OverclockedColors.Ok else OverclockedColors.Warn
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    item.description,
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted
                )
                if (!item.granted) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = item.onAction,
                        colors = ButtonDefaults.buttonColors(containerColor = accent)
                    ) {
                        Text(item.actionLabel, color = accent.readableOn(), style = OverclockedTypography.labelLarge)
                    }
                }
            }
        }
    }

    // Custom lock screen (v0.2.0, items 10 + 11): switch it on right
    // here in setup, with the one-line note that it never replaces
    // Android's own lock — swiping up still shows the PIN /
    // fingerprint unlock underneath.
    Card(
        colors = CardDefaults.cardColors(containerColor = com.overclocked.launcher.ui.theme.tileCardColor()), border = com.overclocked.launcher.ui.theme.TileBorder,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Custom lock screen",
                    style = com.overclocked.launcher.controlcenter.riftTitle(22f, 800, OverclockedColors.TextPrimary),
                    modifier = Modifier.weight(1f)
                )
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .background(
                            color = if (lockScreenEnabled) OverclockedColors.Ok.copy(alpha = 0.18f)
                            else OverclockedColors.Warn.copy(alpha = 0.18f),
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        if (lockScreenEnabled) "On" else "Off",
                        style = OverclockedTypography.labelMedium,
                        color = if (lockScreenEnabled) OverclockedColors.Ok else OverclockedColors.Warn
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "* Won't replace your PIN or fingerprint: Android's lock screen still appears when you swipe up.",
                style = OverclockedTypography.bodyMedium,
                color = OverclockedColors.TextMuted
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = {
                    if (overlayGranted) onLockScreenChanged(!lockScreenEnabled)
                    else onOpenOverlaySettings()
                },
                colors = ButtonDefaults.buttonColors(containerColor = accent)
            ) {
                Text(
                    if (lockScreenEnabled) "Turn off lock screen"
                    else if (overlayGranted) "Turn on lock screen"
                    else "Allow display over other apps",
                    color = accent.readableOn(),
                    style = OverclockedTypography.labelLarge
                )
            }
        }
    }

    // Fingerprint unlock (0.5.2): right beside the custom lock
    // screen, per Chris. Android switches the fingerprint sensor
    // off while a normal lock screen covers the system lock;
    // granting Rift's accessibility service lets it draw the lock
    // screen in a way that keeps fingerprint working. Optional and
    // skippable — without it, swipe up first, then fingerprint.
    // Hidden entirely on devices with no fingerprint hardware.
    // Status re-reads on every recomposition, and the parent
    // refreshes on resume, so returning from Android's
    // accessibility settings flips the pill in place.
    val context = LocalContext.current
    val hasFingerprint = remember {
        context.packageManager.hasSystemFeature(
            android.content.pm.PackageManager.FEATURE_FINGERPRINT
        )
    }
    if (hasFingerprint) {
        val fingerprintGranted =
            com.overclocked.launcher.services.LockScreenAccessibilityService
                .isEnabled(context)
        Card(
            colors = CardDefaults.cardColors(containerColor = com.overclocked.launcher.ui.theme.tileCardColor()), border = com.overclocked.launcher.ui.theme.TileBorder,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Fingerprint unlock",
                        style = com.overclocked.launcher.controlcenter.riftTitle(22f, 800, OverclockedColors.TextPrimary),
                        modifier = Modifier.weight(1f)
                    )
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier
                            .background(
                                color = if (fingerprintGranted) OverclockedColors.Ok.copy(alpha = 0.18f)
                                else OverclockedColors.Warn.copy(alpha = 0.18f),
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            if (fingerprintGranted) "✓ Granted" else "Not granted",
                            style = OverclockedTypography.labelMedium,
                            color = if (fingerprintGranted) OverclockedColors.Ok else OverclockedColors.Warn
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "If your device has a fingerprint sensor, this keeps fingerprint working while the Rift lock screen is showing. Android will warn about accessibility access — Rift only uses it to draw the lock screen and reads nothing on screen. Optional: skip it and swipe up first, then use your fingerprint.",
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted
                )
                if (!fingerprintGranted) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS
                                    )
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accent)
                    ) {
                        Text(
                            "Open accessibility settings",
                            color = accent.readableOn(),
                            style = OverclockedTypography.labelLarge
                        )
                    }
                }
            }
        }
    }

    com.overclocked.launcher.ui.components.SetupDriverFolderCard()
}

/**
 * Optional account linking. Nexus is the featured piece; Steam and
 * Discord stay skippable the same way they are in the Social hub.
 */
@Composable
private fun WizardStepAccounts() {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val discordState by DiscordSocial.linkState.collectAsState()
    var steamTokens by remember { mutableStateOf(SteamAuth.loadTokens(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(Unit) {
        DiscordSocial.init(context)
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) steamTokens = SteamAuth.loadTokens(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Text(
        "Accounts",
        style = com.overclocked.launcher.controlcenter.riftTitle(22f, 800, OverclockedColors.TextPrimary)
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        "Link Nexus, Steam, and Discord if you want them. Every link is optional, and you can do this later from the Social hub or Settings.",
        style = OverclockedTypography.bodyMedium,
        color = OverclockedColors.TextMuted
    )
    Spacer(modifier = Modifier.height(16.dp))
    NexusSetupStep()
    Spacer(modifier = Modifier.height(12.dp))

    Card(
        colors = CardDefaults.cardColors(containerColor = com.overclocked.launcher.ui.theme.tileCardColor()),
        border = com.overclocked.launcher.ui.theme.TileBorder,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "Steam",
                style = com.overclocked.launcher.controlcenter.riftTitle(22f, 800, OverclockedColors.TextPrimary)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Optional. Sign in with the Steam app to see friends in the Social hub.",
                style = OverclockedTypography.bodyMedium,
                color = OverclockedColors.TextMuted
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (steamTokens != null) {
                Text(
                    "Steam is signed in on this handheld.",
                    style = OverclockedTypography.bodyLarge,
                    color = accent
                )
            } else {
                SteamQrSignIn(
                    onSignedIn = { _, _ -> steamTokens = SteamAuth.loadTokens(context) },
                    qrSizeDp = 180.dp
                )
            }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = com.overclocked.launcher.ui.theme.tileCardColor()),
        border = com.overclocked.launcher.ui.theme.TileBorder,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "Discord",
                style = com.overclocked.launcher.controlcenter.riftTitle(22f, 800, OverclockedColors.TextPrimary)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Optional. Link Discord to see friends and messages in the Social hub.",
                style = OverclockedTypography.bodyMedium,
                color = OverclockedColors.TextMuted
            )
            Spacer(modifier = Modifier.height(12.dp))
            when (val state = discordState) {
                is DiscordLinkState.Linked -> Text(
                    "Linked as ${state.username}",
                    style = OverclockedTypography.bodyLarge,
                    color = accent
                )
                DiscordLinkState.NotConfigured -> Text(
                    "Discord is not ready to link on this build. You can try later from the Social hub.",
                    style = OverclockedTypography.bodyMedium,
                    color = OverclockedColors.TextMuted
                )
                is DiscordLinkState.Error -> {
                    Text(state.message, style = OverclockedTypography.bodyMedium, color = OverclockedColors.TextMuted)
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { DiscordSocial.beginLink(context) },
                        colors = ButtonDefaults.buttonColors(containerColor = accent)
                    ) {
                        Text("Link Discord", color = accent.readableOn(), style = OverclockedTypography.labelLarge)
                    }
                }
                DiscordLinkState.NotLinked -> Button(
                    onClick = { DiscordSocial.beginLink(context) },
                    colors = ButtonDefaults.buttonColors(containerColor = accent)
                ) {
                    Text("Link Discord", color = accent.readableOn(), style = OverclockedTypography.labelLarge)
                }
            }
        }
    }
}

private data class SetupItem(
    val title: String,
    val description: String,
    val granted: Boolean,
    val actionLabel: String,
    val onAction: () -> Unit
)
