package io.github.thomaswening.abendkasse.shell

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.database.DraftContent
import io.github.thomaswening.abendkasse.database.DraftRow
import io.github.thomaswening.abendkasse.database.Drafts
import io.github.thomaswening.abendkasse.form.OpenDraft
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The texts that follow leaving or deleting a draft. [deletedNamed] takes the venue or the event of the deleted one,
 * [deleted] is for a draft with neither.
 */
internal data class DraftTexts(val kept: String, val deleted: String, val deletedNamed: String, val undo: String) {
    /** The message after deleting [draft], so that two deleted one after the other can be told apart. */
    fun deletedMessage(draft: DraftContent): String {
        val name = draft.venueName.ifBlank { draft.eventName }
        return if (name.isBlank()) deleted else deletedNamed.format(name)
    }
}

/** The [DraftActions] on [drafts], with their messages in [snackbarHostState]. [scope] must outlive the screens. */
@Composable
internal fun rememberDraftActions(drafts: Drafts, snackbarHostState: SnackbarHostState, scope: CoroutineScope): DraftActions {
    val texts = DraftTexts(
        kept = stringResource(R.string.draft_kept),
        deleted = stringResource(R.string.draft_deleted),
        deletedNamed = stringResource(R.string.draft_deleted_named),
        undo = stringResource(R.string.draft_undo),
    )
    return remember(drafts, snackbarHostState, scope, texts) { DraftActions(drafts, snackbarHostState, scope, texts) }
}

/**
 * What the start screen and the form do with a draft beyond filling it in: leaving it with "Als Entwurf gespeichert"
 * ([REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051)) and
 * deleting it with "Rückgängig" ([REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052)).
 */
internal class DraftActions(
    private val drafts: Drafts,
    private val snackbarHostState: SnackbarHostState,
    private val scope: CoroutineScope,
    private val texts: DraftTexts,
) {
    private val undoOffers = mutableListOf<Job>()

    /** Says that [draft] is kept, once its last entry is stored; a form without any entry is left without a message. */
    fun leave(draft: OpenDraft) {
        scope.launch {
            if (draft.storedId() != null) snackbarHostState.showSnackbar(texts.kept)
        }
    }

    /** Deletes the draft [id] from its row on the start screen. */
    fun delete(id: Long) = offeringUndo { drafts.delete(id) }

    /** Deletes the [draft] open in the form. */
    fun delete(draft: OpenDraft) = offeringUndo { draft.delete() }

    /** Takes back every offer to undo, because the data the drafts belong to is about to be replaced. */
    fun withdrawUndo() {
        undoOffers.forEach { offer -> offer.cancel() }
        undoOffers.clear()
    }

    private fun offeringUndo(delete: suspend () -> DraftRow?) {
        undoOffers.removeAll { offer -> offer.isCompleted }
        undoOffers += scope.launch {
            val deleted = delete() ?: return@launch
            val result = snackbarHostState.showSnackbar(
                message = texts.deletedMessage(deleted.content),
                actionLabel = texts.undo,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) drafts.restore(deleted)
        }
    }
}
