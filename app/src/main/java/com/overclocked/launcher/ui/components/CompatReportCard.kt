package com.overclocked.launcher.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import com.overclocked.launcher.data.CompatReports
import com.overclocked.launcher.ui.theme.LocalReduceEffects
import android.provider.Settings
import android.view.View
import kotlinx.coroutines.delay

@Composable
fun CompatReportHost(
    onPickDriverFolder: () -> Unit,
    onPickConfigFolder: (String) -> Unit,
    onOpenNexusSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    returnFocus: FocusRequester? = null,
) {
    val prompt by CompatReports.prompt.collectAsState()
    val context = LocalContext.current
    val view = LocalView.current
    val reduced = rememberReportHostReducedMotion()
    var retained by remember { mutableStateOf<CompatReports.Prompt>(CompatReports.Prompt.Hidden) }
    var lastAsk by remember { mutableStateOf<CompatReports.Prompt.Ask?>(null) }
    var closing by remember { mutableStateOf(false) }
    var previousView by remember { mutableStateOf<View?>(null) }
    var previousRequester by remember { mutableStateOf<FocusRequester?>(null) }
    LaunchedEffect(Unit) {
        CompatReports.init(context)
        CompatReports.flush(context)
    }
    LaunchedEffect(prompt) {
        val current = prompt
        if (current is CompatReports.Prompt.Ask) lastAsk = current
        if (current is CompatReports.Prompt.SignIn) lastAsk = null
        if (current !is CompatReports.Prompt.Hidden) {
            if (retained is CompatReports.Prompt.Hidden) {
                previousView = view.findFocus()
                previousRequester = returnFocus
            }
            retained = current
            closing = false
        } else if (retained !is CompatReports.Prompt.Hidden) {
            closing = true
            delay(if (reduced) 100 else 280)
            if (CompatReports.prompt.value is CompatReports.Prompt.Hidden) {
                retained = CompatReports.Prompt.Hidden
                lastAsk = null
                closing = false
            }
        }
    }
    DisposableEffect(retained !is CompatReports.Prompt.Hidden) {
        if (retained is CompatReports.Prompt.Hidden) {
            onDispose { }
        } else {
            if (previousView == null) previousView = view.findFocus()
            if (previousRequester == null) previousRequester = returnFocus
            onDispose {
                val restoreView = previousView
                val restoreRequester = previousRequester ?: returnFocus
                restoreView?.post { runCatching { restoreView.requestFocus() } }
                restoreRequester?.let { requester ->
                    restoreView?.post { runCatching { requester.requestFocus() } }
                        ?: runCatching { requester.requestFocus() }
                }
                previousView = null
                previousRequester = null
            }
        }
    }
    Box(modifier.fillMaxSize()) {
        val status = retained as? CompatReports.Prompt.Status
        val askForStatus = status?.let { lastAsk }
        if (retained is CompatReports.Prompt.Ask || askForStatus != null) {
            val ask = (retained as? CompatReports.Prompt.Ask) ?: askForStatus!!
            CompatRunReportAsk(
                prepared = ask.prepared,
                onPickDriverFolder = onPickDriverFolder,
                onPickConfigFolder = onPickConfigFolder,
                modifier = Modifier.fillMaxSize(),
                restore = ask,
                closing = closing,
                result = status,
                onOpenNexusSignIn = onOpenNexusSignIn,
            )
            if (status != null && !closing && status.kind != CompatReports.StatusKind.INVALID) {
                LaunchedEffect(status.message, status.kind, status.notes) {
                    delay(2200)
                    if (CompatReports.prompt.value == status) CompatReports.dismiss()
                }
            }
        } else when (val p = retained) {
            CompatReports.Prompt.Hidden -> Unit
            is CompatReports.Prompt.Status -> {
                CompatRunReportResult(
                    status = p,
                    onOpenNexusSignIn = onOpenNexusSignIn,
                    modifier = Modifier.fillMaxSize(),
                    closing = closing,
                    fromAsk = false,
                )
                if (!closing && p.kind != CompatReports.StatusKind.INVALID) {
                    LaunchedEffect(p.message, p.kind, p.notes) {
                        delay(2200)
                        if (CompatReports.prompt.value == p) CompatReports.dismiss()
                    }
                }
            }
            is CompatReports.Prompt.SignIn -> CompatRunReportSignIn(
                game = p.game,
                onOpenNexusSignIn = onOpenNexusSignIn,
                modifier = Modifier.fillMaxSize(),
                closing = closing,
            )
            is CompatReports.Prompt.Ask -> Unit
        }
    }
}

@Composable
private fun rememberReportHostReducedMotion(): Boolean {
    val context = LocalContext.current
    val inspect = LocalInspectionMode.current
    val reduce = LocalReduceEffects.current
    return remember(inspect, reduce) {
        if (inspect || reduce) true
        else {
            val animator = runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }.getOrDefault(1f)
            val transition = runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1f) }.getOrDefault(1f)
            animator == 0f || transition == 0f
        }
    }
}
