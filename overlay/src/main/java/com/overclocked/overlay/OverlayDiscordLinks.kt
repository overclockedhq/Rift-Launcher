package com.overclocked.overlay

import android.content.Context
import android.content.Intent
import android.net.Uri

/** Opens the Discord Android app. The standalone overlay has no Discord friends list. */
object OverlayDiscordLinks {
    fun openFriend(context: Context, userId: String) {
        val uris = listOf(
            "discord://app/channels/@me/user/$userId",
            "discord://-/channels/@me/user/$userId",
            "https://discord.com/users/$userId",
            "discord://app/users/$userId",
            "discord://-/users/$userId",
        )
        for (uri in uris) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                setPackage("com.discord")
            }
            val opened = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (opened) return
        }
        openApp(context)
    }

    fun openApp(context: Context) {
        val launch = context.packageManager.getLaunchIntentForPackage("com.discord") ?: return
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(launch) }
    }
}
