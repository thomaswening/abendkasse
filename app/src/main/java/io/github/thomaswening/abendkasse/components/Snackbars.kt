package io.github.thomaswening.abendkasse.components

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult

/**
 * Shows [message], with [actionLabel] as its action if there is one. Every message of abendkasse can be closed, because it
 * can lie over a button. Decided by Thomas, 24 December 2026.
 */
internal suspend fun SnackbarHostState.showClosable(
    message: String,
    actionLabel: String? = null,
    duration: SnackbarDuration = SnackbarDuration.Short,
): SnackbarResult = showSnackbar(message, actionLabel, withDismissAction = true, duration = duration)
