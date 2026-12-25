package io.github.thomaswening.abendkasse.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import io.github.thomaswening.abendkasse.R

/** The page is shown whole at first and can be zoomed in up to this factor. */
private const val MAX_ZOOM = 4f
private const val MIN_ZOOM = 1f

/**
 * The [page] of the invoice [number], fitted into the space it gets. Two fingers zoom it. One finger moves it only while
 * it is zoomed in, so that a screen around it can still scroll.
 */
@Composable
internal fun InvoicePage(page: ImageBitmap, number: String, modifier: Modifier = Modifier) {
    var zoom by remember { mutableFloatStateOf(MIN_ZOOM) }
    var shift by remember { mutableStateOf(Offset.Zero) }
    var space by remember { mutableStateOf(IntSize.Zero) }
    val gestures = rememberTransformableState { zoomChange, panChange, _ ->
        zoom = (zoom * zoomChange).coerceIn(MIN_ZOOM, MAX_ZOOM)
        shift = (shift + panChange).within(space, zoom)
    }
    Image(
        bitmap = page,
        contentDescription = stringResource(R.string.preview_page, number),
        contentScale = ContentScale.Fit,
        modifier = modifier
            .onSizeChanged { size -> space = size }
            .transformable(gestures, canPan = { zoom > MIN_ZOOM })
            .graphicsLayer {
                scaleX = zoom
                scaleY = zoom
                translationX = shift.x
                translationY = shift.y
            },
    )
}

/** This shift, kept so small that a page zoomed by [zoom] never leaves its [space]. The whole page sits in the middle. */
private fun Offset.within(space: IntSize, zoom: Float): Offset {
    val maxX = space.width * (zoom - MIN_ZOOM) / 2
    val maxY = space.height * (zoom - MIN_ZOOM) / 2
    return Offset(x.coerceIn(-maxX, maxX), y.coerceIn(-maxY, maxY))
}
