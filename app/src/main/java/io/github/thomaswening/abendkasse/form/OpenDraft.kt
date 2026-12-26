package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.database.AddressColumns
import io.github.thomaswening.abendkasse.database.ClientColumns
import io.github.thomaswening.abendkasse.database.DraftContent
import io.github.thomaswening.abendkasse.database.DraftRow
import io.github.thomaswening.abendkasse.database.Drafts
import io.github.thomaswening.abendkasse.database.FormPart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The draft behind the invoice form while it is open
 * ([REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051)).
 * A new invoice starts without one and gets it with its first entry.
 * [opened] is the form a stored draft was opened as, so that only a real change counts as an edit.
 */
internal class OpenDraft(private val drafts: Drafts, id: Long? = null, opened: InvoiceFormState? = null) {

    private var id: Long? = id

    private var kept: DraftContent? = opened?.toDraftContent()

    /** One write at a time, in the order of the entries, so that an older entry never replaces a newer one. */
    private val writing = Mutex()

    /**
     * Keeps every entry of [form] on the phone. A form without any entry leaves no draft behind.
     */
    suspend fun keep(form: InvoiceFormState) = writing.withLock {
        val content = form.takeIf { it.hasEntries }?.toDraftContent()
        if (content != kept) {
            id = if (content == null) deleted() else stored(content)
            kept = content
        }
    }

    /** The draft's id once every entry so far is kept, or null if there is no draft. */
    suspend fun storedId(): Long? = writing.withLock { id }

    /** Deletes the draft and returns it for "Rückgängig", or null if there was none. */
    suspend fun delete(): DraftRow? = writing.withLock {
        val row = id?.let { known -> drafts.delete(known) }
        id = null
        kept = null
        row
    }

    /** Stores [content] and returns the draft's id. Only a changed entry moves the draft to the top of the list. */
    private suspend fun stored(content: DraftContent): Long {
        val known = id
        if (known == null || kept?.hasSameEntriesAs(content) != true) return drafts.keep(known, content)
        drafts.keepUnedited(known, content)
        return known
    }

    /** Deletes the stored draft, if there is one, and returns the id that is left: none. */
    private suspend fun deleted(): Long? {
        id?.let { known -> drafts.delete(known) }
        return null
    }
}

/** Whether the performer entered the same here and in [other], whichever part of the form each was left at. */
internal fun DraftContent.hasSameEntriesAs(other: DraftContent): Boolean = entries() == other.entries()

/**
 * What the performer entered, whichever part of the form is open and whichever notes are confirmed. The details of a
 * stored venue or client are no entry: they can change in its own editor.
 */
private fun DraftContent.entries(): DraftContent {
    val entered = copy(part = FormPart.GIG, confirmedNotes = emptyList())
    val withoutVenue = if (venueId == null) entered else entered.copy(venueName = "", venueCity = "")
    return if (clientId == null) withoutVenue else withoutVenue.copy(client = NO_CLIENT_DETAILS, clientEmail = "")
}

private val NO_CLIENT_DETAILS = ClientColumns("", AddressColumns("", "", ""))
