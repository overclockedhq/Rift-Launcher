package com.overclocked.overlay

import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.overclocked.launcher.controlcenter.CcRepository
import com.overclocked.launcher.controlcenter.DiscordCallOverlayService
import com.overclocked.launcher.controlcenter.EdgeHandleService
import com.overclocked.launcher.controlcenter.MetricsOverlayService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

object OverlaySync {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun syncAll(context: Context) {
        val app = context.applicationContext
        scope.launch {
            val host = OverlayAppHost(app)
            if (!host.shouldDrawOverlay(app) || !Settings.canDrawOverlays(app)) {
                EdgeHandleService.sync(app, false)
                app.stopService(Intent(app, MetricsOverlayService::class.java))
                app.stopService(Intent(app, OverlayBottomScreenService::class.java))
                app.stopService(Intent(app, DiscordCallOverlayService::class.java))
                return@launch
            }
            val cfg = CcRepository(app).config.first()
            EdgeHandleService.sync(app, cfg.edgeHandle)
            MetricsOverlayService.syncFromConfig(app)
            DiscordCallOverlayService.sync(app)
            val prefs = OverlayPrefs(app)
            val dual = prefs.dualScreen.first()
            val bottom = prefs.bottomOverlay.first()
            val i = Intent(app, OverlayBottomScreenService::class.java)
            if (dual && bottom) runCatching { app.startForegroundService(i) }
            else app.stopService(i)
        }
    }
}
