package io.github.thomaswening.abendkasse.database

import androidx.room.Embedded
import io.github.thomaswening.abendkasse.invoice.InvoiceNumber
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate

/**
 * What the start screen shows of one invoice draft: the venue as it is called now, the event name and the gig date.
 * A venue or an event name not entered yet is empty
 * ([REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052)).
 * [corrected] is the number of the invoice the draft corrects, or null for a new one
 * ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)).
 */
internal data class ListedDraft(
    val id: Long,
    val venueName: String,
    val eventName: String,
    val gigDate: LocalDate,
    @Embedded(prefix = "corrected_") val corrected: IssuedNumberRow? = null,
)

/**
 * The [invoice drafts](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#invoice-draft) on the
 * phone, any number at once
 * ([REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051),
 * [REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052)).
 * [now] dates every change, so that the draft edited last comes first. A draft whose invoice is issued goes with
 * [InvoiceArchive.issue], in the same step.
 */
internal class Drafts(private val database: AbendkasseDatabase, private val now: () -> Instant = Instant::now) {

    /** Every draft, the one edited last first, again after every change. */
    val listed: Flow<List<ListedDraft>> = database.drafts().listed()

    /** Keeps [content] as the draft [id], or as a new one if [id] is null. Returns the draft's id. */
    suspend fun keep(id: Long?, content: DraftContent): Long {
        val editedAt = now().toEpochMilli()
        if (id == null) return database.drafts().insert(DraftRow(editedAtMillis = editedAt, content = content))
        database.drafts().update(DraftRow(id, editedAt, content))
        return id
    }

    /**
     * Keeps [content] as the draft [id] at its place in the list: the performer moved between the parts of the form
     * or confirmed a note, but edited nothing.
     */
    suspend fun keepUnedited(id: Long, content: DraftContent) {
        val stored = database.drafts().draft(id) ?: return
        database.drafts().update(stored.copy(content = content))
    }

    /** What the draft [id] holds, or null if there is none. */
    suspend fun content(id: Long): DraftContent? = database.drafts().draft(id)?.content

    /** The one draft that corrects the invoice [number], or null if there is none ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)). */
    suspend fun correctionOf(number: InvoiceNumber): DraftRow? = database.drafts().correctionOf(number.year, number.sequence)

    /** Deletes the draft [id] and returns it for [restore], or null if there is none. */
    suspend fun delete(id: Long): DraftRow? = database.drafts().take(id)

    /** Brings [deleted] back unchanged, at its former place in the list. */
    suspend fun restore(deleted: DraftRow) {
        database.drafts().insert(deleted)
    }
}
