package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.database.AddressColumns
import io.github.thomaswening.abendkasse.database.ClientColumns
import io.github.thomaswening.abendkasse.database.CorrectionColumns
import io.github.thomaswening.abendkasse.database.DraftContent
import io.github.thomaswening.abendkasse.database.DraftFeeColumns
import io.github.thomaswening.abendkasse.database.FormPart
import io.github.thomaswening.abendkasse.database.InvoiceToIssue
import io.github.thomaswening.abendkasse.database.StoredInvoice
import io.github.thomaswening.abendkasse.invoice.InvoiceNumber
import io.github.thomaswening.abendkasse.invoice.InvoiceReference
import io.github.thomaswening.abendkasse.invoice.ItemLineTemplate
import java.time.LocalDate

/**
 * What the invoice form corrects ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)): the
 * [corrected] invoice, with its number and date as stored. [earlierNote] is the invoice it says it replaces itself, or null.
 * [keepsNumber] is true while the correction takes its number, false once the performer chose the next one.
 * [isAlreadySent] is their answer to whether the first version was sent: only then does a correction under the same number
 * have to say what it replaces. [untouched] is the draft of the form before any change, by which a correction without one
 * is recognised. Decided by Thomas, 26 December 2026.
 */
internal data class Correction(
    val corrected: InvoiceReference,
    val earlierNote: InvoiceReference?,
    val untouched: DraftContent,
    val keepsNumber: Boolean = true,
    val isAlreadySent: Boolean = true,
) {
    /**
     * The invoice the correction says it replaces, or null if it looks like any other. A first version that was not sent
     * leaves the note it had itself: the client still has the one before.
     */
    val note: InvoiceReference?
        get() = if (keepsNumber && !isAlreadySent) earlierNote else corrected
}

/**
 * The form that corrects this invoice, opened on [today] with everything the invoice holds
 * ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)).
 * Its venue and its client show their present details, as in a draft. The invoice date is [today]. The notes the invoice
 * has already are not asked about again.
 */
internal fun StoredInvoice.toCorrectionForm(template: ItemLineTemplate, remembered: Remembered, today: LocalDate): InvoiceFormState =
    toCorrectionDraft(template).toForm(template, remembered, today, corrected = this).afterNotesConfirmed(today)

/**
 * This invoice as a draft that corrects it, before any change. The item line follows the [template] if it is the line the
 * template gives for this gig. Any other line stays as it is, whatever changed it.
 */
internal fun StoredInvoice.toCorrectionDraft(template: ItemLineTemplate): DraftContent {
    val number = correctedNumber
    val templateLine = template.fill(gig)
    val ownLine = invoice.itemDescription.takeIf { line -> line != templateLine }
    return DraftContent(
        venueId = venueId,
        venueName = gig.venueName,
        venueCity = gig.city,
        clientId = clientId,
        client = with(invoice.client) { ClientColumns(name, with(address) { AddressColumns(street, postalCode, city) }) },
        eventName = gig.eventName,
        gigDate = gig.date,
        isGigDatePicked = true,
        start = gig.start,
        end = gig.end,
        fee = typedFee(),
        editedItemLine = ownLine,
        editedItemLineBasis = templateLine.takeIf { ownLine != null },
        pickedInvoiceDate = null,
        typedNumber = null,
        part = FormPart.GIG,
        confirmedNotes = emptyList(),
        clientEmail = "",
        prefilledEventName = null,
        prefilledStart = null,
        prefilledEnd = null,
        prefilledClientId = null,
        correction = CorrectionColumns(number.year, number.sequence, keepsNumber = true, isAlreadySent = true),
    )
}

/** The number this invoice was issued under, which always has the form of an invoice number. */
private val StoredInvoice.correctedNumber: InvoiceNumber
    get() = checkNotNull(InvoiceNumber.parse(invoice.number)) { "The stored number ${invoice.number} is not of the form YYYY-NNN." }

/** The invoice's fee as if the performer had typed it, so that no later suggestion replaces it. */
private fun StoredInvoice.typedFee(): DraftFeeColumns {
    val text = formatEuroForInput(fee.inputCents)
    return FeeInput(
        kind = fee.kind,
        flatText = if (fee.kind == FeeKind.FLAT) text else "",
        rateText = if (fee.kind == FeeKind.HOURLY) text else "",
    ).columns()
}

/**
 * These stored choices of a correction with the invoice they are about, [invoice]. The untouched draft is read through the
 * form as well, so that a venue or a client it finds in [remembered] is no change.
 */
internal fun CorrectionColumns.toCorrection(
    invoice: StoredInvoice,
    template: ItemLineTemplate,
    remembered: Remembered,
    today: LocalDate,
): Correction {
    val opened = invoice.toCorrectionDraft(template)
    return Correction(
        corrected = InvoiceReference(invoice.correctedNumber, invoice.invoice.invoiceDate),
        earlierNote = invoice.invoice.replaces,
        untouched = opened.toForm(template, remembered, today).toDraftContent().copy(correction = opened.correction),
        keepsNumber = keepsNumber,
        isAlreadySent = isAlreadySent,
    )
}

/**
 * Whether [toIssue], built from this form, says the same as the invoice [stored] that it corrects. The date alone is a change
 * only if the performer picked it; the number and the line about what it replaces never are
 * ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)). What changed outside the form counts, such as the performer's bank account. Decided by Thomas, 30 December 2026.
 */
internal fun InvoiceFormState.changesNothing(toIssue: InvoiceToIssue, stored: StoredInvoice): Boolean {
    val comparedDate = if (isInvoiceDatePicked) toIssue.invoice.invoiceDate else stored.invoice.invoiceDate
    val compared = toIssue.invoice.copy(
        number = stored.invoice.number,
        invoiceDate = comparedDate,
        replaces = stored.invoice.replaces,
    )
    return compared == stored.invoice && toIssue.gig == stored.gig && toIssue.fee == stored.fee
}

internal fun Correction.columns(): CorrectionColumns =
    CorrectionColumns(corrected.number.year, corrected.number.sequence, keepsNumber, isAlreadySent)
