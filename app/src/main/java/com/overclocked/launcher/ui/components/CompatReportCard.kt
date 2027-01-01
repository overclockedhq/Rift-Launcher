package com.overclocked.launcher.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.overclocked.launcher.data.CompatReports
import kotlinx.coroutines.delay

@Composable
fun CompatReportHost(
    onPickDriverFolder: () -> Unit,
    onPickConfigFolder: (String) -> Unit,
    onOpenNexusSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val prompt by CompatReports.prompt.collectAsState()
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        CompatReports.init(context)
        CompatReports.flush(context)
    }
    Box(modifier.fillMaxSize()) {
        when (val p = prompt) {
            CompatReports.Prompt.Hidden -> Unit
            is CompatReports.Prompt.Status -> {
                CompatRunReportResult(p, onOpenNexusSignIn, Modifier.fillMaxSize())
                if (p.kind != CompatReports.StatusKind.INVALID) {
                    LaunchedEffect(p.message, p.kind, p.notes) {
                        delay(2200)
                        if (CompatReports.prompt.value == p) CompatReports.dismiss()
                    }
                }
            }
            is CompatReports.Prompt.SignIn -> CompatRunReportSignIn(p.game, onOpenNexusSignIn, Modifier.fillMaxSize())
            is CompatReports.Prompt.Ask -> CompatRunReportAsk(
                prepared = p.prepared,
                onPickDriverFolder = onPickDriverFolder,
                onPickConfigFolder = onPickConfigFolder,
                modifier = Modifier.fillMaxSize(),
                restore = p,
            )
        }
    }
}
