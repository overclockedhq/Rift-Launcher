package com.overclocked.launcher.ui.screens.setup

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.overclocked.launcher.data.MetadataCredentials
import com.overclocked.launcher.data.SteamGridDb
import com.overclocked.launcher.ui.components.consumeAllPointers
import com.overclocked.launcher.ui.screens.rememberCcPanelState
import com.overclocked.launcher.ui.theme.LocalAccentColor

internal val SetupStepTitles = listOf(
    "Permissions",
    "Control center",
    "Language",
    "Profile name",
    "ROM folder",
    "Launcher data folder",
    "Scrapers",
    "Accounts",
)

@Composable
fun SetupWizard(
    isFirstRun: Boolean,
    onDone: () -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    onRequestHomeRole: () -> Unit,
    languageCode: String,
    onLanguageSelected: (String) -> Unit,
    userName: String,
    onProfileNameChanged: (String) -> Unit,
    parentRomFolder: String?,
    parentMatchedSystems: Set<String>,
    onPickParentFolder: () -> Unit,
    dataFolderUri: String?,
    onDataFolderPicked: (Uri?) -> Unit,
    steamGridDbKey: String,
    onSteamGridDbKeyChanged: (String) -> Unit,
    onTestApiKey: (String, (SteamGridDb.KeyCheck) -> Unit) -> Unit,
    metadataCreds: MetadataCredentials,
    onMetadataCredsChanged: (MetadataCredentials) -> Unit,
    scrapingArtwork: Boolean,
    scrapeProgress: String?,
    onScrapeAll: () -> Unit,
    overlayGranted: Boolean,
    onOpenOverlaySettings: () -> Unit,
    lockScreenEnabled: Boolean,
    onLockScreenChanged: (Boolean) -> Unit,
    refreshTick: Int,
    initialStep: Int,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccentColor.current
    val reduced = rememberReducedMotion()
    var step by rememberSaveable { mutableStateOf(initialStep.coerceIn(0, SetupStepTitles.lastIndex)) }
    var forward by remember { mutableStateOf(true) }
    var skipSignal by remember { mutableIntStateOf(0) }
    val last = step == SetupStepTitles.lastIndex
    fun go(next: Int) {
        forward = next >= step
        step = next.coerceIn(0, SetupStepTitles.lastIndex)
    }
    BackHandler {
        if (step > 0) go(step - 1) else onDone()
    }
    val dataFolderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        onDataFolderPicked(uri)
    }

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .consumeAllPointers()
            .background(SetupBg)
            .drawBehind {
                // Mockup haze is an ellipse of 1050x850 at the left edge.
                // Use canvas pixels so the parent Odin density cannot enlarge it.
                val radiusX = size.width * (1050f / 1920f)
                val haze = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.17f), Color.Transparent),
                    center = Offset.Zero,
                    radius = radiusX,
                )
                translate(top = size.height * 0.42f) {
                    scale(scaleX = 1f, scaleY = 850f / 1050f, pivot = Offset.Zero) {
                        drawCircle(haze, radius = radiusX, center = Offset.Zero)
                    }
                }
                drawRect(
                    Brush.verticalGradient(
                        colors = listOf(accent.copy(alpha = 0.03f), Color.Transparent),
                        endY = size.height * 0.40f,
                    ),
                )
            }
            .imePadding()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.ButtonX, Key.X -> {
                        if (step == 0) skipSignal++ else if (!last) go(step + 1) else onDone()
                        true
                    }
                    else -> false
                }
            },
    ) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val aspect = widthPx / heightPx
        val stacked = aspect < 1.35f || widthPx < 1100f
        val scale = minOf(widthPx / SetupCanvasW, heightPx / SetupCanvasH).coerceIn(0.42f, 1.35f)
        CompositionLocalProvider(LocalDensity provides Density(density = if (stacked) LocalDensity.current.density else scale, fontScale = 1f)) {
            Column(Modifier.fillMaxSize()) {
                SetupHeader(step, SetupStepTitles, reduced)
                Spacer(Modifier.height(16.dp))
                Box(Modifier.weight(1f).fillMaxSize().clipToBounds()) {
                    AnimatedContent(
                        step,
                        modifier = Modifier.fillMaxSize(),
                        transitionSpec = {
                            val dir = if (forward) 1 else -1
                            (slideInHorizontally(setupTween(300, reduced)) { (140 * dir) } + fadeIn(setupTween(300, reduced))) togetherWith
                                (slideOutHorizontally(setupTween(280, reduced)) { (-120 * dir) } + fadeOut(setupTween(280, reduced)))
                        },
                        label = "wizard-step",
                    ) { current ->
                        when (current) {
                            0 -> SetupPermissionsPage(
                                overlayGranted, lockScreenEnabled, onLockScreenChanged, onOpenOverlaySettings,
                                onRequestHomeRole, onRequestBluetoothPermission, refreshTick, reduced, stacked,
                                onContinue = { go(1) }, skipSignal = skipSignal,
                            )
                            1 -> {
                                val (cfg, perms, actions) = rememberCcPanelState()
                                SetupControlCenterPage(cfg, perms, actions, reduced, stacked)
                            }
                            2 -> SetupLanguagePage(languageCode, onLanguageSelected, reduced, stacked)
                            3 -> SetupProfilePage(userName, onProfileNameChanged, reduced, stacked)
                            4 -> SetupRomPage(parentRomFolder, parentMatchedSystems, onPickParentFolder, reduced, stacked)
                            5 -> SetupDataPage(dataFolderUri, { dataFolderPicker.launch(null) }, reduced, stacked)
                            6 -> SetupScrapersPage(
                                steamGridDbKey, onSteamGridDbKeyChanged, onTestApiKey, metadataCreds, onMetadataCredsChanged,
                                scrapingArtwork, scrapeProgress, onScrapeAll, reduced, stacked,
                            )
                            else -> SetupAccountsPage(reduced, stacked)
                        }
                    }
                }
                Spacer(Modifier.height(32.dp))
                SetupFooter(
                    step = step,
                    last = last,
                    isFirstRun = isFirstRun,
                    showSkipKey = step == 0,
                    onBack = { go(step - 1) },
                    onSkip = { if (last) onDone() else go(step + 1) },
                    onNext = { if (last) onDone() else go(step + 1) },
                )
                Spacer(Modifier.height(if (stacked) 12.dp else 38.dp))
            }
        }
    }
}
