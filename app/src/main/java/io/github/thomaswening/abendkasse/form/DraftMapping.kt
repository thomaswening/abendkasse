package io.github.thomaswening.abendkasse.form

import io.github.thomaswening.abendkasse.database.AddressColumns
import io.github.thomaswening.abendkasse.database.ClientColumns
import io.github.thomaswening.abendkasse.database.DraftContent
import io.github.thomaswening.abendkasse.database.DraftFeeColumns
import io.github.thomaswening.abendkasse.database.FormPart
import io.github.thomaswening.abendkasse.database.KnownVenue
import io.github.thomaswening.abendkasse.database.StoredInvoice
import io.github.thomaswening.abendkasse.database.feeOf
import io.github.thomaswening.abendkasse.database.isSameNameAs
import io.github.thomaswening.abendkasse.invoice.Fee
import io.github.thomaswening.abendkasse.invoice.ItemLineTemplate
import java.time.LocalDate
import io.github.thomaswening.abendkasse.database.FeeKind as StoredFeeKind

/**
 * Every entry of this form as the draft keeps it
 * ([REQ-051](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-051)).
 * A known venue and a known client go by their ids, with a copy of their last details for when they are deleted. The invoice date and the
 * number are kept only if the performer changed them
 * ([REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053)).
 */
internal fun InvoiceFormState.toDraftContent(): DraftContent {
    val editedLine = itemLineChoice as? ItemLineChoice.Edited
    return DraftContent(
        venueId = venue.id,
        venueName = venue.name,
        venueCity = venue.city,
        clientId = client.id,
        client = client.columns(),
        eventName = eventName,
        gigDate = gigDate,
        isGigDatePicked = isGigDatePicked,
        start = start,
        end = end,
        fee = fee.columns(),
        editedItemLine = editedLine?.text,
        editedItemLineBasis = editedLine?.basis,
        pickedInvoiceDate = invoiceDate.takeIf { isInvoiceDatePicked },
        typedNumber = typedNumber,
        part = part,
        confirmedNotes = confirmedNotes.sorted(),
        clientEmail = client.email,
        prefilledEventName = prefilled.eventName,
        prefilledStart = prefilled.start,
        prefilledEnd = prefilled.end,
        prefilledClientId = prefilled.clientId,
        correction = correction?.columns(),
    )
}

/**
 * The form this draft was left in, opened on [today] with the profile's [template]
 * ([REQ-053](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-053)).
 * A venue or client in [remembered] shows its present details; one deleted meanwhile, the last details the draft kept.
 * The client and the fee stay the ones chosen in the draft, whatever was invoiced meanwhile. An invoice date the
 * performer never changed is [today]. [corrected] is the invoice the draft corrects, or null for a new one
 * ([REQ-039](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-039)). The form opens at the part where it was left ([REQ-052](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-052)).
 */
internal fun DraftContent.toForm(
    template: ItemLineTemplate,
    remembered: Remembered,
    today: LocalDate,
    corrected: StoredInvoice? = null,
): InvoiceFormState {
    val venue = venueChoice(remembered)
    val client = clientChoice(remembered)
    return InvoiceFormState(
        template = template,
        gigDate = gigDate,
        invoiceDate = pickedInvoiceDate ?: today,
        venue = venue,
        client = client,
        eventName = eventName,
        start = start,
        end = end,
        itemLineChoice = itemLineChoice(),
        fee = fee.input(),
        typedNumber = typedNumber,
        isGigDatePicked = isGigDatePicked,
        isInvoiceDatePicked = pickedInvoiceDate != null,
        // A new venue and client stored meanwhile have nothing left to ask for on a screen of their own.
        part = if (part == FormPart.NEW_VENUE && venue is VenueChoice.Known && client is ClientChoice.Known) FormPart.GIG else part,
        confirmedNotes = confirmedNotes.toSet(),
        prefilled = PrefilledFromVenue(prefilledEventName, prefilledStart, prefilledEnd, prefilledClientId),
        correction = corrected?.let { invoice -> correction?.toCorrection(invoice, template, remembered, today) },
    )
}

internal fun FeeInput.columns(): DraftFeeColumns {
    val source = suggestion?.source
    return DraftFeeColumns(
        kind = when (kind) {
            FeeKind.FLAT -> StoredFeeKind.FLAT
            FeeKind.HOURLY -> StoredFeeKind.HOURLY
        },
        flatText = flatText,
        rateText = rateText,
        prefilledRateCents = (suggestion?.fee as? Fee.Hourly)?.rateCents,
        prefilledFlatCents = (suggestion?.fee as? Fee.Flat)?.cents,
        prefilledGigDate = source?.gigDate,
        prefilledEventName = source?.eventName,
        prefilledVenueName = source?.otherVenueName,
        isTypedBeforeVenue = isTypedBeforeSuggestion,
    )
}

private fun DraftFeeColumns.input(): FeeInput = FeeInput(
    kind = when (kind) {
        StoredFeeKind.FLAT -> FeeKind.FLAT
        StoredFeeKind.HOURLY -> FeeKind.HOURLY
    },
    flatText = flatText,
    rateText = rateText,
    suggestion = suggestion(),
    isTypedBeforeSuggestion = isTypedBeforeVenue,
)

private fun DraftFeeColumns.suggestion(): FeeSuggestion? {
    val fee = prefilledRateCents?.let(StoredFeeKind.HOURLY::feeOf) ?: prefilledFlatCents?.let(StoredFeeKind.FLAT::feeOf) ?: return null
    return FeeSuggestion(fee, prefilledGigDate?.let { date -> FeeSource(date, prefilledEventName.orEmpty(), prefilledVenueName) })
}

/** The client's name and address as typed, or the last details of a known client. */
private fun ClientChoice.columns(): ClientColumns = when (this) {
    is ClientChoice.Known -> with(client) { ClientColumns(name, with(address) { AddressColumns(street, postalCode, city) }) }
    is ClientChoice.New -> ClientColumns(name, AddressColumns(street, postalCode, city))
}

private fun DraftContent.itemLineChoice(): ItemLineChoice {
    val text = editedItemLine ?: return ItemLineChoice.FromTemplate
    return ItemLineChoice.Edited(text, basis = editedItemLineBasis.orEmpty())
}

private fun DraftContent.venueChoice(remembered: Remembered): VenueChoice {
    val known = remembered.venues.firstOrNull { known -> known.id == venueId } ?: remembered.venues.firstOrNull(::isStoredMeanwhile)
    if (known != null) return VenueChoice.Known(known)
    val hasSeveralNamesakes = remembered.venues.count { stored -> stored.name.isSameNameAs(venueName) } > 1
    // Without a city, nothing says that the performer meant a new venue rather than one of the stored ones.
    val clash = VenueClash.SEVERAL_HAVE_THE_NAME.takeIf { hasSeveralNamesakes && venueCity.isBlank() }
    return VenueChoice.New(venueName, venueCity, clash)
}

/**
 * Whether [known] is the new venue of this draft, stored by another invoice while the draft waited: the same name and
 * city. Without it, two drafts for the first weekend at a new venue would store the venue twice.
 */
private fun DraftContent.isStoredMeanwhile(known: KnownVenue): Boolean =
    known.isAt(venueName, venueCity)

private fun DraftContent.clientChoice(remembered: Remembered): ClientChoice {
    remembered.client(clientId)?.let { known -> return ClientChoice.Known(known) }
    val typed = with(client) { ClientChoice.New(name, address.street, address.postalCode, address.city, clientEmail) }
    val stored = remembered.clients.firstOrNull { known -> known.client == typed.client }
    return stored?.let(ClientChoice::Known) ?: typed
}
