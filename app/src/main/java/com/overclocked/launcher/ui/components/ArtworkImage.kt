package com.overclocked.launcher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import com.overclocked.launcher.data.ArtworkFit
import com.overclocked.launcher.data.ArtworkFitMode

/**
 * An artwork image that honors the user's per-tile fit (v0.1.8, item
 * 12b): Fill crops the picture to cover the tile, Fit shows the whole
 * picture letterboxed, and zoom scales it bigger. The tile's own clip
 * keeps the picture inside its rounded corners.
 */
@Composable
fun ArtworkImage(
    bitmap: ImageBitmap,
    fit: ArtworkFit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    Image(
        bitmap = bitmap,
        contentDescription = contentDescription,
        contentScale = if (fit.mode == ArtworkFitMode.FIT) ContentScale.Fit else ContentScale.Crop,
        modifier = modifier.graphicsLayer {
            if (fit.zoom != 1f) {
                scaleX = fit.zoom
                scaleY = fit.zoom
            }
        }
    )
}
