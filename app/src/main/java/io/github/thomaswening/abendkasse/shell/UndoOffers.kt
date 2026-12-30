package io.github.thomaswening.abendkasse.shell

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import io.github.thomaswening.abendkasse.components.showClosable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.job
import kotlinx.coroutines.launch

/**
 * Deletes at once and offers to take it back, with [undoLabel] in a message in [snackbarHostState]. Deletions of the same kind
 * share one message and one undo while it is shown. [scope] must outlive the screens.
 */
internal class UndoOffers(
    private val snackbarHostState: SnackbarHostState,
    private val scope: CoroutineScope,
    private val undoLabel: String,
) {
    /** What the message on screen can bring back. [severalMessage] tells the kinds of deletions apart. */
    private class ShownOffer(val severalMessage: String, val restores: List<suspend () -> Unit>, val message: Job)

    private val jobs = mutableListOf<Job>()
    private var shownOffer: ShownOffer? = null

    /**
     * Runs [delete], says what [message] makes of the result and runs [restore] on a tap. Null means nothing was deleted. If a
     * message with the same [severalMessage] is still shown, one with the number of deletions replaces it and brings all back.
     */
    fun <Deleted : Any> offer(
        delete: suspend () -> Deleted?,
        message: (Deleted) -> String,
        severalMessage: String,
        restore: suspend (Deleted) -> Unit,
    ) {
        jobs.removeAll { job -> job.isCompleted }
        jobs += scope.launch {
            val deleted = delete() ?: return@launch
            val earlier = shownOffer?.takeIf { offer -> offer.severalMessage == severalMessage }?.restores.orEmpty()
            val restores = earlier + suspend { restore(deleted) }
            // Cancelled instead of closed: a message still waiting for its turn would otherwise show up later.
            shownOffer?.message?.cancel()
            val offer = ShownOffer(severalMessage, restores, coroutineContext.job)
            shownOffer = offer
            val text = if (restores.size == 1) message(deleted) else severalMessage.format(restores.size)
            val result = snackbarHostState.showClosable(text, undoLabel, SnackbarDuration.Long)
            if (shownOffer === offer) shownOffer = null
            if (result == SnackbarResult.ActionPerformed) restores.asReversed().forEach { restoreOne -> restoreOne() }
        }
    }

    /** Takes back every offer, because the data they belong to is about to be replaced. */
    fun withdraw() {
        jobs.forEach { job -> job.cancel() }
        jobs.clear()
        shownOffer = null
    }
}
