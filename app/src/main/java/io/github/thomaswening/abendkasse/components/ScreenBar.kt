package io.github.thomaswening.abendkasse.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.thomaswening.abendkasse.R

/** Android's usual top bar: the back arrow, the [title] and the [actions] at the right edge. */
@Composable
internal fun ScreenBar(@StringRes title: Int, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) =
    ScreenBar(stringResource(title), onBack, actions)

/** The same bar for a [title] that names one thing, such as an invoice by its number. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScreenBar(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.screen_back),
                )
            }
        },
        actions = actions,
    )
}

/** Asks before leaving a screen with changes that were not saved. [text] says which ones. */
@Composable
internal fun DiscardDialog(@StringRes text: Int, onDiscard: () -> Unit, onKeep: () -> Unit) {
    AlertDialog(
        onDismissRequest = onKeep,
        title = { Text(stringResource(R.string.discard_title)) },
        text = { Text(stringResource(text)) },
        confirmButton = { TextButton(onClick = onDiscard) { Text(stringResource(R.string.discard_confirm)) } },
        dismissButton = { TextButton(onClick = onKeep) { Text(stringResource(R.string.discard_cancel)) } },
    )
}
