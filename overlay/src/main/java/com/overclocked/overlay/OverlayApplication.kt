package com.overclocked.overlay

import android.app.Application
import com.overclocked.launcher.controlcenter.OverlayRuntime

class OverlayApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        OverlayRuntime.install(OverlayAppHost(this))
        OverlaySync.syncAll(this)
    }
}
