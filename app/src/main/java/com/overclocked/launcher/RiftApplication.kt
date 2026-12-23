package com.overclocked.launcher

import android.app.Application
import com.overclocked.launcher.controlcenter.OverlayRuntime

class RiftApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        OverlayRuntime.install(LauncherOverlayHost(this))
    }
}
