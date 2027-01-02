package com.overclocked.launcher.ui.components

import android.os.Build
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import android.view.LayoutInflater
import com.overclocked.launcher.R
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.overclocked.launcher.data.PreviewVideoCache

/**
 * 0.5.0: the Cover Flow detail panel's video preview: the
 * ScreenScraper video snap, muted, autoplaying and looping, on
 * Media3 ExoPlayer. The first play streams it while a copy is saved
 * into Rift Launcher/ScreenScraperDB; later plays read that copy.
 * A video that fails to play just disappears (no error UI). Paused
 * while the launcher is in the background, released on leave.
 */
@OptIn(UnstableApi::class)
@Composable
fun GamePreviewVideo(
    url: String,
    gameId: String,
    modifier: Modifier = Modifier,
    onProgress: ((Float) -> Unit)? = null,
) {
    val context = LocalContext.current
    // No player in previews / Robolectric render tests.
    if (LocalInspectionMode.current || Build.FINGERPRINT == "robolectric") return
    var failed by remember(url) { mutableStateOf(false) }
    if (failed) return
    val source by produceState<String?>(null, url) {
        value = PreviewVideoCache.resolve(context.applicationContext, url, gameId)
    }
    val src = source ?: return
    val player = remember(src) {
        ExoPlayer.Builder(context).build().apply {
            volume = 0f
            repeatMode = Player.REPEAT_MODE_ONE
            setMediaItem(MediaItem.fromUri(PreviewVideoCache.playUri(src)))
            playWhenReady = true
            prepare()
        }
    }
    LaunchedEffect(player, onProgress) {
        if (onProgress == null) return@LaunchedEffect
        while (true) {
            val duration = player.duration
            if (duration > 0L) onProgress((player.currentPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f))
            delay(200)
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(player, lifecycle) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) { failed = true }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> player.pause()
                Lifecycle.Event.ON_START -> player.play()
                else -> {}
            }
        }
        player.addListener(listener)
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.release()
        }
    }
    Box(modifier) {
        AndroidView(
            factory = { ctx ->
                // TextureView stays inside the Compose layer. The default
                // SurfaceView punches a hole and draws at the window origin,
                // which is the bottom-left trailer strip on game details.
                (LayoutInflater.from(ctx).inflate(R.layout.game_preview_player, null) as PlayerView).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                    // Fix round (Chris's Odin test, Dec 19, 2026):
                    // the preview is decoration, never an input
                    // target. A focusable PlayerView steals D-pad
                    // keys from the detail panel — About scrolling
                    // died whenever a video was present — so the
                    // view and its children stay out of focus.
                    isFocusable = false
                    isFocusableInTouchMode = false
                    descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    this.player = player
                }
            },
            update = { it.player = player },
            modifier = Modifier.matchParentSize().focusProperties { canFocus = false }
        )
    }
}
