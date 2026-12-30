package com.overclocked.launcher.ui.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shared Social panel sizes. The panel lays out on a 1920 mockup canvas.
 * On the Odin 3 at 100% that canvas is 832 dp wide, so these mockup values
 * are chosen to land near the requested real-dp sizes:
 * body about 15 dp, secondary about 12.5 dp.
 */
internal object SocialType {
    private const val MockupPerDp = 1920f / 832f

    fun mockup(realDp: Float): Float = realDp * MockupPerDp
    fun dp(realDp: Float): Dp = mockup(realDp).dp

    val title = mockup(18f)
    val body = mockup(15f)
    val secondary = mockup(12.5f)
    val name = mockup(16f)
    val avatar = dp(28f)
    val avatarLarge = dp(34f)
    val rowMin = dp(42f)
    val input = dp(26f)
    val icon = dp(16f)
    val switcherHeight = dp(30f)
    val switcherIcon = dp(15f)
    val buttonPadH = dp(10f)
    val buttonPadV = dp(6f)
}
