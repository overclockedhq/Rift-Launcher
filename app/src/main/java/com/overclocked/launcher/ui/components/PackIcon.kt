package com.overclocked.launcher.ui.components

import android.graphics.drawable.AnimatedImageDrawable
import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.overclocked.launcher.data.GameSystem
import com.overclocked.launcher.data.RiftCustomizationStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/** Pack icon for a system, or null so the caller can keep Rift's current icon. */
@Composable
fun rememberPackIconFile(system: GameSystem): java.io.File? {
    val context = LocalContext.current
    val state by RiftCustomizationStore.state.collectAsState()
    return remember(system, state.iconPackId, state.revision) {
        RiftCustomizationStore.iconFile(context, system)
    }
}

@Composable
fun PackIconImage(system: GameSystem, modifier: Modifier = Modifier, fallback: @Composable () -> Unit) {
    val file = rememberPackIconFile(system)
    if (file == null) {
        fallback()
        return
    }
    val ext = file.extension.lowercase(Locale.US)
    if (ext == "gif") {
        val context = LocalContext.current
        var drawable by remember(file.path) { mutableStateOf<android.graphics.drawable.Drawable?>(null) }
        LaunchedEffect(file.path) {
            drawable = withContext(Dispatchers.IO) {
                decodeGifDrawable(context, file.absolutePath, 256)
            }
        }
        val shown = drawable
        if (shown == null) {
            fallback()
        } else {
            AndroidView(
                factory = { ctx ->
                    ImageView(ctx).apply {
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        setImageDrawable(shown)
                        (shown as? AnimatedImageDrawable)?.start()
                    }
                },
                update = { view ->
                    view.setImageDrawable(shown)
                    (shown as? AnimatedImageDrawable)?.start()
                },
                modifier = modifier,
            )
        }
        return
    }
    val bitmap = remember(file.path) { RiftCustomizationStore.decodeIconBitmap(file) }
    if (bitmap == null) fallback()
    else Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = system.label,
        modifier = modifier,
        contentScale = ContentScale.Fit,
    )
}
