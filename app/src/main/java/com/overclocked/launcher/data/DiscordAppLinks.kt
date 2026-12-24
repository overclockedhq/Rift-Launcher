package com.overclocked.launcher.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL

/**
 * Opens the regular Discord Android app to a friend so a normal Discord
 * call can be started there. A Rift lobby call cannot be joined from the
 * Discord app, so this is the path for friends who are not on Rift.
 *
 * DM channel ids are resolved with Discord's own Create DM API when the
 * linked token allows it. If that fails, the friend's profile is opened
 * instead. No token is logged.
 */
object DiscordAppLinks {
    private const val TAG = "DiscordAppLinks"
    private const val DISCORD_PACKAGE = "com.discord"
    private val json = Json { ignoreUnknownKeys = true }

    fun openFriend(context: Context, userId: String) {
        val app = context.applicationContext
        val channelId = runCatching { dmChannelId(app, userId) }.getOrNull()
        val uris = buildList {
            if (!channelId.isNullOrBlank()) {
                add("discord://-/channels/@me/$channelId")
                add("https://discord.com/channels/@me/$channelId")
            }
            add("discord://-/users/$userId")
            add("https://discord.com/users/$userId")
        }
        for (uri in uris) {
            if (open(app, uri)) return
        }
        openDiscordApp(app)
    }

    fun openDiscordApp(context: Context) {
        val launch = context.packageManager.getLaunchIntentForPackage(DISCORD_PACKAGE)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(launch) }
        }
    }

    private fun open(context: Context, uri: String): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            setPackage(DISCORD_PACKAGE)
        }
        val resolved = intent.resolveActivity(context.packageManager) != null
        if (!resolved) {
            intent.setPackage(null)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun dmChannelId(context: Context, userId: String): String? {
        val token = DiscordSocial.accessTokenForAppLinks(context) ?: return null
        var connection: HttpURLConnection? = null
        return try {
            connection = URL("https://discord.com/api/users/@me/channels").openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            connection.outputStream.use { out ->
                out.write("""{"recipient_id":"$userId"}""".toByteArray())
            }
            if (connection.responseCode !in 200..299) {
                Log.w(TAG, "Discord DM lookup ${connection.responseCode}")
                return null
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            json.parseToJsonElement(body).jsonObject["id"]?.jsonPrimitive?.content
        } catch (t: Throwable) {
            Log.w(TAG, "Discord DM lookup failed: ${t.message}")
            null
        } finally {
            connection?.disconnect()
        }
    }
}
