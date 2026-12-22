package io.github.thomaswening.abendkasse.preview

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.thomaswening.abendkasse.R

/** Space around the page and around the button. */
private val SCREEN_PADDING = 16.dp

/** The page is shown whole at first and can be zoomed in up to this factor. */
private const val MAX_ZOOM = 4f
private const val MIN_ZOOM = 1f

/**
 * The invoice [number] as its PDF will look, [page], before it is saved
 * ([REQ-047](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-047)).
 * The page can be zoomed with two fingers. "Speichern" calls [onSave], which opens the save dialog; back calls
 * [onBack], which returns to the form with every entry kept.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PreviewScreen(
    page: ImageBitmap,
    number: String,
    onSave: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    BackHandler(onBack = onBack)
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.preview_title, number)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.preview_back),
                        )
                    }
                },
            )
        },
        bottomBar = {
            Button(
                onClick = onSave,
                modifier = Modifier
                    .navigationBarsPadding()
                    .fillMaxWidth()
                    .padding(SCREEN_PADDING),
            ) {
                Text(stringResource(R.string.preview_save))
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { contentPadding ->
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            ZoomablePage(page, number)
        }
    }
}

/** The page, fitted to the screen, zoomed and moved with two fingers. */
@Composable
private fun ZoomablePage(page: ImageBitmap, number: String) {
    var zoom by remember { mutableFloatStateOf(MIN_ZOOM) }
    var shift by remember { mutableStateOf(Offset.Zero) }
    val gestures = rememberTransformableState { zoomChange, panChange, _ ->
        zoom = (zoom * zoomChange).coerceIn(MIN_ZOOM, MAX_ZOOM)
        // Back at the whole page, it sits in the middle again.
        shift = if (zoom == MIN_ZOOM) Offset.Zero else shift + panChange
    }
    Image(
        bitmap = page,
        contentDescription = stringResource(R.string.preview_page, number),
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .fillMaxSize()
            .padding(SCREEN_PADDING)
            .transformable(gestures)
            .graphicsLayer {
                scaleX = zoom
                scaleY = zoom
                translationX = shift.x
                translationY = shift.y
            },
    )
}
