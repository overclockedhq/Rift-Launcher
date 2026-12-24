package com.overclocked.launcher.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log

/**
 * Opens the Discord app to a friend so a normal Discord voice call
 * can be started there. The Social SDK cannot place a Discord DM
 * call, and Rift lobby voice only works for people using Rift.
 *
 * This never sends a DM. Discord's Android client builds its own
 * "open this person's DM" intent as
 * discord://app/channels/@me/user/<userId>. Official App Links use
 * https://discord.com/users/<userId>. If Discord is missing, the
 * same https profile URL opens in the browser.
 */
object DiscordAppLinks {
    private const val TAG = "DiscordAppLinks"
    const val PACKAGE = "com.discord"

    private val snowflake = Regex("^[0-9]{5,22}$")

    fun isInstalled(context: Context): Boolean =
        context.packageManager.getLaunchIntentForPackage(PACKAGE) != null

    /**
     * Opens Discord to [friend] so the user can start a Discord call.
     * Returns true when some destination actually launched.
     */
    fun openFriendForCall(context: Context, friend: DiscordFriend): Boolean {
        val userId = friend.userId.trim()
        val app = context.applicationContext
        if (isInstalled(app)) {
            if (snowflake.matches(userId)) {
                for (uri in discordFriendUris(userId)) {
                    if (startView(app, uri, PACKAGE)) return true
                }
            }
            val launch = app.packageManager.getLaunchIntentForPackage(PACKAGE)
            if (launch != null && start(app, launch)) return true
        }
        val web = if (snowflake.matches(userId)) {
            "https://discord.com/users/$userId"
        } else {
            "https://discord.com/channels/@me"
        }
        return startView(app, web, packageName = null)
    }

    /** Overlay Call in Discord: same destination as [openFriendForCall]. */
    fun openFriend(context: Context, userId: String) {
        val friend = DiscordSocial.friendById(userId) ?: DiscordFriend(
            userId = userId,
            username = "",
            avatarUrl = null,
            status = DiscordStatus.UNKNOWN,
            activityName = null,
            activityDetails = null,
        )
        openFriendForCall(context, friend)
    }

    private fun discordFriendUris(userId: String): List<String> = listOf(
        // Discord Android RouteBuilders.selectDirectMessage: opens or
        // creates the DM with this user, which is where Call lives.
        "discord://app/channels/@me/user/$userId",
        "discord://-/channels/@me/user/$userId",
        // Official profile App Link. Discord's profile has Message
        // and Call, so this still gets the user to that friend.
        "https://discord.com/users/$userId",
        "discord://app/users/$userId",
        "discord://-/users/$userId",
    )

    private fun startView(context: Context, uri: String, packageName: String?): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).apply {
            if (packageName != null) setPackage(packageName)
        }
        return start(context, intent)
    }

    private fun start(context: Context, intent: Intent): Boolean {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.onFailure {
            Log.w(TAG, "Could not open ${intent.data ?: intent.`package`}: ${it.message}")
        }.getOrDefault(false)
    }
}
