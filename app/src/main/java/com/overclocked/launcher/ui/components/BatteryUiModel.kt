package com.overclocked.launcher.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.overclocked.launcher.controlcenter.LiveStats
import com.overclocked.launcher.data.BatterySample
import com.overclocked.launcher.data.FinishedPlaySession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * One battery UI model shared by the widget detail panel and the
 * full Battery view. Drain rate, time left, and the chart
 * projection all come from [batteryDrainRatePerHour].
 */
data class BatteryUiModel(
    val level: Int,
    val charging: Boolean,
    val full: Boolean,
    val watts: Float?,
    val drainRate: Double?,
    val chargeRate: Double?,
    val minutesLeft: Int?,
    val minutesToFull: Int?,
    val samples: List<BatterySample>,
    val sessions: List<FinishedPlaySession>,
    val powerSave: Boolean,
    val nowMs: Long,
) {
    val stateLabel: String
        get() = when {
            full -> "Full"
            charging -> "Charging"
            else -> "Discharging"
        }

    val subtitleCharging: String
        get() = if (charging) "Charging" else "Not charging"

    val forecastLabel: String
        get() = if (charging) "To full" else "Time left"

    val forecastValue: String
        get() = when {
            full -> "Full"
            charging && minutesToFull != null -> "≈ ${formatDurationMinutes(minutesToFull)}"
            charging -> "Charging…"
            minutesLeft != null -> "≈ ${formatDurationMinutes(minutesLeft)}"
            else -> "Learning your drain…"
        }

    val forecastKnown: Boolean
        get() = full || (charging && minutesToFull != null) || (!charging && minutesLeft != null)

    val forecastShort: String
        get() = when {
            full -> "Ready to unplug"
            charging && minutesToFull != null -> "Full by ${clockAt(nowMs + minutesToFull * 60_000L)}"
            charging -> "Charging estimate unavailable"
            minutesLeft != null -> "Until about ${clockAt(nowMs + minutesLeft * 60_000L)}"
            else -> "Learning your drain…"
        }

    val forecastDesc: String
        get() = when {
            full -> "Fully charged. Unplug whenever you are ready."
            charging && minutesToFull != null ->
                "Full by ${clockAt(nowMs + minutesToFull * 60_000L)} · based on your charging rate."
            charging ->
                "No charging estimate yet. The estimate appears once Rift has recorded enough charging history."
            minutesLeft != null ->
                "From the recent drain rate · until about ${clockAt(nowMs + minutesLeft * 60_000L)}."
            else ->
                "Not enough drain history yet. The estimate appears once the launcher has recorded a few hours of battery levels."
        }

    val powerText: String
        get() = watts?.let { "%.1fW".format(Locale.US, it) } ?: "—"

    val drainText: String
        get() = if (!charging) drainRate?.let { "%.1f%%/h".format(Locale.US, it) } ?: "—" else "—"

    val chargeText: String
        get() = chargeRate?.let { "%.1f%%/h".format(Locale.US, it) } ?: "—"

    val powerFraction: Float
        get() = watts?.let { (kotlin.math.abs(it) / 25f).coerceIn(0f, 1f) } ?: 0f
}

fun formatDurationMinutes(min: Int): String {
    val safe = min.coerceAtLeast(0)
    val h = safe / 60
    val m = safe % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}

fun clockAt(epochMs: Long): String =
    SimpleDateFormat("h:mm a", Locale.US).format(Date(epochMs))

fun buildBatteryUiModel(
    level: Int,
    charging: Boolean,
    full: Boolean,
    watts: Float?,
    samples: List<BatterySample>,
    sessions: List<FinishedPlaySession>,
    chargeRemainingMs: Long,
    powerSave: Boolean,
    nowMs: Long = System.currentTimeMillis(),
): BatteryUiModel {
    val drainRate = if (!charging) batteryDrainRatePerHour(samples, nowMs) else null
    val chargeRate = batteryChargeRatePerHour(samples, nowMs)
    val minutesLeft = drainRate?.let { (level / it * 60).roundToInt() }
    val minutesToFull = when {
        full -> 0
        chargeRemainingMs > 0 -> (chargeRemainingMs / 60_000L).toInt()
        chargeRate != null && level < 100 -> ((100 - level) / chargeRate * 60).roundToInt()
        else -> null
    }
    return BatteryUiModel(
        level = level.coerceIn(0, 100),
        charging = charging,
        full = full,
        watts = watts,
        drainRate = drainRate,
        chargeRate = chargeRate,
        minutesLeft = minutesLeft,
        minutesToFull = minutesToFull,
        samples = samples.sortedBy { it.epochMs },
        sessions = sessions,
        powerSave = powerSave,
        nowMs = nowMs,
    )
}

fun readBatteryFull(context: Context): Boolean {
    return runCatching {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) == BatteryManager.BATTERY_STATUS_FULL
    }.getOrDefault(false)
}

@Composable
fun rememberBatteryUiModel(
    samples: List<BatterySample>,
    sessions: List<FinishedPlaySession>,
    active: Boolean = true,
): BatteryUiModel {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var level by remember { mutableIntStateOf(batteryPercent(context)) }
    var charging by remember { mutableStateOf(isBatteryCharging(context)) }
    var full by remember { mutableStateOf(readBatteryFull(context)) }
    var watts by remember { mutableStateOf<Float?>(null) }
    var chargeRemainingMs by remember { mutableLongStateOf(-1L) }
    var powerSave by remember {
        mutableStateOf(
            runCatching {
                (context.getSystemService(Context.POWER_SERVICE) as PowerManager).isPowerSaveMode
            }.getOrDefault(false)
        )
    }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    fun refreshNow() {
        level = batteryPercent(context)
        charging = isBatteryCharging(context)
        full = readBatteryFull(context)
        nowMs = System.currentTimeMillis()
        powerSave = runCatching {
            (context.getSystemService(Context.POWER_SERVICE) as PowerManager).isPowerSaveMode
        }.getOrDefault(false)
        chargeRemainingMs = runCatching {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            bm.computeChargeTimeRemaining()
        }.getOrDefault(-1L)
    }

    DisposableEffect(active) {
        if (!active) return@DisposableEffect onDispose { }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) { refreshNow() }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }
        runCatching { context.registerReceiver(receiver, filter) }
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    LaunchedEffect(active, lifecycle) {
        if (!active) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val live = LiveStats(context.applicationContext)
            while (true) {
                refreshNow()
                watts = withContext(Dispatchers.IO) {
                    runCatching { live.sample().batteryWatts }.getOrNull()
                }
                delay(10_000)
            }
        }
    }

    return remember(level, charging, full, watts, samples, sessions, chargeRemainingMs, powerSave, nowMs) {
        buildBatteryUiModel(
            level = level,
            charging = charging,
            full = full,
            watts = watts,
            samples = samples,
            sessions = sessions,
            chargeRemainingMs = chargeRemainingMs,
            powerSave = powerSave,
            nowMs = nowMs,
        )
    }
}
