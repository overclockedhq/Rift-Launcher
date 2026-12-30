package com.overclocked.launcher.ui.screens.setup

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import com.overclocked.launcher.ui.theme.LocalReduceEffects

internal val SetupBg = Color(0xFF121116)
internal val SetupCard = Color(0xFF1C1B21)
internal val SetupElevated = Color(0xFF24232B)
internal val SetupText = Color(0xFFF2F0F5)
internal val SetupSecondary = Color(0xFFC9C6D2)
internal val SetupMuted = Color(0xFF9A98A6)
internal val SetupSuccess = Color(0xFF57C785)
internal val SetupWarning = Color(0xFFE8C15A)
internal val SetupLine = Color.White.copy(alpha = 0.09f)
internal val SetupSegIdle = Color(0xFF3A3843)
internal val SetupEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

internal const val SetupCanvasW = 1920f
internal const val SetupCanvasH = 1080f

internal fun <T> setupTween(ms: Int, reduced: Boolean) =
    tween<T>(durationMillis = if (reduced) 0 else ms, easing = SetupEase)

@Composable
internal fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    val inspect = LocalInspectionMode.current
    val reduceEffects = LocalReduceEffects.current
    return remember(inspect, reduceEffects) {
        if (inspect || reduceEffects) true
        else {
            val animator = runCatching {
                Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
            }.getOrDefault(1f)
            val transition = runCatching {
                Settings.Global.getFloat(context.contentResolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1f)
            }.getOrDefault(1f)
            animator == 0f || transition == 0f
        }
    }
}
