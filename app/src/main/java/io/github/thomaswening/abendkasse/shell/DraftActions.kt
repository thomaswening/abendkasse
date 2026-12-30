package io.github.thomaswening.abendkasse.shell

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import io.github.thomaswening.abendkasse.R
import io.github.thomaswening.abendkasse.components.showClosable
import io.github.thomaswening.abendkasse.database.DraftContent
import io.github.thomaswening.abendkasse.database.DraftRow
import io.github.thomaswening.abendkasse.database.Drafts
import io.github.thomaswening.abendkasse.form.OpenDraft
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The texts that follow leaving or deleting a draft. [deletedNamed] takes the venue or the event of the deleted one,
 * [deleted] is for a draft with neither and [deletedSeveral] takes how many were deleted in a row.
 */
internal data class DraftTexts(val kept: String, val deleted: String, val deletedNamed: String, val deletedSeveral: String) {
    /** The message after deleting [draft], so that two deleted one after the other can be told apart. */
    fun deletedMessage(draft: DraftContent): String {
        val name = draft.venueName.ifBlank { draft.eventName }
        return if (name.isBlank()) deleted else deletedNamed.format(name)
    }
}

/** The [DraftActions] on [drafts], with their messages in [snackbarHostState]. [scope] must outlive the screens. */
@Composable
internal fun rememberDraftActions(
    drafts: Drafts,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope,
    undoOffers: UndoOffers,
): DraftActions {
    val texts = DraftTexts(
        kept = stringResource(R.string.draft_kept),
        deleted = stringResource(R.string.draft_deleted),
        deletedNamed = stringResource(R.string.draft_deleted_named),
        deletedSeveral = stringResource(R.string.draft_deleted_several),
    )
    return remember(drafts, snackbarHostState, scope, undoOffers, texts) {
        DraftActions(drafts, snackbarHostState, scope, undoOffers, texts)
    }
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
    private val undoOffers: UndoOffers,
    private val texts: DraftTexts,
) {
    /** Says that [draft] is kept, once its last entry is stored; a form without any entry is left without a message. */
    fun leave(draft: OpenDraft) {
        scope.launch {
            if (draft.storedId() != null) snackbarHostState.showClosable(texts.kept)
        }
    }

    /** Deletes the draft [id] from its row on the start screen. */
    fun delete(id: Long) = offeringUndo { drafts.delete(id) }

    /** Deletes the [draft] open in the form. */
    fun delete(draft: OpenDraft) = offeringUndo { draft.delete() }

    private fun offeringUndo(delete: suspend () -> DraftRow?) =
        undoOffers.offer(
            delete = delete,
            message = { deleted -> texts.deletedMessage(deleted.content) },
            severalMessage = texts.deletedSeveral,
            restore = drafts::restore,
        )
}
