package io.github.thomaswening.abendkasse.saving

import androidx.compose.ui.graphics.ImageBitmap
import io.github.thomaswening.abendkasse.database.InvoiceArchive
import io.github.thomaswening.abendkasse.database.StoredInvoice
import io.github.thomaswening.abendkasse.invoice.InvoiceNumber
import io.github.thomaswening.abendkasse.invoice.InvoiceReference
import java.io.IOException

/**
 * An issued invoice opened from the list: what abendkasse [stored], its [pdf] and the first [page] as a picture.
 * [isRedrawn] is true if abendkasse's own copy was missing and the PDF had to be drawn again. [replacedBy] is the invoice that
 * replaced this one, or null, and [newest] the last one in the row of its corrections, itself if it was not replaced
 * ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)).
 */
internal class OpenedInvoice(
    val stored: StoredInvoice,
    val pdf: ByteArray,
    val page: ImageBitmap,
    val isRedrawn: Boolean,
    val replacedBy: InvoiceReference? = null,
    val newest: InvoiceNumber? = replacedBy?.number,
) {
    val number: String
        get() = stored.invoice.number
}

/**
 * Opens an issued invoice from abendkasse's own copy of its PDF
 * ([REQ-033](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-033)).
 * A backup leaves the copies out ([REQ-025](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-025)),
 * so a missing one is drawn again from the stored invoice and kept. Decided by Thomas, 24 December 2026.
 */
internal class InvoiceOpening(
    private val archive: InvoiceArchive,
    private val documents: InvoiceDocuments,
    private val ownCopies: OwnCopies,
) {
    /** The invoice issued under [number], or null if there is none. */
    suspend fun open(number: InvoiceNumber): OpenedInvoice? {
        val stored = archive.invoice(number) ?: return null
        val replacedBy = archive.replacementOf(number)
        val newest = archive.newestOf(number)
        return fromCopy(stored, replacedBy, newest) ?: redrawn(stored, replacedBy, newest)
    }

    /** [stored] with the PDF of its copy, or null if that is missing or damaged. */
    private suspend fun fromCopy(stored: StoredInvoice, replacedBy: InvoiceReference?, newest: InvoiceNumber): OpenedInvoice? {
        val pdf = ownCopies.read(stored.invoice.number) ?: return null
        return try {
            OpenedInvoice(stored, pdf, documents.pageOf(pdf), isRedrawn = false, replacedBy, newest)
        } catch (problem: IOException) {
            // Not a whole PDF, for example because the phone switched off while the copy was written.
            null
        }
    }

    private suspend fun redrawn(stored: StoredInvoice, replacedBy: InvoiceReference?, newest: InvoiceNumber): OpenedInvoice {
        val pdf = documents.pdfOf(stored.invoice)
        ownCopies.keep(stored.invoice.number, pdf)
        return OpenedInvoice(stored, pdf, documents.pageOf(pdf), isRedrawn = true, replacedBy, newest)
    }
}
