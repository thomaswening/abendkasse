package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.database.ClientOfVenue
import io.github.thomaswening.abendkasse.database.InvoiceToIssue
import io.github.thomaswening.abendkasse.database.KeptClientEmail
import io.github.thomaswening.abendkasse.database.VenueOfInvoice
import io.github.thomaswening.abendkasse.invoice.Client
import io.github.thomaswening.abendkasse.invoice.Fee
import io.github.thomaswening.abendkasse.invoice.Gig
import io.github.thomaswening.abendkasse.invoice.Invoice
import io.github.thomaswening.abendkasse.invoice.InvoiceAmounts
import io.github.thomaswening.abendkasse.invoice.InvoiceNumber
import io.github.thomaswening.abendkasse.invoice.IssuedNumbers
import io.github.thomaswening.abendkasse.invoice.Performer
import io.github.thomaswening.abendkasse.invoice.PostalAddress

/**
 * The invoice this form describes, by [performer], ready to be issued
 * ([REQ-014](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-014)).
 * Every text loses its leading and trailing spaces. The number is the typed one or the proposal of [issued]. A
 * changed hourly rate goes with the venue when the performer ticked to keep it
 * ([REQ-048](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-048)), and so does a
 * changed recipient with the client ([REQ-023](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-023)).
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
        client = client(),
        itemDescription = itemLine,
        amounts = InvoiceAmounts.smallBusiness(chargedFee.centsFor(gig)),
    )
    val keptRateCents = feeCents.takeIf { fee.isKeepingRate && offersKeepingRate }
    return InvoiceToIssue(invoice, gig, chargedFee, venueOfInvoice(keptRateCents), keptClientEmail())
}

/** The recipient the performer ticked to keep for the known client, or null. */
private fun InvoiceFormState.keptClientEmail(): KeptClientEmail? {
    val client = venue.knownClient ?: return null
    val kept = ownRecipient?.takeIf { own -> own.isKeptForClient } ?: return null
    return KeptClientEmail(client.id, kept.email)
}

private fun InvoiceFormState.invoiceNumber(issued: IssuedNumbers): InvoiceNumber {
    val typed = typedNumber ?: return issued.next(invoiceDate)
    return checkNotNull(InvoiceNumber.parse(typed.trim())) { "The typed number $typed is not of the form YYYY-NNN." }
}

/** Who the invoice goes to: the client of a known venue, or the one chosen for a new venue. */
private fun InvoiceFormState.client(): Client = when (val chosen = venue) {
    is VenueChoice.Known -> chosen.venue.client.client
    is VenueChoice.New -> when (val client = chosen.client) {
        is ClientChoice.Known -> client.client.client
        is ClientChoice.New -> client.trimmed()
    }
}

private fun InvoiceFormState.venueOfInvoice(keptRateCents: Long?): VenueOfInvoice = when (val chosen = venue) {
    is VenueChoice.Known -> VenueOfInvoice.Known(chosen.venue.id, keptRateCents)
    is VenueChoice.New -> VenueOfInvoice.New(
        name = chosen.name.trim(),
        city = chosen.city.trim(),
        client = when (val client = chosen.client) {
            is ClientChoice.Known -> ClientOfVenue.Known(client.client.id)
            is ClientChoice.New -> ClientOfVenue.New(client.trimmed(), client.email.trim())
        },
        keptRateCents = keptRateCents,
    )
}

/** The new client as it is stored: every text without its leading and trailing spaces. */
internal fun ClientChoice.New.trimmed(): Client =
    Client(name.trim(), PostalAddress(street.trim(), postalCode.trim(), city.trim()))
