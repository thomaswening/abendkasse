package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.database.ClientOfInvoice
import io.github.thomaswening.abendkasse.database.InvoiceToIssue
import io.github.thomaswening.abendkasse.database.VenueOfInvoice
import io.github.thomaswening.abendkasse.invoice.Fee
import io.github.thomaswening.abendkasse.invoice.Gig
import io.github.thomaswening.abendkasse.invoice.Invoice
import io.github.thomaswening.abendkasse.invoice.InvoiceAmounts
import io.github.thomaswening.abendkasse.invoice.InvoiceNumber
import io.github.thomaswening.abendkasse.invoice.IssuedNumbers
import io.github.thomaswening.abendkasse.invoice.Performer

/**
 * The invoice this form describes, by [performer], ready to be issued
 * ([REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014)).
 * Every text loses its leading and trailing spaces. The number is the typed one or the proposal of [issued].
 * Throws [IllegalStateException] for a form that does not pass its checks.
 */
internal fun InvoiceFormState.toInvoiceToIssue(performer: Performer, issued: IssuedNumbers): InvoiceToIssue {
    val gig = Gig(
        eventName = eventName.trim(),
        venueName = venue.name.trim(),
        city = venue.city.trim(),
        date = gigDate,
        start = checkNotNull(start) { "The form has no start time." },
        end = checkNotNull(end) { "The form has no end time." },
    )
    val feeCents = checkNotNull(fee.cents) { "The form has no fee." }
    val chargedFee = when (fee.kind) {
        FeeKind.FLAT -> Fee.Flat(feeCents)
        FeeKind.HOURLY -> Fee.Hourly(feeCents)
    }
    val itemLine = when (val choice = itemLineChoice) {
        ItemLineChoice.FromTemplate -> template.fill(gig)
        is ItemLineChoice.Edited -> choice.text.trim()
    }
    val invoice = Invoice(
        number = invoiceNumber(issued).toString(),
        invoiceDate = invoiceDate,
        serviceDate = gig.date,
        performer = performer,
        client = client.client,
        itemDescription = itemLine,
        amounts = InvoiceAmounts.smallBusiness(chargedFee.centsFor(gig)),
    )
    return InvoiceToIssue(invoice, gig, chargedFee, venueOfInvoice(), clientOfInvoice())
}

private fun InvoiceFormState.invoiceNumber(issued: IssuedNumbers): InvoiceNumber {
    val typed = typedNumber ?: return issued.next(invoiceDate)
    return checkNotNull(InvoiceNumber.parse(typed.trim())) { "The typed number $typed is not of the form YYYY-NNN." }
}

private fun InvoiceFormState.venueOfInvoice(): VenueOfInvoice = when (venue) {
    is VenueChoice.Known -> VenueOfInvoice.Known(venue.id)
    is VenueChoice.New -> VenueOfInvoice.New(venue.name.trim(), venue.city.trim())
}

private fun InvoiceFormState.clientOfInvoice(): ClientOfInvoice = when (client) {
    is ClientChoice.Known -> ClientOfInvoice.Known(client.id)
    is ClientChoice.New -> ClientOfInvoice.New(client.client, client.email.trim())
}
