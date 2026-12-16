package com.overclocked.launcher.ui.theme

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable as foundationCombinedClickable
import androidx.compose.foundation.clickable as foundationClickable
import androidx.compose.foundation.Indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.Role

/**
 * v0.3.3 focus-ring fix. `onFocusChanged` only observes focus targets
 * that come AFTER it in the modifier chain. The old pattern
 * `.clickable { }.focusOutline()` therefore put the observer after the
 * focus target and never saw focus, so the ring was "technically there
 * but invisible" on every tile built that way (home, games, apps,
 * settings rows). These drop-in clickable wrappers put the observer and
 * the ring BEFORE the real clickable, which is the order that works, so
 * every clickable in the launcher draws the ring whatever its call site
 * looks like.
 */
private fun Modifier.focusRingBefore(): Modifier = composed {
    val color = LocalFocusOutlineColor.current
    val style = LocalFocusOutlineStyle.current
    val thicknessDp = LocalFocusOutlineThickness.current
    val ready = LocalFocusOutlineReady.current
    var focused by remember { mutableStateOf(false) }
    this
        .onFocusChanged { focused = it.isFocused }
        .drawWithContent {
            drawContent()
            if (focused && ready) drawFocusOutline(color, style, thicknessDp)
        }
}

fun Modifier.clickable(
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = null,
    onClick: () -> Unit
): Modifier = this.focusRingBefore().foundationClickable(enabled, onClickLabel, role, onClick)

fun Modifier.clickable(
    interactionSource: MutableInteractionSource?,
    indication: Indication?,
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = null,
    onClick: () -> Unit
): Modifier = this.focusRingBefore()
    .foundationClickable(interactionSource, indication, enabled, onClickLabel, role, onClick)

@OptIn(ExperimentalFoundationApi::class)
fun Modifier.combinedClickable(
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = null,
    onLongClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    onDoubleClick: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier = this.focusRingBefore().foundationCombinedClickable(
    enabled, onClickLabel, role, onLongClickLabel, onLongClick, onDoubleClick, onClick
)

@OptIn(ExperimentalFoundationApi::class)
fun Modifier.combinedClickable(
    interactionSource: MutableInteractionSource?,
    indication: Indication?,
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = null,
    onLongClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    onDoubleClick: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier = this.focusRingBefore().foundationCombinedClickable(
    interactionSource, indication, enabled, onClickLabel, role,
    onLongClickLabel, onLongClick, onDoubleClick, onClick
)
