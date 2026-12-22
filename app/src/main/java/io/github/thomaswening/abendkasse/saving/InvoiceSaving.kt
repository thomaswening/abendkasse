package io.github.thomaswening.abendkasse.saving

import android.net.Uri
import io.github.thomaswening.abendkasse.database.InvoiceArchive
import io.github.thomaswening.abendkasse.database.InvoiceToIssue
import io.github.thomaswening.abendkasse.database.IssueResult

/** What became of an invoice handed to [InvoiceSaving.save]. */
internal sealed interface SaveResult {
    /** The PDF is where the performer chose and in abendkasse's own copy; the number is used up. */
    data class Saved(val number: String, val isFirstInvoice: Boolean) : SaveResult

    /** A file could not be written. Nothing is kept and the number is still free. */
    data class NotWritten(val number: String) : SaveResult

    /** The archive refused the number ([result]). Nothing is kept. */
    data class NotIssued(val number: String, val result: IssueResult) : SaveResult
}

/**
 * Saves a new invoice: its PDF at the place the performer chose in the save dialog, abendkasse's own copy, and the
 * invoice in [archive], which uses up its number
 * ([REQ-019](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-019)).
 * The number is used up last, so that an invoice whose file could not be written leaves the number free.
 */
internal class InvoiceSaving(
    private val archive: InvoiceArchive,
    private val documents: InvoiceDocuments,
    private val ownCopies: OwnCopies,
) {
    /** Saves [toIssue], whose PDF is [pdf], at [uri]. */
    suspend fun save(toIssue: InvoiceToIssue, pdf: ByteArray, uri: Uri): SaveResult {
        val number = toIssue.invoice.number
        if (!ownCopies.keep(number, pdf)) return SaveResult.NotWritten(number)
        if (!documents.writeTo(uri, pdf)) {
            ownCopies.delete(number)
            return SaveResult.NotWritten(number)
        }
        val result = archive.issue(toIssue)
        if (result != IssueResult.Issued) {
            ownCopies.delete(number)
            documents.deleteAt(uri)
            return SaveResult.NotIssued(number, result)
        }
        return SaveResult.Saved(number, isFirstInvoice = archive.listed().size == 1)
    }
}
