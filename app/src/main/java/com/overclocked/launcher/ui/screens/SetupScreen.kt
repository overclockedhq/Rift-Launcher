package com.overclocked.launcher.ui.screens

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.overclocked.launcher.data.AppLanguages
import com.overclocked.launcher.data.MetadataCredentials
import com.overclocked.launcher.data.SteamGridDb
import com.overclocked.launcher.ui.screens.setup.SetupWizard

/**
 * First-run setup flow. A step-by-step onboarding wizard. Steps, in order:
 *
 * 1. Permissions, including lock screen, fingerprint, and driver folder.
 * 2. Control center.
 * 3. Language.
 * 4. Profile name.
 * 5. ROM folder.
 * 6. Launcher data folder.
 * 7. Scrapers.
 * 8. Accounts: optional Nexus, Steam, and Discord linking.
 *
 * Every step is skippable, nothing blocks the launcher, and the whole
 * wizard re-runs from Settings. Status is live: returning from a system
 * page refreshes grants on resume. The wizard step survives activity
 * recreation so it resumes where the user left off.
 */
@Composable
fun SetupScreen(
    isFirstRun: Boolean,
    onDone: () -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    onRequestHomeRole: () -> Unit,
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
    metadataCreds: MetadataCredentials = MetadataCredentials(),
    onMetadataCredsChanged: (MetadataCredentials) -> Unit = {},
    scrapingArtwork: Boolean = false,
    scrapeProgress: String? = null,
    onScrapeAll: () -> Unit = {},
    overlayGranted: Boolean = false,
    onOpenOverlaySettings: () -> Unit = {},
    lockScreenEnabled: Boolean = false,
    onLockScreenChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    /** Preview only: the step to open on. */
    initialStep: Int = 0
) {
    val lifecycleOwner = LocalLifecycleOwner.current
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

    SetupWizard(
        isFirstRun = isFirstRun,
        onDone = onDone,
        onRequestBluetoothPermission = onRequestBluetoothPermission,
        onRequestHomeRole = onRequestHomeRole,
        languageCode = languageCode,
        onLanguageSelected = onLanguageSelected,
        userName = userName,
        onProfileNameChanged = onProfileNameChanged,
        parentRomFolder = parentRomFolder,
        parentMatchedSystems = parentMatchedSystems,
        onPickParentFolder = onPickParentFolder,
        dataFolderUri = dataFolderUri,
        onDataFolderPicked = onDataFolderPicked,
        steamGridDbKey = steamGridDbKey,
        onSteamGridDbKeyChanged = onSteamGridDbKeyChanged,
        onTestApiKey = onTestApiKey,
        metadataCreds = metadataCreds,
        onMetadataCredsChanged = onMetadataCredsChanged,
        scrapingArtwork = scrapingArtwork,
        scrapeProgress = scrapeProgress,
        onScrapeAll = onScrapeAll,
        overlayGranted = overlayGranted,
        onOpenOverlaySettings = onOpenOverlaySettings,
        lockScreenEnabled = lockScreenEnabled,
        onLockScreenChanged = onLockScreenChanged,
        refreshTick = refreshTick,
        initialStep = initialStep,
        modifier = modifier,
    )
}
