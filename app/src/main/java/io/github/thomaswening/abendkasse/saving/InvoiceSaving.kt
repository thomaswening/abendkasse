package io.github.thomaswening.abendkasse.saving

import android.net.Uri
import io.github.thomaswening.abendkasse.database.InvoiceArchive
import io.github.thomaswening.abendkasse.database.InvoiceToIssue
import io.github.thomaswening.abendkasse.database.IssueResult

/** What became of an invoice handed to [InvoiceSaving.save]. */
internal sealed interface SaveResult {
    /** The PDF is where the performer chose and in abendkasse's own copy; the number is used up. */
    data class Saved(val number: String, val isFirstInvoice: Boolean, val isCorrectedInPlace: Boolean = false) : SaveResult

    /**
     * A file could not be written. Nothing is kept: the number is still free or, if [isCorrectedInPlace], its invoice is as
     * it was before ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)).
     */
    data class NotWritten(val number: String, val isCorrectedInPlace: Boolean = false) : SaveResult

    /** The archive refused the number ([result]). Nothing is kept. */
    data class NotIssued(val number: String, val result: IssueResult) : SaveResult
}

/**
 * Saves a new invoice: its PDF at the place the performer chose in the save dialog, abendkasse's own copy, and the
 * invoice in [archive], which uses up its number
 * ([REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019)).
 * The number is used up last, so that an invoice whose file could not be written leaves the number free.
 * A correction that keeps its number replaces the invoice and its copy in that last step too, so that a save that fails leaves
 * both as they were ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)).
 */
internal class InvoiceSaving(
    private val archive: InvoiceArchive,
    private val documents: InvoiceDocuments,
    private val ownCopies: OwnCopies,
) {
    /** Saves [toIssue], whose PDF is [pdf], at [uri]. */
    suspend fun save(toIssue: InvoiceToIssue, pdf: ByteArray, uri: Uri): SaveResult =
        ownCopies.whileReplacing(toIssue.invoice.number) { saveMarked(toIssue, pdf, uri) }

    private suspend fun saveMarked(toIssue: InvoiceToIssue, pdf: ByteArray, uri: Uri): SaveResult {
        val number = toIssue.invoice.number
        if (!ownCopies.prepare(number, pdf)) {
            ownCopies.dropPrepared(number)
            documents.deleteEmptyAt(uri)
            return SaveResult.NotWritten(number, toIssue.keepsNumber)
        }
        if (!documents.writeTo(uri, pdf)) {
            ownCopies.dropPrepared(number)
            return SaveResult.NotWritten(number, toIssue.keepsNumber)
        }
        val result = archive.issue(toIssue)
        if (result != IssueResult.Issued) {
            ownCopies.dropPrepared(number)
            documents.deleteAt(uri)
            return SaveResult.NotIssued(number, result)
        }
        ownCopies.keepPrepared(number)
        val isFirstInvoice = toIssue.corrected == null && archive.listed().size == 1
        return SaveResult.Saved(number, isFirstInvoice, toIssue.keepsNumber)
    }
}
