package io.github.thomaswening.abendkasse.shell

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import io.github.thomaswening.abendkasse.components.showClosable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Deletes at once and offers to take it back, with [undoLabel] in a message in [snackbarHostState]. [scope] must outlive
 * the screens.
 */
internal class UndoOffers(
    private val snackbarHostState: SnackbarHostState,
    private val scope: CoroutineScope,
    private val undoLabel: String,
) {
    private val offers = mutableListOf<Job>()

    /** Runs [delete], says what [message] makes of the result and runs [restore] on a tap. Null means nothing was deleted. */
    fun <Deleted : Any> offer(
        delete: suspend () -> Deleted?,
        message: (Deleted) -> String,
        restore: suspend (Deleted) -> Unit,
    ) {
        offers.removeAll { offer -> offer.isCompleted }
        offers += scope.launch {
            val deleted = delete() ?: return@launch
            val result = snackbarHostState.showClosable(message(deleted), undoLabel, SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) restore(deleted)
        }
    }

    /** Takes back every offer, because the data they belong to is about to be replaced. */
    fun withdraw() {
        offers.forEach { offer -> offer.cancel() }
        offers.clear()
    }
}
