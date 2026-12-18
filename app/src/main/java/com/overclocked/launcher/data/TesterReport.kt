package com.overclocked.launcher.data

import android.content.Context
import android.graphics.Point
import android.hardware.display.DisplayManager
import android.view.Display
import kotlin.math.roundToInt

/**
 * One-tap Thor tester report (Chris approved Dec 16; mockup is
 * the spec — Settings → About → Thor tester report). Assembles
 * the facts a dual-screen bug report needs — Rift build, device,
 * Android version, displays detected with size/refresh,
 * dual-screen mode, Control Center placement, Radio state,
 * Resume state, downloads state, UI scale — and ends in three
 * blanks the tester fills in Discord: what I did / what happened
 * / what I expected.
 *
 * Privacy by design: no game titles, no ROM/file paths, no
 * usernames or accounts, no identifiers beyond device model.
 * Resume contributes a running/not-running verdict only, never
 * a title. Clipboard/share only; no backend, no permissions.
 * Works on single-screen (reports "Displays: 1 detected"), so
 * Odin users can use it for any bug report too.
 */
object TesterReport {

    /**
     * The exact text that lands on the clipboard. [uiScale] and
     * [focusOutlineLabel] come from Settings state (the About
     * card's call site owns them); [loFiPercent] from Radio's
     * Lo-fi flow; [resumeLine] from the repository's liveness
     * verdict for the tracked session.
     */
    fun build(
        context: Context,
        uiScale: Float,
        focusOutlineLabel: String,
        loFiPercent: Int,
        resumeLine: String,
    ): String {
        val info = DeviceInfo.snapshot(context)
        val displays = displayLines(context)
        return buildString {
            appendLine("Rift tester report")
            appendLine("Rift: ${info.launcherVersion} (build ${info.launcherCode})")
            appendLine("Device: ${info.deviceName} · Android ${info.androidRelease}")
            appendLine("Displays: ${displays.size} detected")
            displays.forEach { appendLine("  $it") }
            appendLine("Dual-screen mode: ${dualModeLine()}")
            appendLine("Control Center: ${controlCenterLine()}")
            appendLine("Radio: ${radioLine(loFiPercent)}")
            appendLine("Resume: $resumeLine")
            appendLine("Downloads: ${downloadsLine()}")
            appendLine("UI scale: ${(uiScale * 100).roundToInt()}% · Focus outline: $focusOutlineLabel")
            appendLine()
            appendLine("What I did:")
            appendLine("What happened:")
            appendLine("What I expected:")
            append("Screenshot/video attached: yes / no")
        }
    }

    /** One line per display: "Top: 1920×1080 · 120 Hz". */
    private fun displayLines(context: Context): List<String> = runCatching {
        val dm = context.getSystemService(DisplayManager::class.java) ?: return@runCatching emptyList()
        dm.displays.map { display ->
            val size = Point()
            @Suppress("DEPRECATION")
            display.getRealSize(size)
            val hz = display.refreshRate.roundToInt()
            val name = if (display.displayId == Display.DEFAULT_DISPLAY) "Top" else "Bottom"
            "$name: ${size.x}×${size.y} · $hz Hz"
        }
    }.getOrDefault(emptyList())

    private fun dualModeLine(): String {
        if (!DualScreenPrefs.DUAL_SCREEN_SHIPPED) return "off (ships in 0.6.0)"
        if (!DualScreenPrefs.enabled.value) return "off"
        val bottom = DualScreenPrefs.bottomMode.value.label
        val swapped = if (DualScreenPrefs.swapped.value) " · swapped" else ""
        val bar = if (DualScreenPrefs.statusBarOnBottom.value) " · status bar on bottom" else ""
        return "on · bottom screen: $bottom$swapped$bar"
    }

    private fun controlCenterLine(): String =
        if (DualScreenBus.active.value && DualScreenPrefs.bottomMode.value == DualBottomMode.CONTROL) {
            "bottom screen"
        } else {
            "main screen (overlay)"
        }

    private fun radioLine(loFiPercent: Int): String = when (val state = RiftRadio.state.value) {
        RiftRadio.State.Off -> "off"
        is RiftRadio.State.Downloading -> "downloading pack (${state.percent}%)"
        is RiftRadio.State.Failed -> "pack download failed"
        is RiftRadio.State.Ready -> {
            val play = if (state.playing) "playing" else "paused"
            val pack = if (state.downloadedIds.isNotEmpty()) " · Pack 1" else ""
            "$play$pack · Lo-fi $loFiPercent%"
        }
    }

    private fun downloadsLine(): String {
        val tasks = DownloadManager.tasks.value.values
        val active = tasks.count { it.isActive }
        val ready = tasks.count { it.status == DownloadManager.Status.DONE }
        return when {
            active > 0 && ready > 0 -> "$active downloading · $ready ready to install"
            active > 0 -> "$active downloading"
            ready > 0 -> "$ready ready to install"
            else -> "idle"
        }
    }
}
