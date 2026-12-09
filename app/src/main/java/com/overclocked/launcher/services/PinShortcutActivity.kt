package com.overclocked.launcher.services

import android.app.Activity
import android.content.pm.LauncherApps
import android.os.Bundle
import android.widget.Toast
import com.overclocked.launcher.data.isPcFrontEnd

/**
 * v0.3.4: accepts "Add to home screen" shortcut requests (as the default home
 * app, Android sends them here). Shortcuts from PC front-ends (GameNative,
 * GameHub, Winlator, DroidDeck) show up as games in the Steam / PC folder.
 * Other apps' shortcuts are accepted too (so their "Add to home" works) but
 * are not shown in the library.
 */
class PinShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val la = getSystemService(LauncherApps::class.java)
        val request = runCatching { la.getPinItemRequest(intent) }.getOrNull()
        if (request != null && request.isValid && request.requestType == LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT) {
            val info = request.shortcutInfo
            val ok = runCatching { request.accept() }.getOrDefault(false)
            if (ok && info != null) {
                val name = info.shortLabel ?: info.id
                val where = if (isPcFrontEnd(info.`package`)) "Steam / PC folder" else "launcher"
                Toast.makeText(this, "Added $name to the $where", Toast.LENGTH_SHORT).show()
            }
        }
        finish()
    }
}
